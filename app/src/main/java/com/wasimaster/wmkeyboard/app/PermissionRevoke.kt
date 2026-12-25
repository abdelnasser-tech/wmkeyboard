package com.wasimaster.wmkeyboard.app

import android.Manifest
import android.os.Build

/** How a granted runtime permission is taken back on this Android version. */
internal enum class RuntimeRevokeRoute {
    /** API 33+: Context.revokeSelfPermissionsOnKill, in the app. */
    IN_APP,

    /** Below API 33 Android gives an app no self-revoke call; system Settings. */
    SYSTEM_SETTINGS,
}

internal fun runtimeRevokeRoute(sdkInt: Int): RuntimeRevokeRoute =
    if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
        RuntimeRevokeRoute.IN_APP
    } else {
        RuntimeRevokeRoute.SYSTEM_SETTINGS
    }

/**
 * Exactly what one Permissions row gives back: its own permission, plus a
 * companion that was only ever asked for as part of the same row (approximate
 * location beside precise, write beside read for the pre-Android-11 file
 * manager). A permission another row owns, such as read calendar beside
 * write calendar, stays granted; its own row is where it is revoked.
 * Only permissions currently granted are returned, because
 * revokeSelfPermissionsOnKill ignores the rest and the row must not claim
 * it revoked something it did not hold. AppOps is not a substitute here:
 * an app cannot set its own op modes without a signature permission, and
 * an ignored op would leave the grant itself in place.
 */
internal fun permissionsToRevoke(
    primary: String,
    alsoRequested: List<String>,
    granted: Set<String>,
): List<String> {
    val companions = when (primary) {
        Manifest.permission.ACCESS_FINE_LOCATION ->
            listOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        Manifest.permission.READ_EXTERNAL_STORAGE ->
            listOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        else -> emptyList()
    }
    return (listOf(primary) + alsoRequested.intersect(companions.toSet()))
        .distinct()
        .filter { it in granted }
}

/**
 * Whether a Permissions row reads Granted: exactly when it holds something
 * its own revoke would give back. Checking the primary alone mislabels an
 * approximate-only location grant (the Android 12 choice, coarse without
 * fine) as Not granted and sends its tap back into the request flow, leaving
 * the coarse grant with no revoke path on this screen. A companion another
 * row owns, such as read calendar beside write calendar, does not light
 * this row up, for the same reason [permissionsToRevoke] leaves it alone.
 */
internal fun permissionRowGranted(
    primary: String,
    alsoRequested: List<String>,
    granted: Set<String>,
): Boolean = permissionsToRevoke(primary, alsoRequested, granted).isNotEmpty()
