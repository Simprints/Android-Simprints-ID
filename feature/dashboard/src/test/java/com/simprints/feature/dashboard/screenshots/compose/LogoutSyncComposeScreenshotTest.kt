package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.simprints.feature.dashboard.logout.sync.LogoutSyncScreenContent
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiState
import com.simprints.feature.dashboard.screenshots.SYNC_INFO_PRE_LOGOUT_IN_PROGRESS
import com.simprints.feature.dashboard.screenshots.SYNC_INFO_PRE_LOGOUT_READY
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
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
 * The logout sync screen in Compose, in the same states and with the same names as the legacy LogoutSyncScreenshotTest (handoff
 * section 13.5, P2-D9): sync in progress with "log out without sync" offered, and ready to log out with it hidden (INVISIBLE);
 * the panel is the logout panel configuration with the legacy fixtures. Plus landscape and expanded variants of the main state.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class LogoutSyncComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `sync in progress`() {
        setScreen(isLogoutWithoutSyncVisible = true, syncInfo = SYNC_INFO_PRE_LOGOUT_IN_PROGRESS)

        capture("logout_sync_in_progress")
    }

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `sync in progress landscape`() {
        setScreen(isLogoutWithoutSyncVisible = true, syncInfo = SYNC_INFO_PRE_LOGOUT_IN_PROGRESS)

        capture("logout_sync_in_progress_landscape")
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `sync in progress expanded`() {
        setScreen(isLogoutWithoutSyncVisible = true, syncInfo = SYNC_INFO_PRE_LOGOUT_IN_PROGRESS)

        capture("logout_sync_in_progress_expanded")
    }

    @Test
    fun `ready to log out`() {
        setScreen(isLogoutWithoutSyncVisible = false, syncInfo = SYNC_INFO_PRE_LOGOUT_READY)

        capture("logout_sync_ready_to_log_out")
    }

    private fun setScreen(
        isLogoutWithoutSyncVisible: Boolean,
        syncInfo: SyncInfo,
    ) {
        composeTestRule.setContent {
            SimComposeRoot {
                LogoutSyncScreenContent(
                    state = LogoutSyncUiState(isLogoutWithoutSyncVisible = isLogoutWithoutSyncVisible),
                    onNavigateUp = {},
                    onDecline = {},
                    syncInfoPanel = {
                        SyncInfoContent(
                            state = SyncInfoUiState(isPreLogoutUpSync = true, syncInfo = syncInfo),
                            config = SyncInfoHostConfigs.LogoutPanel,
                            popup = null,
                            onAction = {},
                            onPopupChange = {},
                            onOpenStandaloneSyncInfo = {},
                            actions = NO_SYNC_ACTIONS,
                        )
                    },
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
