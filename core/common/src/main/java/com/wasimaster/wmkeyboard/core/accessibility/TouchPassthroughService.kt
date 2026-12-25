package com.wasimaster.wmkeyboard.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.Region
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Hands the keyboard's own window back to the keyboard while a screen reader
 * is running.
 *
 * Under explore-by-touch the accessibility framework's input filter eats the
 * touch stream before it reaches any window, so the keyboard's spacebar
 * cursor slide, backspace word-swipe, glide typing and handwriting never see a
 * coherent gesture. `setTouchExplorationPassthroughRegion` (API 30) is the one
 * supported way to carve out a rectangle where touches go straight to the view
 * hierarchy, and it may only be called by an accessibility service — hence
 * this one. It exists solely to publish that rectangle:
 *
 *  * it asks for no events ([AccessibilityServiceInfo.eventTypes] is 0) and
 *    cannot retrieve window content, so it reads nothing about the screen;
 *  * the only region it ever passes through is the keyboard's own window,
 *    supplied by the IME via [KeyboardPassthrough];
 *  * everything outside that rectangle keeps working exactly as before —
 *    TalkBack still owns the rest of the system.
 *
 * The pass-through call is only honoured while this service itself requests
 * touch exploration, so the flag is added at runtime — and only while some
 * *other* enabled service already explores by touch. Requesting it
 * unconditionally would switch explore-by-touch on for a user who never asked
 * for a screen reader at all.
 */
class TouchPassthroughService : AccessibilityService() {

    private val part = GesturePassthrough(this)

    override fun onServiceConnected() {
        super.onServiceConnected()
        part.connect()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        part.disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        // Default safe even if the system destroys without unbinding first:
        // no stale carve-out, and no touch-exploration flag left standing.
        part.disconnect()
        super.onDestroy()
    }

    /** Nothing is subscribed — [AccessibilityServiceInfo.eventTypes] is 0. */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit
}

/**
 * The pass-through itself, apart from the service that runs it: either
 * [TouchPassthroughService] or, with the user's single-entry choice, the
 * combined [WMAccessibilityService]. Everything [TouchPassthroughService]
 * says about it holds for both hosts.
 */
internal class GesturePassthrough(private val host: AccessibilityService) {

    private var scope: CoroutineScope? = null

    /**
     * False until [connect], and again from the first moment of
     * [disconnect]. Every path that could ask the framework to intercept
     * touches checks it, so a late listener, restate tick or region publish
     * racing teardown can only ever clear the carve-out, never restore it.
     */
    @Volatile
    private var connected = false

    private val accessibilityManager: AccessibilityManager?
        get() = host.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager

    private val stateListener = AccessibilityManager.AccessibilityStateChangeListener {
        refreshTouchExplorationFlag()
    }

    private val touchExplorationListener =
        AccessibilityManager.TouchExplorationStateChangeListener {
            refreshTouchExplorationFlag()
        }

