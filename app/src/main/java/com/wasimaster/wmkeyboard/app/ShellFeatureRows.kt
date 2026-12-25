package com.wasimaster.wmkeyboard.app

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.wasimaster.wmkeyboard.core.ui.stringResource
import com.wasimaster.wmkeyboard.core.util.safeString
import com.wasimaster.wmkeyboard.core.util.AppToast as Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wasimaster.wmkeyboard.R
import com.wasimaster.wmkeyboard.app.launcher.LauncherShizukuRow
import com.wasimaster.wmkeyboard.core.accessibility.AccessibilityEntries
import com.wasimaster.wmkeyboard.core.accessibility.ScreenContextService
import com.wasimaster.wmkeyboard.core.media.hasNotificationAccess
import com.wasimaster.wmkeyboard.core.otp.NotificationOtpCapture
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository
import com.wasimaster.wmkeyboard.core.shell.ShellAccess
import com.wasimaster.wmkeyboard.core.shell.ShellFeatures
import com.wasimaster.wmkeyboard.core.shell.ShellGrants
import kotlinx.coroutines.launch

private const val IME_SERVICE = "com.wasimaster.wmkeyboard.ime.WMKeyboardService"
private const val LISTENER_SERVICE = "com.wasimaster.wmkeyboard.core.media.MediaNotificationListener"
private const val SPELL_SERVICE = "com.wasimaster.wmkeyboard.spell.HarperSpellCheckerService"

/**
 * Privacy › Permissions › Shizuku or root: what the keyboard can do with a
 * shell door open, behind one master switch, in the F-Droid and GitHub
 * builds only ([ShellFeatures.offered]). A granted row is taken back from
 * the same row: on the exact system screen where Android has one, and
 * through the shell where it does not (codes, write secure settings).
 */
