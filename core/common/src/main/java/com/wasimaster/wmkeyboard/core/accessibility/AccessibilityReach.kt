package com.wasimaster.wmkeyboard.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import java.util.IdentityHashMap

/**
 * How much of the screen an accessibility host may see, widened only while
 * a feature is actively invoked and narrowed back to nothing at rest.
 *
 * Wide is window-state events plus the interactive window list, which
 * screen reading ([ScreenReader]) and the split screen helper
 * ([SplitScreenHelper]) need while they run. Narrow is no events and no
 * window list. Chromium browsers (Brave in #1462) size their own
 * accessibility work to what the enabled services listen to, so a service
 * that listened all day kept every tab's engine running for a button
 * pressed now and then; that was fixed for the separate screen-reading
 * service and is now the rule for every host, the combined
 * [WMAccessibilityService] included. Its parts share one host, so the
 * count is per host and refcounted: overlapping invocations (a read while
 * a split wait runs) widen once and narrow when the last one ends.
 *
 * Every read-modify-write of a host's service info goes through the same
 * lock, including the pass-through's touch exploration flag
 * ([GesturePassthrough]), so flipping it cannot drop the window list
 * mid-read and no stale snapshot can write it back after it was cleared.
 *
 * One flag is never preserved by a write from here: [reachFlags] strips
 * touch exploration, wide or narrow. Screen reading and the split helper
 * have no business carrying it, and on the combined host, where the
 * pass-through shares this service info, a widen or narrow must never be
 * the write that keeps explore-by-touch alive. That is defence in depth
 * behind the kill-switch in the service XML
 * (canRequestTouchExplorationMode=false, explicit on all six entries:
 * combined, pass-through, screen-reading, split, system buttons and
 * touch mouse), which makes the
 * framework strip the flag whatever runtime code asks for: enabling
 * screen reading can therefore never switch explore-by-touch on and
 * stop the phone answering finger touch. Every other flag the host
 * carries is preserved.
 */
internal object AccessibilityReach {

    private val lock = Any()

    /** Invocations in flight per host; the host is wide while this is above zero. */
    private val counts = IdentityHashMap<AccessibilityService, Int>()

    /** Narrow now, unless an invocation is already in flight. Called as a host connects. */
    fun narrowNow(host: AccessibilityService) {
        synchronized(lock) {
            if ((counts[host] ?: 0) == 0) setReach(host, wide = false)
        }
    }

    /** One invocation starts: the first one widens the host. Pair with [release]. */
    fun acquire(host: AccessibilityService) {
        synchronized(lock) {
            val count = counts[host] ?: 0
            counts[host] = count + 1
            if (count == 0) setReach(host, wide = true)
        }
    }

    /** One invocation ends: the last one narrows the host back to nothing. */
    fun release(host: AccessibilityService) {
        synchronized(lock) {
            val count = (counts[host] ?: 1) - 1
            if (count <= 0) {
                counts.remove(host)
                setReach(host, wide = false)
            } else {
                counts[host] = count
            }
        }
    }

    /** [block] with [host] widened for exactly that invocation. */
    fun <T> widened(host: AccessibilityService, block: () -> T): T {
        acquire(host)
        try {
            return block()
        } finally {
            release(host)
        }
    }

    /**
     * [change] on [host]'s service info under the reach lock, written back
     * only when it returns true. True when it was written.
     */
    fun withServiceInfo(host: AccessibilityService, change: (AccessibilityServiceInfo) -> Boolean): Boolean =
        synchronized(lock) {
            val info = host.serviceInfo ?: return false
            if (!change(info)) return false
            runCatching { host.serviceInfo = info }.isSuccess
        }

    private fun setReach(host: AccessibilityService, wide: Boolean) {
        runCatching {
            val info = host.serviceInfo ?: return
            info.eventTypes = if (wide) AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED else 0
            info.flags = reachFlags(info.flags, wide)
            host.serviceInfo = info
        }
    }

    /**
     * [flags] as a widen or narrow writes them: the interactive-windows
     * bit follows [wide], touch exploration is always stripped (see the
     * class doc), and every other bit is preserved.
     */
    fun reachFlags(flags: Int, wide: Boolean): Int {
        val interactive = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        val explore = AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
        val reached = if (wide) flags or interactive else flags and interactive.inv()
        return reached and explore.inv()
    }
}
