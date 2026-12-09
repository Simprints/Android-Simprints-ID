package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.simprints.feature.dashboard.screenshots.SYNC_IMAGES_IDLE
import com.simprints.feature.dashboard.screenshots.SYNC_INFO_IDLE
import com.simprints.feature.dashboard.screenshots.SYNC_INFO_IN_PROGRESS
import com.simprints.feature.dashboard.screenshots.SYNC_RECORDS_IDLE
import com.simprints.feature.dashboard.settings.syncinfo.RecordSyncVisibleState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHostConfigs
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPopup
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoScreenContent
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionImages
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionModules
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoTags
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncProgressInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncProgressInfoPart
import com.simprints.infra.composecommon.SimComposeRoot
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The standalone sync info screen in Compose, in the same states and with the same names as the legacy SyncInfoScreenshotTest
 * (handoff section 13.5, P2-D9), plus landscape and expanded variants of the idle state and the info popup (no legacy reference).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SyncInfoComposeScreenshotTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun loading() {
        setScreen(SyncInfo(isConfigurationLoadingProgressBarVisible = true))

        capture("sync_info_loading")
    }

    @Test
    fun idle() {
        setScreen(SYNC_INFO_IDLE)

        capture("sync_info_idle")
    }

    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `idle landscape`() {
        setScreen(SYNC_INFO_IDLE)

        capture("sync_info_idle_landscape")
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `idle expanded`() {
        setScreen(SYNC_INFO_IDLE)

        capture("sync_info_idle_expanded")
    }

    @Test
    fun `records sync in progress`() {
        setScreen(SYNC_INFO_IN_PROGRESS)

        capture("sync_info_in_progress")
    }

    @Test
    fun `re-login required`() {
        setScreen(
            SYNC_INFO_IDLE.copy(
                isLoginPromptSectionVisible = true,
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.ERROR,
                    isSyncButtonEnabled = true,
                    isSyncButtonForRetry = true,
                ),
                syncInfoSectionImages = SYNC_IMAGES_IDLE.copy(isSyncButtonEnabled = false),
            ),
        )

        capture("sync_info_relogin_required")
    }

    @Test
    fun `sync error`() {
        setScreen(
            SYNC_INFO_IDLE.copy(
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.ERROR,
                    isSyncButtonForRetry = true,
                ),
            ),
        )

        capture("sync_info_error")
    }

    @Test
    fun offline() {
        setScreen(
            SYNC_INFO_IDLE.copy(
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.OFFLINE_ERROR,
                    isSyncButtonEnabled = false,
                ),
                syncInfoSectionImages = SYNC_IMAGES_IDLE.copy(
                    isInstructionDefaultVisible = false,
                    isInstructionOfflineVisible = true,
                    isSyncButtonEnabled = false,
                ),
            ),
        )

        capture("sync_info_offline")
    }

    @Test
    fun `comm care permission missing`() {
        setScreen(
            SYNC_INFO_IDLE.copy(
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.COMM_CARE_ERROR,
                    isSyncButtonEnabled = false,
                ),
            ),
        )

        capture("sync_info_commcare_permission")
    }

    @Test
    fun `no modules selected`() {
        setScreen(
            SYNC_INFO_IDLE.copy(
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.NO_MODULES_ERROR,
                    isSyncButtonEnabled = false,
                ),
                syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true, moduleCounts = emptyList()),
            ),
        )

        capture("sync_info_no_modules")
    }

    @Test
    fun `images pending`() {
        setScreen(SYNC_INFO_IDLE.copy(syncInfoSectionImages = SYNC_IMAGES_IDLE.copy(counterImagesToUpload = "24")))
        composeTestRule.onNodeWithTag(SyncInfoTags.IMAGE_SECTION).performScrollTo()

        capture("sync_info_images_pending")
    }

    @Test
    fun `images sync in progress`() {
        setScreen(
            SYNC_INFO_IDLE.copy(
                syncInfoSectionImages = SyncInfoSectionImages(
                    isProgressVisible = true,
                    progress = SyncProgressInfo(
                        progressParts = listOf(
                            SyncProgressInfoPart(isPending = false, areNumbersVisible = true, currentNumber = 8, totalNumber = 24),
                        ),
                        progressBarPercentage = 33,
                    ),
                    isSyncButtonEnabled = true,
                ),
            ),
        )
        composeTestRule.onNodeWithTag(SyncInfoTags.IMAGE_SECTION).performScrollTo()

        capture("sync_info_images_in_progress")
    }

    @Test
    fun `module selection list`() {
        setScreen(SYNC_INFO_IDLE)
        composeTestRule.onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON).performScrollTo()

        capture("sync_info_modules")
    }

    // The popup is a separate window, so every window is captured composited.
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `records info popup`() {
        setScreen(SYNC_INFO_IDLE, popup = SyncInfoPopup.RecordsInfo)
        composeTestRule.waitForIdle()

        captureScreenRoboImage(composeScreenshotPath("sync_info_records_info_popup"))
    }

    private fun setScreen(
        syncInfo: SyncInfo,
        popup: SyncInfoPopup? = null,
    ) {
        composeTestRule.setContent {
            SimComposeRoot {
                SyncInfoScreenContent(
                    state = SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = syncInfo),
                    config = SyncInfoHostConfigs.Standalone,
                    popup = popup,
                    onAction = {},
                    onPopupChange = {},
                    onNavigateUp = {},
                    actions = NO_ACTIONS,
                )
            }
        }
    }

    private fun capture(name: String) {
        composeTestRule.onRoot().captureRoboImage(composeScreenshotPath(name))
    }

    private companion object {
        val NO_ACTIONS = SyncInfoShellActions(
            onNavigateToLogin = {},
            onSelectModules = {},
            onOpenAppDetailsSettings = {},
            onOpenWirelessSettings = {},
            results = emptyFlow(),
        )
    }
}
