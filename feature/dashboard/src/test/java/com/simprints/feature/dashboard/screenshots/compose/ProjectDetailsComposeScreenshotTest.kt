package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsCardContent
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.screenshots.PROJECT_DETAILS_LOADED
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The project details card in Compose, in the same states and with the same names as the legacy ProjectDetailsScreenshotTest
 * (handoff section 13.5, P2-D9): the card at the top of a white window, full width, as the legacy Fragment in its test
 * container. Plus landscape and expanded variants of the loaded state and the not-loaded state (no legacy reference).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class ProjectDetailsComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun loaded() = capture(PROJECT_DETAILS_LOADED, "project_details_loaded")

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `loaded landscape`() = capture(PROJECT_DETAILS_LOADED, "project_details_loaded_landscape")

    @Test
    @Config(qualifiers = EXPANDED)
    fun `loaded expanded`() = capture(PROJECT_DETAILS_LOADED, "project_details_loaded_expanded")

    @Test
    fun `loaded without scanner`() = capture(PROJECT_DETAILS_LOADED.copy(lastScanner = ""), "project_details_no_scanner")

    // XML default before the first load: the card with three empty lines (CP-P1).
    @Test
    fun `not loaded yet`() = capture(ProjectDetailsUiState.NotLoaded, "project_details_not_loaded")

    private fun capture(
        state: ProjectDetailsUiState,
        name: String,
    ) {
        composeTestRule.setContent {
            SimComposeRoot {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SimTheme.colors.background),
                ) {
                    ProjectDetailsCardContent(state = state, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath(name))
    }
}
