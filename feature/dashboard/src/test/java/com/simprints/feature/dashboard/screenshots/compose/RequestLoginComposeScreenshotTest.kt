package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.simprints.feature.dashboard.requestlogin.LogoutReason
import com.simprints.feature.dashboard.requestlogin.RequestLoginScreenContent
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Same values as the legacy RequestLoginScreenshotTest (FakeCoreModule "deviceId" / "version", same reason texts).
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class RequestLoginComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun default() {
        setScreen(logoutReason = null)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("request_login_default"))
    }

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun landscape() {
        setScreen(logoutReason = null)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("request_login_default_landscape"))
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun expanded() {
        setScreen(logoutReason = null)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("request_login_default_expanded"))
    }

    // The dialog is a separate window, so every window is captured composited.
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `logout reason dialog`() {
        setScreen(
            logoutReason = LogoutReason(
                title = "Logged out",
                body = "The project configuration has changed. Please log in again.",
            ),
        )
        composeTestRule.waitForIdle()

        captureScreenRoboImage(composeScreenshotPath("request_login_logout_reason"))
    }

    private fun setScreen(logoutReason: LogoutReason?) {
        composeTestRule.setContent {
            SimComposeRoot {
                RequestLoginScreenContent(
                    deviceId = "deviceId",
                    versionName = "version",
                    logoutReason = logoutReason,
                    onLogoClick = {},
                    onLogoutReasonDismissed = {},
                )
            }
        }
    }
}
