package com.wasimaster.wmkeyboard.core.shell

import org.junit.Assert.assertEquals
import org.junit.Test

/** The shell commands that reverse the grants with no system switch. */
class ShellRevokeCommandsTest {

    @Test
    fun `write secure settings is revoked for this user`() {
        assertEquals(
            "pm revoke --user 0 com.muse.ywmkeyboard " +
                "android.permission.WRITE_SECURE_SETTINGS",
            ShellGrants.revokeWriteSecureSettingsCommand("com.muse.ywmkeyboard", 0),
        )
    }

    @Test
    fun `codes reset the app op and rebind a listener that is on`() {
        assertEquals(
            "cmd appops set --user 10 com.muse.ywmkeyboard " +
                "RECEIVE_SENSITIVE_NOTIFICATIONS default && " +
                "{ cmd notification disallow_listener pkg/.Listener; " +
                "cmd notification allow_listener pkg/.Listener; }",
            ShellGrants.disallowSensitiveNotificationsCommand(
                "com.muse.ywmkeyboard",
                10,
                "pkg/.Listener",
                rebind = true,
            ),
        )
    }

    @Test
    fun `codes never turn a listener on to revoke themselves`() {
        assertEquals(
            "cmd appops set --user 0 com.muse.ywmkeyboard " +
                "RECEIVE_SENSITIVE_NOTIFICATIONS default",
            ShellGrants.disallowSensitiveNotificationsCommand(
                "com.muse.ywmkeyboard",
                0,
                "pkg/.Listener",
                rebind = false,
            ),
        )
    }
}
