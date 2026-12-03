package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionItem
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionScreenContent
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionSection
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionUiState
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// The legacy FingerSelectionScreenshotTest state
private val TWO_SDKS = FingerSelectionUiState(
    sections = listOf(
        FingerSelectionSection(
            sdkName = "SimMatcher",
            items = listOf(
                FingerSelectionItem(TemplateIdentifier.LEFT_THUMB, 1),
                FingerSelectionItem(TemplateIdentifier.RIGHT_THUMB, 1),
                FingerSelectionItem(TemplateIdentifier.LEFT_INDEX_FINGER, 2),
            ),
        ),
        FingerSelectionSection(
            sdkName = "NEC",
            items = listOf(FingerSelectionItem(TemplateIdentifier.RIGHT_INDEX_FINGER, 1)),
        ),
    ),
)

/**
 * The finger selection screen in Compose (handoff section 13.5, P2-D9), expedited PR-8 profile: the legacy state with the legacy
 * name (`finger_selection_two_sdks`), nothing configured (the header row only, CP-F3), and the two SDKs in landscape and at an
 * expanded width (the header and rows constrained to 500dp, P2-D11), laid out for the window as the route does.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class FingerSelectionComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `two sdks`() {
        setScreen(TWO_SDKS)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("finger_selection_two_sdks"))
    }

    @Test
    fun empty() {
        setScreen(FingerSelectionUiState(sections = emptyList()))

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("finger_selection_empty"))
    }

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `two sdks landscape`() {
        setScreen(TWO_SDKS)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("finger_selection_two_sdks_landscape"))
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `two sdks expanded`() {
        setScreen(TWO_SDKS)

        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath("finger_selection_two_sdks_expanded"))
    }

    private fun setScreen(state: FingerSelectionUiState) {
        composeTestRule.setContent {
            SimComposeRoot {
                FingerSelectionScreenContent(
                    state = state,
                    layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
                    onNavigateUp = {},
                )
            }
        }
        composeTestRule.waitForIdle()
    }
}
