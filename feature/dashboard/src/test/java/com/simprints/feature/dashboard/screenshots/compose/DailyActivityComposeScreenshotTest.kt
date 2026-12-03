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
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityCardContent
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.screenshots.DAILY_ACTIVITY_ALL_COUNTS
import com.simprints.feature.dashboard.screenshots.DAILY_ACTIVITY_EMPTY
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The daily activity card in Compose, in the same states and with the same names as the legacy DailyActivityScreenshotTest
 * (handoff section 13.5, P2-D9): the card at the top of a white window, full width, as the legacy Fragment in its test
 * container. Plus landscape and expanded variants of the all-counts state.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class DailyActivityComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `all counts`() = capture(DAILY_ACTIVITY_ALL_COUNTS, "daily_activity_all_counts")

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `all counts landscape`() = capture(DAILY_ACTIVITY_ALL_COUNTS, "daily_activity_all_counts_landscape")

    @Test
    @Config(qualifiers = EXPANDED)
    fun `all counts expanded`() = capture(DAILY_ACTIVITY_ALL_COUNTS, "daily_activity_all_counts_expanded")

    @Test
    fun `enrolments only`() = capture(
        DailyActivityUiState(
            activity = DAILY_ACTIVITY_ALL_COUNTS.activity!!.copy(identifications = 0, verifications = 0),
        ),
        "daily_activity_enrolments_only",
    )

    // No activity hides the whole card: the reference is an empty screen.
    @Test
    fun `no activity`() = capture(DAILY_ACTIVITY_EMPTY, "daily_activity_empty")

    private fun capture(
        state: DailyActivityUiState,
        name: String,
    ) {
        composeTestRule.setContent {
            SimComposeRoot {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SimTheme.colors.background),
                ) {
                    DailyActivityCardContent(state = state, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath(name))
    }
}
