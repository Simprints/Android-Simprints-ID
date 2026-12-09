package com.simprints.feature.dashboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * The two Settings switch values.
 *
 * File, keys and defaults are a cross-module contract: they are the ones earlier versions wrote through AndroidX Preference (so
 * saved values are kept), `:face:capture` reads the face key and `:fingerprint:capture` reads the audio key, each with the same
 * default. Do not change them.
 */
internal class SettingsSwitchesStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    // The file AndroidX Preference persists to: <packageName>_preferences.
    private val prefs: SharedPreferences by lazy { PreferenceManager.getDefaultSharedPreferences(context) }

    fun isAudioAlertEnabled(): Boolean = prefs.getBoolean(AUDIO_ALERT_KEY, AUDIO_ALERT_DEFAULT)

    fun isFaceAutoCaptureEnabled(): Boolean = prefs.getBoolean(FACE_AUTO_CAPTURE_KEY, FACE_AUTO_CAPTURE_DEFAULT)

    // apply(), as AndroidX Preference did.
    fun setAudioAlertEnabled(isEnabled: Boolean) {
        prefs.edit { putBoolean(AUDIO_ALERT_KEY, isEnabled) }
    }

    fun setFaceAutoCaptureEnabled(isEnabled: Boolean) {
        prefs.edit { putBoolean(FACE_AUTO_CAPTURE_KEY, isEnabled) }
    }

    private companion object {
        const val AUDIO_ALERT_KEY = "preference_enable_audio_on_scan_complete_key"
        const val AUDIO_ALERT_DEFAULT = false

        const val FACE_AUTO_CAPTURE_KEY = "preference_enable_face_auto_capture"
        const val FACE_AUTO_CAPTURE_DEFAULT = true
    }
}
