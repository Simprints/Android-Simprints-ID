package com.simprints.feature.dashboard.screenshots

import android.content.Context
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.settings.syncinfo.RecordSyncVisibleState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoFragment
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionImages
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionModules
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiEffect
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.settings.syncinfo.SyncProgressInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncProgressInfoPart
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.mockk
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The standalone sync info screen (Settings > Sync info). The Main and LogoutSync hosts are captured with their screens. */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SyncInfoScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val viewModel = mockk<SyncInfoViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>

    @Before
    fun setUp() {
        assumeFalse(BuildConfig.COMPOSE_UI_ENABLED) // the sync info renders in Compose with the flag on (P2-D8)
        hiltRule.inject()
        val ctx: Context = getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx, Configuration.Builder().build())
        mvi = viewModel.stubMvi(SyncInfoUiState())
    }

    // Before the first data emission: counters show spinners, the config refresh bar runs.
    @Test
    fun loading() {
        launch(SyncInfo(isConfigurationLoadingProgressBarVisible = true))

        captureRoot("sync_info_loading")
    }

    @Test
    fun idle() {
        launch(SYNC_INFO_IDLE)

        captureRoot("sync_info_idle")
    }

    @Test
    fun `records sync in progress`() {
        launch(SYNC_INFO_IN_PROGRESS)

        captureRoot("sync_info_in_progress")
    }

    @Test
    fun `re-login required`() {
        launch(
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

        captureRoot("sync_info_relogin_required")
    }

    @Test
    fun `sync error`() {
        launch(
            SYNC_INFO_IDLE.copy(
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.ERROR,
                    isSyncButtonForRetry = true,
                ),
            ),
        )

        captureRoot("sync_info_error")
    }

    @Test
    fun offline() {
        launch(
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

        captureRoot("sync_info_offline")
    }

    @Test
    fun `comm care permission missing`() {
        launch(
            SYNC_INFO_IDLE.copy(
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.COMM_CARE_ERROR,
                    isSyncButtonEnabled = false,
                ),
            ),
        )

        captureRoot("sync_info_commcare_permission")
    }

    @Test
    fun `no modules selected`() {
        launch(
            SYNC_INFO_IDLE.copy(
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.NO_MODULES_ERROR,
                    isSyncButtonEnabled = false,
                ),
                syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true, moduleCounts = emptyList()),
            ),
        )

        captureRoot("sync_info_no_modules")
    }

    @Test
    fun `images pending`() {
        launch(
            SYNC_INFO_IDLE.copy(syncInfoSectionImages = SYNC_IMAGES_IDLE.copy(counterImagesToUpload = "24")),
        )
        onView(withId(R.id.layoutImagesSync)).perform(scrollTo())

        captureRoot("sync_info_images_pending")
    }

    @Test
    fun `images sync in progress`() {
        launch(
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
        onView(withId(R.id.layoutImagesSync)).perform(scrollTo())

        captureRoot("sync_info_images_in_progress")
    }

    @Test
    fun `module selection list`() {
        launch(SYNC_INFO_IDLE)
        onView(withId(R.id.buttonSelectModules)).perform(scrollTo())

        captureRoot("sync_info_modules")
    }

    private fun launch(syncInfo: SyncInfo) {
        mvi.state.value = SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = syncInfo)
        launchFragmentInHiltContainer<SyncInfoFragment>(
            themeResId = APP_THEME,
            navController = testNavController(R.navigation.graph_dashboard, R.id.syncInfoFragment),
        )
    }
}
