package com.simprints.feature.dashboard.screenshots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.settings.SettingsFragment
import com.simprints.feature.dashboard.settings.SettingsUiEffect
import com.simprints.feature.dashboard.settings.SettingsUiState
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.mockk
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val SETTINGS_LOADED = SettingsUiState(
    isFingerprintSettingsVisible = true,
    isFaceAutoCaptureVisible = false,
    languageCode = "en",
    languageOptions = listOf("en", "am", "fr", "om"),
    configLastUpdated = "5 minutes ago",
)

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SettingsScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val viewModel = mockk<SettingsViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<SettingsUiState, SettingsUiEffect>

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(SettingsUiState())
    }

    // Fingerprint project: finger selection and the audio alert are shown.
    @Test
    fun fingerprint() {
        mvi.state.value = SETTINGS_LOADED
        launchFragmentInHiltContainer<SettingsFragment>(themeResId = APP_THEME)

        captureRoot("settings_fingerprint")
    }

    // Face project: fingerprint settings hidden, face auto capture shown.
    @Test
    fun face() {
        mvi.state.value = SETTINGS_LOADED.copy(isFingerprintSettingsVisible = false, isFaceAutoCaptureVisible = true)
        launchFragmentInHiltContainer<SettingsFragment>(themeResId = APP_THEME)

        captureRoot("settings_face")
    }

    @Test
    fun `config update scheduled`() {
        mvi.state.value = SETTINGS_LOADED.copy(isConfigUpdateScheduled = true)
        launchFragmentInHiltContainer<SettingsFragment>(themeResId = APP_THEME)

        captureRoot("settings_config_update_scheduled")
    }

    @Test
    fun `language dialog`() {
        mvi.state.value = SETTINGS_LOADED.copy(isLanguageDialogVisible = true)
        launchFragmentInHiltContainer<SettingsFragment>(themeResId = APP_THEME)

        captureScreen("settings_language_dialog")
    }
}