    fun connect() {
        if (connected) return
        connected = true
        KeyboardPassthrough.setServiceConnected(true)
        accessibilityManager?.apply {
            addAccessibilityStateChangeListener(stateListener)
            addTouchExplorationStateChangeListener(touchExplorationListener)
        }
        refreshTouchExplorationFlag()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { this.scope = it }
        scope.launch {
            KeyboardPassthrough.region.collectLatest { rect ->
                // A widen/narrow on the combined host strips the flag (see
                // AccessibilityReach), and the tick below only re-checks
                // once a second: without this, the first second of the
                // keyboard coming up after a screen read would sit under
                // explore-by-touch with dead keys. Refreshing on publish,
                // only while the flag is missing, closes that window;
                // refresh restates the region itself. With the flag
                // standing, publishing is just the region, as before.
                if (rect != null && !rect.isEmpty && !explorationFlagSet()) {
                    refreshTouchExplorationFlag()
                } else {
                    applyRegion(rect)
                }
            }
        }
        // Restating the region is not belt-and-braces, it is the only thing
        // that makes it stick. The framework hands the region straight to the
        // display's TouchExplorer and keeps no copy:
        //
        //     if (region != null && mTouchExplorer.contains(displayId)) {
        //         mTouchExplorer.get(displayId).setTouchExplorationPassthroughRegion(region);
        //     }
        //
        // so a call that arrives while no explorer exists is dropped without an
        // error, and every rebuild of the input filter's features destroys the
        // explorer holding it — nothing replays what was set before. Both
        // happen around the moments this service cares about: the explorer is
        // created as touch exploration turns on, and the filter is rebuilt
        // whenever any service's info changes, including this one's flag flip
        // and TalkBack's own updates as the user moves between fields. Setting
        // it once left a region the framework had already thrown away: on
        // device the keys stayed dead under TalkBack while every call reported
        // success. Restating it costs one oneway binder call a second, and only
        // while a screen reader is running and the keyboard is on screen.
        scope.launch {
            while (true) {
                delay(RESTATE_INTERVAL_MS)
                // The flag is re-checked on the same tick, not only restated
                // around. Neither listener can be trusted to report a screen
                // reader going away: while this service carries the
                // touch-exploration flag, exploration stays on after TalkBack
                // turns off, so the touch-exploration listener never fires,
                // and accessibility itself stays on while any other service
                // (including this app's own) is enabled, so the state
                // listener may not fire either. Without the tick the flag
                // would stand for good and the framework would keep eating
                // every touch outside the keyboard rectangle for a user with
                // no screen reader running. Polling only while the flag is
                // set or a region is published bounds that to one tick and
                // costs nothing while the service is merely enabled; a
                // reader turning *on* does move exploration, so the
                // listeners still cover that direction.
                if (explorationFlagSet() || KeyboardPassthrough.region.value != null) {
                    refreshTouchExplorationFlag()
                }
            }
        }
    }

    fun disconnect() {
        if (!connected) return
        // First, so anything racing teardown defaults to clearing.
        connected = false
        // Drop the carve-out before going away: a stale region would leave a
        // slab of the screen bypassing touch exploration with no keyboard
        // under it. The flag goes too, so a reconnect never inherits a
        // standing request to explore by touch from a previous bind.
        applyRegion(null)
        stripTouchExplorationFlag()
        accessibilityManager?.apply {
            removeAccessibilityStateChangeListener(stateListener)
            removeTouchExplorationStateChangeListener(touchExplorationListener)
        }
        scope?.cancel()
        scope = null
        KeyboardPassthrough.setServiceConnected(false)
    }

    /**
     * Mirrors [KeyboardPassthrough.region] into the framework. Both the touch
     * explorer and TalkBack's own gesture detector have to be told: the first
     * stops hover-and-double-tap from swallowing the touch, the second stops a
     * swipe across the keys being read as a screen-reader navigation gesture.
     */
    private fun applyRegion(
        rect: Rect?,
        screenReaderRunning: Boolean = connected && otherServiceExploresByTouch(),
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        // Default safe at the one place the region reaches the framework:
        // with no other package exploring by touch, or while disconnected,
        // the published region is empty whatever the keyboard last laid
        // out. The carve-out exists to hand touches back under a running
        // screen reader; it must never be the thing keeping a slab of the
        // screen out of (or in) touch exploration on its own.
        val effective = rect.takeIf { connected && screenReaderRunning }
        val region = if (effective == null || effective.isEmpty) Region() else Region(effective)
        runCatching {
            host.setTouchExplorationPassthroughRegion(Display.DEFAULT_DISPLAY, region)
            host.setGestureDetectionPassthroughRegion(Display.DEFAULT_DISPLAY, region)
        }
    }

