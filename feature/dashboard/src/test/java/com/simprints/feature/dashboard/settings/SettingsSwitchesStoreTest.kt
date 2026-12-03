package com.simprints.feature.dashboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.R
import kotlinx.coroutines.test.runTest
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

    // SW-S3 (PA-5): the keys of the legacy SwitchPreferenceCompat rows.
    @Test
    fun `store keys are the xml preference keys`() {
        assertThat(context.getString(R.string.preference_enable_audio_on_scan_complete_key))
            .isEqualTo("preference_enable_audio_on_scan_complete_key")
        assertThat(context.getString(R.string.preference_enable_face_auto_capture)).isEqualTo("preference_enable_face_auto_capture")

        store.setAudioAlertEnabled(true)
        store.setFaceAutoCaptureEnabled(false)

        assertThat(defaultPrefs.all).containsExactly(
            context.getString(R.string.preference_enable_audio_on_scan_complete_key),
            true,
            context.getString(R.string.preference_enable_face_auto_capture),
            false,
        )
    }

    // SW-S4 (PA-3): what AndroidX stores as the xml default is what the store returns for an unset key.
    @Test
    fun `xml defaults equal the store defaults`() {
        val unsetAudioAlert = store.isAudioAlertEnabled()
        val unsetFaceAutoCapture = store.isFaceAutoCaptureEnabled()

        PreferenceManager.setDefaultValues(context, R.xml.preference_general, true)

        assertThat(defaultPrefs.all).containsEntry("preference_enable_audio_on_scan_complete_key", unsetAudioAlert)
        assertThat(defaultPrefs.all).containsEntry("preference_enable_face_auto_capture", unsetFaceAutoCapture)
        assertThat(store.isAudioAlertEnabled()).isEqualTo(unsetAudioAlert)
        assertThat(store.isFaceAutoCaptureEnabled()).isEqualTo(unsetFaceAutoCapture)
    }

    // SW-S5 (PA-6): a write through the legacy AndroidX path reaches the store.
    @Test
    fun `a value written directly to the preferences is read and observed`() = runTest {
        store.observeAudioAlertEnabled().test {
            assertThat(awaitItem()).isFalse()

            defaultPrefs.edit().putBoolean("preference_enable_audio_on_scan_complete_key", true).apply()

            assertThat(awaitItem()).isTrue()
            assertThat(store.isAudioAlertEnabled()).isTrue()
            expectNoEvents()
        }
        store.observeFaceAutoCaptureEnabled().test {
            assertThat(awaitItem()).isTrue()

            defaultPrefs.edit().putBoolean("preference_enable_face_auto_capture", false).apply()

            assertThat(awaitItem()).isFalse()
            assertThat(store.isFaceAutoCaptureEnabled()).isFalse()
            expectNoEvents()
        }
    }

    // SW-S6
    @Test
    fun `observing the audio alert emits the current value, then each change of its own key only`() = runTest {
        store.setAudioAlertEnabled(true)

        store.observeAudioAlertEnabled().test {
            assertThat(awaitItem()).isTrue()

            store.setFaceAutoCaptureEnabled(false)
            defaultPrefs.edit().putString("another_key", "value").apply()
            expectNoEvents()

            store.setAudioAlertEnabled(false)
            assertThat(awaitItem()).isFalse()
            store.setAudioAlertEnabled(true)
            assertThat(awaitItem()).isTrue()
            expectNoEvents()
        }
    }

    // SW-S6
    @Test
    fun `observing face auto capture emits the current value, then each change of its own key only`() = runTest {
        store.observeFaceAutoCaptureEnabled().test {
            assertThat(awaitItem()).isTrue()

            store.setAudioAlertEnabled(true)
            defaultPrefs.edit().putString("another_key", "value").apply()
            expectNoEvents()

            store.setFaceAutoCaptureEnabled(false)
            assertThat(awaitItem()).isFalse()
            store.setFaceAutoCaptureEnabled(true)
            assertThat(awaitItem()).isTrue()
            expectNoEvents()
        }
    }
}
