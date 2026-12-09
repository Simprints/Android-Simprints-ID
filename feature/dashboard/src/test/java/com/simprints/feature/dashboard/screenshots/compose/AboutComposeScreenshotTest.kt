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
import com.simprints.feature.dashboard.settings.about.AboutScreenContent
import com.simprints.feature.dashboard.settings.about.AboutUiState
import com.simprints.feature.dashboard.settings.about.RecordScope
import com.simprints.feature.dashboard.settings.about.SyncAndSearchConfig
import com.simprints.feature.dashboard.tools.di.FakeCoreModule
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

// The legacy AboutScreenshotTest state; the version and device ID are the legacy test's (FakeCoreModule)
private val ABOUT_LOADED = AboutUiState(
    syncAndSearchConfig = SyncAndSearchConfig(sync = RecordScope.PROJECT, search = RecordScope.MODULE),
    isScannerVersionVisible = true,
    lastScannerVersion = "SP424242",
)

/**
 * The about screen in Compose, with the same names as the legacy AboutScreenshotTest (handoff section 13.5, P2-D9; expedited PR-9
 * profile): a fingerprint project (the scanner version shown) and the logout confirmation dialog (a separate window, captured
 * composited), plus the expanded variant of the fingerprint state, laid out for the window as the route does.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class AboutComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun fingerprint() {
        setScreen(ABOUT_LOADED)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("about_fingerprint"))
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `logout confirmation dialog`() {
        setScreen(ABOUT_LOADED.copy(isLogoutConfirmationVisible = true))

        captureScreenRoboImage(composeScreenshotPath("about_logout_confirmation"))
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `fingerprint expanded`() {
        setScreen(ABOUT_LOADED)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("about_fingerprint_expanded"))
    }

    private fun setScreen(state: AboutUiState) {
        composeTestRule.setContent {
            // The app theme, as DashboardActivity runs with: the preference rows' side padding comes from it (24dp from sw600dp)
            val appThemed = ContextThemeWrapper(LocalContext.current, IDR.style.Theme_Simprints)
            CompositionLocalProvider(LocalContext provides appThemed) {
                SimComposeRoot {
                    AboutScreenContent(
                        state = state,
                        packageVersionName = FakeCoreModule.PACKAGE_VERSION_NAME,
                        deviceId = FakeCoreModule.DEVICE_ID,
                        layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
                        onNavigateUp = {},
                        onCopyDeviceId = {},
                        onAction = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }
}
