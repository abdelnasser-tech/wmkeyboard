package com.wasimaster.wmkeyboard.core.settings

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey

/**
 * The DataStore key of the smart dash. Its own object because
 * SettingsRepository's class initialiser, which holds most keys, is near
 * its size limit.
 */
internal object SmartDashPrefs {
    private val SMART_DASH = booleanPreferencesKey("smart_dash")

    /** [AutoTextSettings.smartDash] as stored, or null when it never was. */
    fun smartDash(p: Preferences): Boolean? = p[SMART_DASH]

    fun setSmartDash(p: MutablePreferences, value: Boolean) {
        p[SMART_DASH] = value
    }
}
