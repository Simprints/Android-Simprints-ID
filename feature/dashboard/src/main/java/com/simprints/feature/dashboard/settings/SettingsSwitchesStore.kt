package com.simprints.feature.dashboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.simprints.core.tools.extensions.onUpdate
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * The two Settings switch values.
 *
 * File, keys and defaults are a cross-module contract: the legacy SwitchPreferenceCompat rows in preference_general.xml write the same
 * keys through AndroidX Preference, `:face:capture` reads the face key and `:fingerprint:capture` reads the audio key, each with the same
 * default. Do not change them.
 */
internal class SettingsSwitchesStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    // The file AndroidX Preference persists to: <packageName>_preferences.
    private val prefs: SharedPreferences by lazy { PreferenceManager.getDefaultSharedPreferences(context) }

    fun isAudioAlertEnabled(): Boolean = prefs.getBoolean(AUDIO_ALERT_KEY, AUDIO_ALERT_DEFAULT)

    fun isFaceAutoCaptureEnabled(): Boolean = prefs.getBoolean(FACE_AUTO_CAPTURE_KEY, FACE_AUTO_CAPTURE_DEFAULT)

    // Current value on collection, then every change of the key, whoever writes it.
    fun observeAudioAlertEnabled(): Flow<Boolean> = prefs.onUpdate(AUDIO_ALERT_KEY, AUDIO_ALERT_DEFAULT)

    fun observeFaceAutoCaptureEnabled(): Flow<Boolean> = prefs.onUpdate(FACE_AUTO_CAPTURE_KEY, FACE_AUTO_CAPTURE_DEFAULT)

    // apply(), as AndroidX Preference does.
    fun setAudioAlertEnabled(isEnabled: Boolean) {
        prefs.edit { putBoolean(AUDIO_ALERT_KEY, isEnabled) }
    }

    fun setFaceAutoCaptureEnabled(isEnabled: Boolean) {
        prefs.edit { putBoolean(FACE_AUTO_CAPTURE_KEY, isEnabled) }
    }

    private companion object {
        // Same values as R.string.preference_enable_audio_on_scan_complete_key and its android:defaultValue.
        const val AUDIO_ALERT_KEY = "preference_enable_audio_on_scan_complete_key"
        const val AUDIO_ALERT_DEFAULT = false

        // Same values as R.string.preference_enable_face_auto_capture and its android:defaultValue.
        const val FACE_AUTO_CAPTURE_KEY = "preference_enable_face_auto_capture"
        const val FACE_AUTO_CAPTURE_DEFAULT = true
    }
}