@Composable
internal fun ShellFeaturesGroup(repository: SettingsRepository) {
    if (!ShellFeatures.offered) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(ShellFeatures.isEnabled(context)) }
    var readsScreen by remember { mutableStateOf(ShellFeatures.replyReadsScreenSetting(context)) }
    var captures by remember { mutableStateOf(ShellFeatures.capturesScreenSetting(context)) }
    // Bumped after each grant, so the rows re-read what changed.
    var version by remember { mutableIntStateOf(0) }
    var confirmingRevokeAll by remember { mutableStateOf(false) }
    var confirmingCodes by remember { mutableStateOf(false) }
    var confirmingSecureSettings by remember { mutableStateOf(false) }
    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = null)
    val useRoot = settings?.launcher?.useRoot ?: false
    LaunchedEffect(useRoot) { ShellAccess.rootAllowed = useRoot }
    val shizuku by ShellAccess.shizukuGranted.collectAsState()
    val ready = shizuku || (useRoot && ShellAccess.suPresent)

    fun report(result: Boolean?) {
        version++
        val refusal = ShellGrants.lastRefusal
        val text = when {
            result == true -> context.getString(R.string.shell_access_result_done)
            // Android's own words, where it gave any (#1628).
            result == false && refusal != null -> context.safeString(R.string.shell_access_result_refused, refusal)
            result == false -> context.getString(R.string.shell_access_result_failed)
            // A door is open, so "allow the keyboard first" is not it: Shizuku
            // or Sui said yes and then never ran the command.
            shizuku -> context.getString(R.string.shell_access_result_not_started)
            else -> context.getString(R.string.shell_access_result_no_access)
        }
        Toast.makeText(context, text, if (result == true) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
    }

    fun run(block: suspend () -> Boolean?) {
        if (!ready) {
            report(null)
            return
        }
        scope.launch { report(block()) }
    }

    SettingsGroup(
        stringResource(R.string.shell_access_group_title),
        info = stringResource(R.string.shell_access_group_info),
    ) {
        item {
            ToggleSetting(
                R.string.shell_access_enabled_title,
                stringResource(R.string.shell_access_enabled_subtitle),
                enabled,
                default = false,
                info = stringResource(R.string.shell_access_enabled_info),
            ) {
                enabled = it
                ShellFeatures.setEnabled(context, it)
            }
        }
        item(visible = enabled) { LauncherShizukuRow() }
        item(visible = enabled && ShellAccess.suPresent, waitsOnSetting = ShellAccess.suPresent) {
            ToggleSetting(
                R.string.tooldetail_launcher_root_title,
                stringResource(R.string.tooldetail_launcher_root_subtitle),
                useRoot,
                info = stringResource(R.string.tooldetail_launcher_root_info),
                default = false,
            ) {
                ShellAccess.rootAllowed = it
                scope.launch { repository.setLauncherUseRoot(it) }
            }
        }
        item(visible = enabled) {
            val isDefault = rememberGrantState({
                val current = Settings.Secure.getString(
                    it.contentResolver,
                    Settings.Secure.DEFAULT_INPUT_METHOD,
                )
                ComponentName.unflattenFromString(current.orEmpty()) ==
                    ComponentName(it.packageName, IME_SERVICE)
            }, version)
            NavRow(
                R.string.shell_access_default_keyboard_title,
                permissionActionSubtitle(
                    R.string.shell_access_default_keyboard_subtitle,
                    isDefault,
                    R.string.privacy_permissions_tap_to_turn_off,
                    R.string.privacy_permissions_tap_to_turn_on,
                ),
                value = statusText(isDefault),
            ) {
                if (isDefault) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    }
                } else {
                    run { ShellGrants.makeDefaultKeyboard(context, IME_SERVICE) }
                }
            }
        }
        item(visible = enabled) {
            val missing = rememberResumedValue(version) {
                ShellGrants.missingRuntimePermissions(it).size
            }
            NavRow(
                R.string.shell_access_grant_permissions_title,
                permissionActionSubtitle(
                    R.string.shell_access_grant_permissions_subtitle,
                    missing == 0,
                    R.string.shell_access_tap_to_revoke_all,
                ),
                value = if (missing == 0) stringResource(R.string.privacy_permissions_status_granted) else missing.toString(),
            ) {
                if (missing == 0) {
                    confirmingRevokeAll = true
                    return@NavRow
                }
                if (!ready) {
                    report(null)
                    return@NavRow
                }
                scope.launch {
                    val outcome = ShellGrants.grantRuntimePermissions(context)
                    if (outcome != null && outcome.granted in 1 until outcome.asked) {
                        // Some went through: say how many, not a flat "Done"
                        // that leaves the row's count unexplained.
                        version++
                        Toast.makeText(
                            context,
                            context.safeString(R.string.shell_access_result_partial, outcome.granted, outcome.asked),
                            Toast.LENGTH_LONG,
                        ).show()
                    } else {
                        report(outcome?.let { it.granted > 0 })
                    }
                }
            }
        }
        item(visible = enabled) {
            val granted = rememberGrantState(::hasNotificationAccess, version)
            NavRow(
                R.string.shell_access_notification_access_title,
                permissionActionSubtitle(
                    R.string.shell_access_notification_access_subtitle,
                    granted,
                    R.string.privacy_permissions_tap_to_turn_off,
                ),
                value = statusText(granted),
            ) {
                if (granted) {
                    SpecialAccess.NOTIFICATIONS.openTurnOffSettings(
                        context,
                        ComponentName(context.packageName, LISTENER_SERVICE),
                    )
                } else {
                    run { ShellGrants.allowNotificationListener(context, LISTENER_SERVICE) }
                }
            }
        }
        item(visible = enabled && android.os.Build.VERSION.SDK_INT >= 35, waitsOnSetting = android.os.Build.VERSION.SDK_INT >= 35) {
            val granted = rememberGrantState({ ShellGrants.readsSensitiveNotifications(it) }, version)
            NavRow(
                R.string.shell_access_sensitive_codes_title,
                permissionActionSubtitle(
                    R.string.shell_access_sensitive_codes_subtitle,
                    granted,
                    R.string.privacy_permissions_tap_to_revoke,
                ),
                value = statusText(granted),
            ) {
                if (granted) {
                    confirmingCodes = true
                } else {
                    run {
                        ShellGrants.allowSensitiveNotifications(context, LISTENER_SERVICE)
                            ?.also { if (it) NotificationOtpCapture.clearRedacted(context) }
                    }
                }
            }
        }
        item(visible = enabled) {
            val granted = rememberGrantState({ ScreenContextService.isEnabled(it) }, version)
            NavRow(
                R.string.shell_access_screen_content_title,
                permissionActionSubtitle(
                    R.string.shell_access_screen_content_subtitle,
                    granted,
                    R.string.privacy_permissions_tap_to_turn_off,
                ),
                value = statusText(granted),
            ) {
                if (granted) {
                    SpecialAccess.SCREEN_CONTENT.openTurnOffSettings(
                        context,
                        AccessibilityEntries.activeComponent(context, ScreenContextService::class.java),
                    )
                } else {
                    // The single entry, when the user chose one, stands in for it.
                    val service = AccessibilityEntries.activeComponent(context, ScreenContextService::class.java)
                    run { ShellGrants.enableAccessibilityService(context, service.className) }
                }
            }
        }
        item(visible = enabled) {
            val granted = rememberGrantState({ ShellGrants.canWriteSecureSettings(it) }, version)
            NavRow(
                R.string.shell_access_secure_settings_title,
                permissionActionSubtitle(
                    R.string.shell_access_secure_settings_subtitle,
                    granted,
                    R.string.privacy_permissions_tap_to_revoke,
                ),
                value = statusText(granted),
            ) {
                if (granted) {
                    confirmingSecureSettings = true
                } else {
                    run { ShellGrants.grantWriteSecureSettings(context) }
                }
            }
        }
        item(visible = enabled) {
            val chosen = rememberGrantState({ ShellGrants.isSpellChecker(it, SPELL_SERVICE) }, version)
            NavRow(
                R.string.shell_access_spell_checker_title,
                permissionActionSubtitle(
                    R.string.shell_access_spell_checker_subtitle,
                    chosen,
                    R.string.privacy_permissions_tap_to_turn_off,
                ),
                value = statusText(chosen),
            ) {
                if (chosen) {
                    // Android's Spell checker screen, where another checker
                    // is picked or spell checking is turned off.
                    openSpellCheckerSettings(context)
                } else {
                    run { ShellGrants.useSpellChecker(context, SPELL_SERVICE) }
                }
            }
        }
        item(visible = enabled) {
            ToggleSetting(
                R.string.shell_access_reply_screen_title,
                stringResource(R.string.shell_access_reply_screen_subtitle),
                readsScreen,
                default = false,
                info = stringResource(R.string.shell_access_reply_screen_info),
            ) {
                readsScreen = it
                ShellFeatures.setReplyReadsScreen(context, it)
            }
        }
        item(visible = enabled) {
            ToggleSetting(
                R.string.shell_access_capture_title,
                stringResource(R.string.shell_access_capture_subtitle),
                captures,
                default = false,
                info = stringResource(R.string.shell_access_capture_info),
            ) {
                captures = it
                ShellFeatures.setCapturesScreen(context, it)
            }
        }
    }

    if (confirmingRevokeAll) {
        val inApp = runtimeRevokeRoute(Build.VERSION.SDK_INT) == RuntimeRevokeRoute.IN_APP
        RevokeConfirmDialog(
            title = stringResource(R.string.shell_access_revoke_all_confirm_title),
            body = stringResource(
                if (inApp) {
                    R.string.shell_access_revoke_all_confirm_body_in_app
                } else {
                    R.string.privacy_permissions_revoke_confirm_body_system
                },
            ),
            confirmLabel = stringResource(
                if (inApp) {
                    R.string.privacy_permissions_revoke_action
                } else {
                    R.string.privacy_permissions_open_settings_action
                },
            ),
            onDismiss = { confirmingRevokeAll = false },
            onConfirm = {
                confirmingRevokeAll = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val held = ShellGrants.grantedRuntimePermissions(context)
                    val queued = held.isNotEmpty() && runCatching {
                        context.revokeSelfPermissionsOnKill(held)
                    }.isSuccess
                    if (queued) {
                        version++
                        Toast.makeText(
                            context,
                            R.string.privacy_permissions_revoke_pending,
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                } else {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData("package:${context.packageName}".toUri()),
                        )
                    }
                }
            },
        )
    }
    if (confirmingCodes) {
        RevokeConfirmDialog(
            title = stringResource(R.string.shell_access_sensitive_codes_confirm_title),
            body = stringResource(R.string.shell_access_sensitive_codes_confirm_body),
            confirmLabel = stringResource(R.string.privacy_permissions_revoke_action),
            onDismiss = { confirmingCodes = false },
            onConfirm = {
                confirmingCodes = false
                run { ShellGrants.disallowSensitiveNotifications(context, LISTENER_SERVICE) }
            },
        )
    }
    if (confirmingSecureSettings) {
        RevokeConfirmDialog(
            title = stringResource(R.string.shell_access_secure_settings_confirm_title),
            body = stringResource(R.string.shell_access_secure_settings_confirm_body),
            confirmLabel = stringResource(R.string.privacy_permissions_revoke_action),
            onDismiss = { confirmingSecureSettings = false },
            onConfirm = {
                confirmingSecureSettings = false
                run { ShellGrants.revokeWriteSecureSettings(context) }
            },
        )
    }
}

@Composable
private fun statusText(on: Boolean): String = stringResource(
    if (on) R.string.privacy_permissions_status_granted else R.string.privacy_permissions_status_not_granted,
)
