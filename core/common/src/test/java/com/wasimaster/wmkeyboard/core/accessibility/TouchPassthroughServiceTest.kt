package com.wasimaster.wmkeyboard.core.accessibility

import android.accessibilityservice.AccessibilityServiceInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pass-through may mirror touch exploration only on positive proof that
 * another app is already exploring. Anything less and it would be the thing
 * switching explore-by-touch on, intercepting touches for a user with no
 * screen reader running.
 */
class TouchPassthroughServiceTest {

    private val explore = AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
    private val own = "com.muse.ywmkeyboard"

    private fun service(packageName: String?, flags: Int) =
        EnabledAccessibilityService(packageName, flags)

    @Test
    fun `no enabled services means no screen reader`() {
        assertFalse(otherPackageExploresByTouch(own, emptyList()))
    }

    @Test
    fun `another package exploring by touch is a screen reader`() {
        assertTrue(
            otherPackageExploresByTouch(
                own,
                listOf(service("com.google.android.marvin.talkback", explore)),
            ),
        )
    }

    @Test
    fun `another package without touch exploration is not`() {
        assertFalse(
            otherPackageExploresByTouch(
                own,
                listOf(service("com.example.other", 0)),
            ),
        )
    }

    @Test
    fun `own package never vouches for itself`() {
        // Both pass-through hosts enabled at once must not keep each other
        // alive after TalkBack goes away.
        assertFalse(
            otherPackageExploresByTouch(
                own,
                listOf(service(own, explore), service(own, explore)),
            ),
        )
    }

    @Test
    fun `unreadable package proves nothing`() {
        assertFalse(otherPackageExploresByTouch(own, listOf(service(null, explore))))
        assertFalse(otherPackageExploresByTouch(own, listOf(service("", explore))))
    }

    @Test
    fun `own flag beside a real reader still counts the reader`() {
        assertTrue(
            otherPackageExploresByTouch(
                own,
                listOf(
                    service(own, explore),
                    service("com.google.android.marvin.talkback", explore),
                ),
            ),
        )
    }
}
