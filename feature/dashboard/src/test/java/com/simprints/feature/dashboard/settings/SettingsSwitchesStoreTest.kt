package com.simprints.feature.dashboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsSwitchesStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    // Obtained exactly as the readers in :face:capture and :fingerprint:capture do.
    private val defaultPrefs: SharedPreferences
        get() = PreferenceManager.getDefaultSharedPreferences(context)

    private lateinit var store: SettingsSwitchesStore

    @Before
    fun setUp() {
        defaultPrefs.edit().clear().commit()
        store = SettingsSwitchesStore(context)
    }

    // SW-S1 (PA-3)
    @Test
    fun `unset values read as audio alert off and face auto capture on`() {
        assertThat(store.isAudioAlertEnabled()).isFalse()
        assertThat(store.isFaceAutoCaptureEnabled()).isTrue()
    }

    // SW-S2 (PA-5): the literal keys and defaults the capture modules read.
    @Test
    fun `setters write to the keys the capture modules read`() {
        store.setAudioAlertEnabled(true)
        store.setFaceAutoCaptureEnabled(false)

        assertThat(defaultPrefs.getBoolean("preference_enable_audio_on_scan_complete_key", false)).isTrue()
        assertThat(defaultPrefs.getBoolean("preference_enable_face_auto_capture", true)).isFalse()

        store.setAudioAlertEnabled(false)
        store.setFaceAutoCaptureEnabled(true)

        assertThat(defaultPrefs.getBoolean("preference_enable_audio_on_scan_complete_key", true)).isFalse()
        assertThat(defaultPrefs.getBoolean("preference_enable_face_auto_capture", false)).isTrue()
        assertThat(defaultPrefs.all.keys)
            .containsExactly("preference_enable_audio_on_scan_complete_key", "preference_enable_face_auto_capture")
    }

    // Values saved by earlier versions (written through AndroidX Preference) are read as they are.
    @Test
    fun `a value written directly to the preferences is read`() {
        defaultPrefs.edit().putBoolean("preference_enable_audio_on_scan_complete_key", true).apply()
        defaultPrefs.edit().putBoolean("preference_enable_face_auto_capture", false).apply()

        assertThat(store.isAudioAlertEnabled()).isTrue()
        assertThat(store.isFaceAutoCaptureEnabled()).isFalse()
    }
}
