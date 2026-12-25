package com.wasimaster.wmkeyboard.app

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The exact system screen each granted special-access row turns off on. */
@RunWith(RobolectricTestRunner::class)
class SpecialAccessTurnOffTest {

    private val pkg = "com.muse.ywmkeyboard"
    private val listener = ComponentName(pkg, "com.wasimaster.wmkeyboard.core.media.MediaNotificationListener")
    private val screen = ComponentName(pkg, "com.wasimaster.wmkeyboard.core.accessibility.ScreenContextService")

    @Test
    fun `notification access opens its own detail page first`() {
        val intents = SpecialAccess.NOTIFICATIONS.intents(listener, pkg)
        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, intents[0].action)
        assertEquals(
            listener.flattenToString(),
            intents[0].getStringExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME),
        )
        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, intents[1].action)
    }

    @Suppress("DEPRECATION")
    @Test
    fun `accessibility opens the exact service page, then the list`() {
        for (access in listOf(
            SpecialAccess.ACCESSIBILITY,
            SpecialAccess.SCREEN_CONTENT,
            SpecialAccess.SPLIT_SCREEN,
            SpecialAccess.SYSTEM_BUTTONS,
            SpecialAccess.TOUCH_MOUSE,
        )) {
            val intents = access.intents(screen, pkg)
            assertEquals("android.settings.ACCESSIBILITY_DETAILS_SETTINGS", intents[0].action)
            assertEquals(
                screen,
                intents[0].getParcelableExtra<ComponentName>(Intent.EXTRA_COMPONENT_NAME),
            )
            assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, intents[1].action)
        }
        // No component known: the list alone, never a detail page for nothing.
        assertEquals(
            listOf(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            SpecialAccess.SCREEN_CONTENT.intents(null, pkg).map { it.action },
        )
    }

    @Test
    fun `per-app screens carry this package`() {
        assertEquals(
            "package:$pkg",
            SpecialAccess.OVERLAY.intents(null, pkg)[0].dataString,
        )
        assertEquals(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            SpecialAccess.OVERLAY.intents(null, pkg)[0].action,
        )
        assertEquals(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            SpecialAccess.ALL_FILES.intents(null, pkg)[0].action,
        )
        assertEquals(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            SpecialAccess.INSTALL_UPDATES.intents(null, pkg)[0].action,
        )
        assertEquals(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            SpecialAccess.EXACT_ALARMS.intents(null, pkg)[0].action,
        )
        assertEquals(
            Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
            SpecialAccess.FULL_SCREEN.intents(null, pkg)[0].action,
        )
        for (access in SpecialAccess.entries) {
            assertTrue(
                access.intents(listener, pkg).all {
                    it.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0
                },
            )
        }
    }

    @Test
    fun `list-only screens are the exact list for that grant`() {
        assertEquals(
            Settings.ACTION_USAGE_ACCESS_SETTINGS,
            SpecialAccess.USAGE.intents(null, pkg).single().action,
        )
        assertEquals(
            Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
            SpecialAccess.DO_NOT_DISTURB.intents(null, pkg).single().action,
        )
    }
}
