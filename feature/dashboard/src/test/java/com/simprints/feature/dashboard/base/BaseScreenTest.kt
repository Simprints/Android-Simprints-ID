package com.simprints.feature.dashboard.base

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/** [BaseScreenContent] against fragment_base.xml (handoff CP-B1, P2-D13 insets, section 11.3 window sizes). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // captureToImage
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class BaseScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `logo has the legacy size and is centred above the bottom padding`() {
        composeTestRule.setContent { SimComposeRoot { BaseScreenContent() } }

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val logo = composeTestRule
            .onNodeWithTag(BaseTags.LOGO)
            .assertIsDisplayed()
            .assertWidthIsEqualTo(55.dp)
            .assertHeightIsEqualTo(55.dp)
            .getUnclippedBoundsInRoot()
        // 16dp start/end padding is symmetric; the 16dp bottom padding moves the centre up by 8dp.
        assertCentre(logo.left, logo.right, expected = (root.left + root.right) / 2)
        assertCentre(logo.top, logo.bottom, expected = (root.top + root.bottom - 16.dp) / 2)
    }

    @Test
    fun `background is the legacy blue over the whole screen`() {
        composeTestRule.setContent { SimComposeRoot { BaseScreenContent() } }

        val image = composeTestRule.onRoot().captureToImage().toPixelMap()

        val blue = Color(composeTestRule.activity.getColor(IDR.color.simprints_blue))
        assertThat(image[0, 0]).isEqualTo(blue)
        assertThat(image[image.width - 1, image.height - 1]).isEqualTo(blue)
    }

    @Test
    fun `logo is decorative and not actionable`() {
        composeTestRule.setContent { SimComposeRoot { BaseScreenContent() } }

        composeTestRule
            .onNodeWithTag(BaseTags.LOGO)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun `background fills the window behind the system bars and the logo is centred in the safe area`() {
        composeTestRule.setContent { SimComposeRoot { BaseScreenContent() } }
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val logo = composeTestRule.onNodeWithTag(BaseTags.LOGO).getUnclippedBoundsInRoot()
        val safeTop = root.top + TEST_STATUS_BAR_HEIGHT
        val safeBottom = root.bottom - TEST_NAVIGATION_BAR_HEIGHT - 16.dp
        assertCentre(logo.top, logo.bottom, expected = (safeTop + safeBottom) / 2)
        // The blue is drawn behind the status bar and the navigation bar too.
        val image = composeTestRule.onRoot().captureToImage().toPixelMap()
        val blue = Color(composeTestRule.activity.getColor(IDR.color.simprints_blue))
        assertThat(image[image.width / 2, 1]).isEqualTo(blue)
        assertThat(image[image.width / 2, image.height - 2]).isEqualTo(blue)
    }

    @Test
    fun `phone landscape shows the centred logo`() {
        setContentWithSize(DpSize(891.dp, 411.dp))

        val logo = composeTestRule.onNodeWithTag(BaseTags.LOGO).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertCentre(logo.left, logo.right, expected = 891.dp / 2)
        assertCentre(logo.top, logo.bottom, expected = (411.dp - 16.dp) / 2)
    }

    @Test
    fun `expanded width shows the centred logo`() {
        setContentWithSize(DpSize(1280.dp, 800.dp))

        val logo = composeTestRule.onNodeWithTag(BaseTags.LOGO).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertCentre(logo.left, logo.right, expected = 1280.dp / 2)
        assertCentre(logo.top, logo.bottom, expected = (800.dp - 16.dp) / 2)
    }

    private fun setContentWithSize(size: DpSize) {
        composeTestRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                SimComposeRoot { BaseScreenContent() }
            }
        }
    }

    // Within 1dp: pixel rounding, and ForcedSize lays the content out at a scaled density.
    private fun assertCentre(
        start: Dp,
        end: Dp,
        expected: Dp,
    ) {
        assertThat(((start + end) / 2).value).isWithin(1f).of(expected.value)
    }
}
