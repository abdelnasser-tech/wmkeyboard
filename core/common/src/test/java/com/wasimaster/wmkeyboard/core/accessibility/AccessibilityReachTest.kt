package com.wasimaster.wmkeyboard.core.accessibility

import android.accessibilityservice.AccessibilityServiceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Idle narrowing must never be a route to explore-by-touch. Whatever a
 * widen or narrow writes, the touch-exploration flag is stripped, so a
 * screen read or split launch on the combined host cannot keep it alive
 * or write it back from a stale snapshot. The XML kill-switch
 * (canRequestTouchExplorationMode=false) is the other half of this.
 */
class AccessibilityReachTest {

    private val explore = AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
    private val interactive = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
    private val other = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS

    @Test
    fun `widening strips touch exploration and adds the window list`() {
        val flags = AccessibilityReach.reachFlags(explore or other, wide = true)
        assertEquals(0, flags and explore)
        assertTrue(flags and interactive != 0)
        assertTrue(flags and other != 0)
    }

    @Test
    fun `narrowing strips touch exploration and the window list`() {
        val flags = AccessibilityReach.reachFlags(explore or interactive or other, wide = false)
        assertEquals(0, flags and explore)
        assertEquals(0, flags and interactive)
        assertTrue(flags and other != 0)
    }

    @Test
    fun `idle flags stay idle`() {
        assertEquals(other, AccessibilityReach.reachFlags(other, wide = false))
        assertEquals(interactive or other, AccessibilityReach.reachFlags(other, wide = true))
    }
}
