package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.simprints.feature.dashboard.base.BaseScreenContent
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// No legacy reference exists for the splash (handoff section 4.1); compare with the flag-off screen on a device.
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class BaseComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun default() = capture("base_default")

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun landscape() = capture("base_default_landscape")

    @Test
    @Config(qualifiers = EXPANDED)
    fun expanded() = capture("base_default_expanded")

    private fun capture(name: String) {
        composeTestRule.setContent { SimComposeRoot { BaseScreenContent() } }
        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath(name))
    }
}
