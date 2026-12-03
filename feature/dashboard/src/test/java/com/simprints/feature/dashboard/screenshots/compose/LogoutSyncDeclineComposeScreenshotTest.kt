package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineScreenContent
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiState
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The logout sync decline screen in Compose, in the same states and with the same names as the legacy
 * LogoutSyncDeclineScreenshotTest (handoff section 13.5, P2-D9): the warning with its buttons, and the logout confirmation dialog
 * (a separate window, captured composited). Plus landscape and expanded variants of the default state, laid out for the window as
 * the route does.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class LogoutSyncDeclineComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun default() {
        setScreen(LogoutSyncDeclineUiState())

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("logout_sync_decline_default"))
    }

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `default landscape`() {
        setScreen(LogoutSyncDeclineUiState())

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("logout_sync_decline_default_landscape"))
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `default expanded`() {
        setScreen(LogoutSyncDeclineUiState())

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("logout_sync_decline_default_expanded"))
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `logout confirmation dialog`() {
        setScreen(LogoutSyncDeclineUiState(isLogoutConfirmationVisible = true))

        captureScreenRoboImage(composeScreenshotPath("logout_sync_decline_logout_confirmation"))
    }

    private fun setScreen(state: LogoutSyncDeclineUiState) {
        composeTestRule.setContent {
            SimComposeRoot {
                LogoutSyncDeclineScreenContent(
                    state = state,
                    layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
                    onNavigateUp = {},
                    onCancel = {},
                    onAction = {},
                )
            }
        }
        composeTestRule.waitForIdle()
    }
}
