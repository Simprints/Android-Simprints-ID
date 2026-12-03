package com.simprints.feature.dashboard.screenshots.compose

import android.view.ContextThemeWrapper
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.feature.dashboard.settings.SettingsScreenContent
import com.simprints.feature.dashboard.settings.SettingsUiState
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

// The legacy SettingsScreenshotTest state
private val SETTINGS_LOADED = SettingsUiState(
    isFingerprintSettingsVisible = true,
    isFaceAutoCaptureVisible = false,
    languageCode = "en",
    languageOptions = listOf("en", "am", "fr", "om"),
    configLastUpdated = "5 minutes ago",
)

/**
 * The settings screen in Compose, in the same states and with the same names as the legacy SettingsScreenshotTest (handoff section
 * 13.5, P2-D9): a fingerprint project (finger selection and the audio switch), a face project (the auto-capture switch, on by its
 * XML default), the configuration update scheduled, and the language dialog (a separate window, captured composited). Plus
 * landscape and expanded variants of the fingerprint state, laid out for the window as the route does.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SettingsComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun fingerprint() {
        setScreen(SETTINGS_LOADED)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("settings_fingerprint"))
    }

    @Test
    fun face() {
        setScreen(SETTINGS_LOADED.copy(isFingerprintSettingsVisible = false, isFaceAutoCaptureVisible = true))

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("settings_face"))
    }

    @Test
    fun `config update scheduled`() {
        setScreen(SETTINGS_LOADED.copy(isConfigUpdateScheduled = true))

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("settings_config_update_scheduled"))
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `language dialog`() {
        setScreen(SETTINGS_LOADED.copy(isLanguageDialogVisible = true))

        captureScreenRoboImage(composeScreenshotPath("settings_language_dialog"))
    }

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `fingerprint landscape`() {
        setScreen(SETTINGS_LOADED)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("settings_fingerprint_landscape"))
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `fingerprint expanded`() {
        setScreen(SETTINGS_LOADED)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("settings_fingerprint_expanded"))
    }

    private fun setScreen(state: SettingsUiState) {
        composeTestRule.setContent {
            // The app theme, as DashboardActivity runs with: the preference rows' side padding comes from it (24dp from sw600dp)
            val appThemed = ContextThemeWrapper(LocalContext.current, IDR.style.Theme_Simprints)
            CompositionLocalProvider(LocalContext provides appThemed) {
                SimComposeRoot {
                    SettingsScreenContent(
                        state = state,
                        layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
                        onNavigateUp = {},
                        onOpenFingerSelection = {},
                        onOpenSyncInfo = {},
                        onOpenAbout = {},
                        onAction = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }
}