    /**
     * Carries [AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE]
     * only while another enabled service already explores by touch. The
     * pass-through region is ignored without the flag, and setting it when no
     * screen reader is running would turn explore-by-touch on by itself.
     */
    private fun refreshTouchExplorationFlag() {
        val flag = AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
        // Any doubt resolves to not wanted: disconnected, no manager, the
        // enabled list unreadable, or no other package exploring. Asking
        // for touch exploration is the one move that can intercept touches
        // system-wide, so it needs positive proof of a screen reader.
        val readerRunning = connected && otherServiceExploresByTouch()
        // The read-modify-write runs under the reach lock: on the combined
        // host a screen read or split wait widens and narrows the same
        // service info from another thread, and an unsynchronized write
        // could resurrect a touch-exploration flag this part just cleared,
        // or drop the window list mid-read. connected is re-checked inside
        // the lock, so a disconnect that lands while the proof above was
        // being gathered still resolves to not wanted, and the strip on
        // disconnect, also under the lock, cannot be overtaken by a stale
        // refresh writing the flag back.
        var wanted = false
        val changed = AccessibilityReach.withServiceInfo(host) { info ->
            wanted = readerRunning && connected
            if ((info.flags and flag != 0) == wanted) {
                false
            } else {
                info.flags = if (wanted) info.flags or flag else info.flags and flag.inv()
                true
            }
        }
        // Changing the service info resets what the framework holds for this
        // service, so restate the region under the new flags. Also restated
        // on the tick while a region is published, and whenever wanted is
        // false, which is what empties a region published while a reader
        // was still running. A reader running with no keyboard up and the
        // flag already standing needs no binder traffic.
        val region = KeyboardPassthrough.region.value
        if (changed || region != null || !wanted) {
            applyRegion(region, screenReaderRunning = wanted)
        }
    }

    private fun explorationFlagSet(): Boolean {
        val flag = AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
        return runCatching { host.serviceInfo?.flags?.and(flag) != 0 }.getOrDefault(false)
    }

    private fun stripTouchExplorationFlag() {
        val flag = AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
        // Under the reach lock, as in refreshTouchExplorationFlag: no
        // widen, narrow or refresh may write a stale snapshot back over
        // this clear.
        AccessibilityReach.withServiceInfo(host) { info ->
            if (info.flags and flag == 0) {
                false
            } else {
                info.flags = info.flags and flag.inv()
                true
            }
        }
    }

    private fun otherServiceExploresByTouch(): Boolean {
        val manager = accessibilityManager ?: return false
        // Exploration must already be active, not merely promised by an
        // enabled-list entry. A service can sit in that list carrying the
        // flag while nothing is exploring (enabled but not bound, crashed,
        // or an OEM entry that never started); mirroring it then would be
        // this service switching explore-by-touch on by itself, which eats
        // finger touches system-wide while a stylus still gets through --
        // exactly the reported failure when a screen-reading grant (the
        // combined entry, which also hosts this pass-through) was turned
        // on with no screen reader running. This service only ever mirrors
        // exploration that is already happening; it never originates it.
        // While our own flag stands exploration reads active, so the
        // enabled-list check below is what strips it on the tick once the
        // real reader leaves that list.
        if (!runCatching { manager.isTouchExplorationEnabled }.getOrDefault(false)) return false
        return runCatching {
            otherPackageExploresByTouch(
                ownPackage = host.packageName,
                enabled = manager
                    .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                    .map { service ->
                        EnabledAccessibilityService(
                            packageName = service.resolveInfo?.serviceInfo?.packageName,
                            flags = service.flags,
                        )
                    },
            )
        }.getOrDefault(false)
    }

    private companion object {
        /**
         * How often the published region is restated while the keyboard is up
         * under a screen reader. A second is what device testing showed to be
         * enough: the region is lost around filter rebuilds, and a gap this
         * short leaves no window in which a finger lands on a grid the touch
         * explorer still owns.
         */
        const val RESTATE_INTERVAL_MS = 1000L
    }
}

/** One enabled accessibility service, reduced to what the decision below needs. */
internal data class EnabledAccessibilityService(
    val packageName: String?,
    val flags: Int,
)

/**
 * Whether some *other app* is already exploring by touch, which is the only
 * proof this service may mirror the flag on.
 *
 * The whole own package is excluded, not just the hosting class: this app
 * ships two hosts for the pass-through ([TouchPassthroughService] and the
 * combined [WMAccessibilityService]), and excluding one class let the two
 * vouch for each other, each seeing the other's flag as a screen reader and
 * keeping explore-by-touch alive after TalkBack went away. A service whose
 * package cannot be read proves nothing either, so it counts as no reader
 * rather than as somebody else: default safe is touches untouched.
 */
internal fun otherPackageExploresByTouch(
    ownPackage: String,
    enabled: List<EnabledAccessibilityService>,
): Boolean = enabled.any { service ->
    val packageName = service.packageName
    !packageName.isNullOrEmpty() &&
        packageName != ownPackage &&
        service.flags and
        AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE != 0
}
