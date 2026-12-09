package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.simprints.feature.dashboard.main.MainScreenContent
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityCardContent
import com.simprints.feature.dashboard.main.mainLayoutFor
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsCardContent
import com.simprints.feature.dashboard.screenshots.DAILY_ACTIVITY_ALL_COUNTS
import com.simprints.feature.dashboard.screenshots.PROJECT_DETAILS_LOADED
import com.simprints.feature.dashboard.screenshots.SYNC_INFO_IDLE
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoContent
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHostConfigs
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.infra.composecommon.SimComposeRoot
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The main screen in Compose, in the same states and with the same names as the legacy MainScreenshotTest (handoff section
 * 13.5, P2-D9): the cards with the legacy fixtures and the main card's sync panel, the overflow menu open, and the rooted device
 * overlay; plus landscape (single column) and expanded (two columns) variants of the default state. The layout follows the
 * capture's window size, as the route does.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class MainComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun default() {
        setScreen(MainUiState(isConsentRequired = true))

        capture("main_default")
    }

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `default landscape`() {
        setScreen(MainUiState(isConsentRequired = true))

        capture("main_default_landscape")
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `default expanded`() {
        setScreen(MainUiState(isConsentRequired = true))

        capture("main_default_expanded")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `menu open`() {
        setScreen(MainUiState(isConsentRequired = true))
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        composeTestRule.waitForIdle()

        // Every window composited, so the menu popup is drawn over the screen
        captureScreenRoboImage(composeScreenshotPath("main_menu_open"))
    }

    @Test
    fun `rooted device`() {
        setScreen(MainUiState(isConsentRequired = true, isRootedDeviceDetected = true))

        capture("main_rooted_device")
    }

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `rooted device landscape`() {
        setScreen(MainUiState(isConsentRequired = true, isRootedDeviceDetected = true))

        capture("main_rooted_device_landscape")
    }

    private fun setScreen(state: MainUiState) {
        composeTestRule.setContent {
            SimComposeRoot {
                MainScreenContent(
                    state = state,
                    layout = mainLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
                    onPrivacyNotice = {},
                    onOpenSettings = {},
                    projectDetailsCard = { ProjectDetailsCardContent(state = PROJECT_DETAILS_LOADED) },
                    syncInfoCard = {
                        SyncInfoContent(
                            state = SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = SYNC_INFO_IDLE),
                            config = SyncInfoHostConfigs.MainCard,
                            popup = null,
                            onAction = {},
                            onPopupChange = {},
                            onOpenStandaloneSyncInfo = {},
                            actions = NO_SYNC_ACTIONS,
                        )
                    },
                    dailyActivityCard = { DailyActivityCardContent(state = DAILY_ACTIVITY_ALL_COUNTS) },
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun capture(name: String) {
        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath(name))
    }

    private companion object {
        val NO_SYNC_ACTIONS = SyncInfoShellActions(
            onNavigateToLogin = {},
            onSelectModules = {},
            onOpenAppDetailsSettings = {},
            onOpenWirelessSettings = {},
            results = emptyFlow(),
        )
    }
}
