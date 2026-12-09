package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.feature.dashboard.logout.sync.LogoutSyncTags
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiState
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.screenshots.SYNC_INFO_PRE_LOGOUT_IN_PROGRESS
import com.simprints.feature.dashboard.settings.SettingsUiState
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.settings.about.AboutUiEffect
import com.simprints.feature.dashboard.settings.about.AboutUiState
import com.simprints.feature.dashboard.settings.about.AboutViewModel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.feature.storage.alert.ShowStorageAlertIfNecessaryUseCase
import com.simprints.infra.authstore.AuthStore
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import io.mockk.mockk
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

/**
 * The logout sync screen in the real [DashboardActivity] with the flag on, at API 35 (PR-1 note: each screen with a top app bar
 * needs its own API 35 check). From API 35 the platform ignores window bar colours, so the blue behind the transparent status bar
 * must come from the Compose top app bar, and the blue behind the navigation bar from the screen background; the legacy
 * Fragment padded itself with `applySystemBarInsets`, which the Compose shell replaces with the scaffold's safe drawing insets.
 *
 * Robolectric draws no system bars and reports no insets, so the test dispatches Pixel 5 sized bars to the edge-to-edge window.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel5)
class LogoutSyncEdgeToEdgeComposeScreenshotTest : DashboardEdgeToEdgeScreenshotTest() {
    @BindValue
    @JvmField
    val showStorageAlertIfNecessary = mockk<ShowStorageAlertIfNecessaryUseCase>(relaxed = true)

    @BindValue
    @JvmField
    internal val mainViewModel = mockk<MainViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val projectDetailsViewModel = mockk<ProjectDetailsViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val dailyActivityViewModel = mockk<DailyActivityViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    // Settings and About, on the way from Main to the logout screen
    @BindValue
    @JvmField
    internal val settingsViewModel = mockk<SettingsViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val aboutViewModel = mockk<AboutViewModel>(relaxed = true)

    private lateinit var aboutStubs: MviStubs<AboutUiState, AboutUiEffect>

    @Inject
    lateinit var authStore: AuthStore

    @Before
    fun setUp() {
        // Signed in: the activity settles on the main screen, from which the test opens the logout screen.
        every { authStore.signedInProjectId } returns "projectId"
        mainViewModel.stubMvi(MainUiState(isConsentRequired = true))
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState())
        dailyActivityViewModel.stubMvi(DailyActivityUiState())
        syncInfoViewModel.stubMvi(SyncInfoUiState(isPreLogoutUpSync = true, syncInfo = SYNC_INFO_PRE_LOGOUT_IN_PROGRESS))
        logoutSyncViewModel.stubMvi(LogoutSyncUiState(isLogoutWithoutSyncVisible = true))
        settingsViewModel.stubMvi(SettingsUiState())
        aboutStubs = aboutViewModel.stubMvi(AboutUiState())
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `sync in progress at API 35 draws the toolbar behind the status bar and the background behind the navigation bar`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)
        composeTestRule.waitForIdle()
        lateinit var composeView: ComposeView
        openLogoutSyncFromMain(aboutStubs.effects)
        scenario.onActivity { activity ->
            composeView = activity.dashboardComposeView()
            activity.simulateSystemBars()
        }
        composeTestRule.waitForIdle()

        captureScreenRoboImage(composeScreenshotPath("logout_sync_in_progress_api35"))

        // The Compose screen covers the whole window, bar areas included...
        assertCoversWindow(composeView)
        // ...the toolbar's blue fills the status bar area and the screen's blue the navigation bar area...
        assertBarAreas(statusBar = legacyBlue(), navigationBar = legacyBlue())
        // ...and the toolbar, the scrolling column and the decline button sit between the bars.
        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).getUnclippedBoundsInRoot()
        val content = composeTestRule.onNodeWithTag(LogoutSyncTags.CONTENT).getUnclippedBoundsInRoot()
        val decline = composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).getUnclippedBoundsInRoot()
        assertThat(toolbar.bottom.value).isWithin(0.5f).of((root.top + TEST_STATUS_BAR_HEIGHT).value + 56f)
        assertThat(content.top.value).isWithin(0.5f).of(toolbar.bottom.value)
        assertThat(content.bottom.value).isWithin(0.5f).of(decline.top.value)
        assertThat(decline.bottom.value).isWithin(0.5f).of((root.bottom - TEST_NAVIGATION_BAR_HEIGHT).value - 16f)
    }
}
