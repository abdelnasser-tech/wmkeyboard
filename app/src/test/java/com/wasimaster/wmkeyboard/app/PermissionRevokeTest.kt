package com.wasimaster.wmkeyboard.app

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a granted Permissions row gives back, and where. */
class PermissionRevokeTest {

    @Test
    fun `in-app revoke starts at API 33`() {
        assertEquals(RuntimeRevokeRoute.SYSTEM_SETTINGS, runtimeRevokeRoute(24))
        assertEquals(RuntimeRevokeRoute.SYSTEM_SETTINGS, runtimeRevokeRoute(32))
        assertEquals(RuntimeRevokeRoute.IN_APP, runtimeRevokeRoute(33))
        assertEquals(RuntimeRevokeRoute.IN_APP, runtimeRevokeRoute(36))
    }

    @Test
    fun `location gives back precise and approximate together`() {
        assertEquals(
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            permissionsToRevoke(
                Manifest.permission.ACCESS_FINE_LOCATION,
                listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                setOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            ),
        )
    }

    @Test
    fun `write calendar leaves read calendar to its own row`() {
        assertEquals(
            listOf(Manifest.permission.WRITE_CALENDAR),
            permissionsToRevoke(
                Manifest.permission.WRITE_CALENDAR,
                listOf(Manifest.permission.READ_CALENDAR),
                setOf(Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CALENDAR),
            ),
        )
    }

    @Test
    fun `pre-Android-11 files give back read and write together`() {
        assertEquals(
            listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ),
            permissionsToRevoke(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                listOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                setOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ),
            ),
        )
    }

    @Test
    fun `approximate-only location reads granted so it can be revoked`() {
        // The Android 12 choice: coarse granted, fine refused. The row must
        // offer revoke, not send the tap back into the request flow.
        assertTrue(
            permissionRowGranted(
                Manifest.permission.ACCESS_FINE_LOCATION,
                listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                setOf(Manifest.permission.ACCESS_COARSE_LOCATION),
            ),
        )
        assertTrue(
            permissionRowGranted(
                Manifest.permission.ACCESS_FINE_LOCATION,
                listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                setOf(Manifest.permission.ACCESS_FINE_LOCATION),
            ),
        )
        assertFalse(
            permissionRowGranted(
                Manifest.permission.ACCESS_FINE_LOCATION,
                listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                emptySet(),
            ),
        )
        // And the revoke set for that state is coarse alone, never fine.
        assertEquals(
            listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
            permissionsToRevoke(
                Manifest.permission.ACCESS_FINE_LOCATION,
                listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                setOf(Manifest.permission.ACCESS_COARSE_LOCATION),
            ),
        )
    }

    @Test
    fun `read calendar alone does not light up the write calendar row`() {
        assertFalse(
            permissionRowGranted(
                Manifest.permission.WRITE_CALENDAR,
                listOf(Manifest.permission.READ_CALENDAR),
                setOf(Manifest.permission.READ_CALENDAR),
            ),
        )
        assertTrue(
            permissionRowGranted(
                Manifest.permission.WRITE_CALENDAR,
                listOf(Manifest.permission.READ_CALENDAR),
                setOf(Manifest.permission.WRITE_CALENDAR),
            ),
        )
    }

    @Test
    fun `a permission not held is never claimed revoked`() {
        assertEquals(
            emptyList<String>(),
            permissionsToRevoke(Manifest.permission.CAMERA, emptyList(), emptySet()),
        )
        assertEquals(
            listOf(Manifest.permission.RECORD_AUDIO),
            permissionsToRevoke(
                Manifest.permission.RECORD_AUDIO,
                emptyList(),
                setOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA),
            ),
        )
    }
}
