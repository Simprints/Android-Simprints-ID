package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
import com.simprints.feature.dashboard.main.MainFragment
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.settings.SettingsTags
import com.simprints.feature.dashboard.settings.SettingsUiState
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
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
 * The settings screen (the Main host's Settings entry, PR-7) in the real [DashboardActivity] with the flag on, at API 35 (PR-1
 * note: each screen with a top app bar needs its own API 35 check). From API 35 the platform ignores window bar colours, so the
 * blue behind the transparent status bar must come from the Compose top app bar, and the white behind the navigation bar from the
 * screen background; the list sits between the bars (the legacy Fragment padded itself with `applySystemBarInsets`).
 *
 * Robolectric draws no system bars and reports no insets, so the test dispatches Pixel 5 sized bars to the edge-to-edge window.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SettingsEdgeToEdgeComposeScreenshotTest : DashboardEdgeToEdgeScreenshotTest() {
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
    internal val settingsViewModel = mockk<SettingsViewModel>(relaxed = true)

    @Inject
    lateinit var authStore: AuthStore

    @Before
    fun setUp() {
        // Signed in: the activity settles on the main screen, from which the test opens settings.
        every { authStore.signedInProjectId } returns "projectId"
        mainViewModel.stubMvi(MainUiState(isConsentRequired = true))
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState())
        dailyActivityViewModel.stubMvi(DailyActivityUiState())
        syncInfoViewModel.stubMvi(SyncInfoUiState())
        settingsViewModel.stubMvi(
            SettingsUiState(
                isFingerprintSettingsVisible = true,
                isFaceAutoCaptureVisible = false,
                languageCode = "en",
                languageOptions = listOf("en", "am", "fr", "om"),
                configLastUpdated = "5 minutes ago",
            ),
        )
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `settings at API 35 draws the toolbar behind the status bar and the background behind the navigation bar`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)
        composeTestRule.waitForIdle()
        lateinit var composeView: ComposeView
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        scenario.onActivity { activity ->
            composeView = activity.currentFragment<MainFragment>().requireView() as ComposeView
            activity.simulateSystemBars()
        }
        composeTestRule.waitForIdle()

        captureScreenRoboImage(composeScreenshotPath("settings_fingerprint_api35"))

        // The Compose screen covers the whole window, bar areas included...
        assertCoversWindow(composeView)
        // ...the toolbar's blue fills the status bar area and the screen's white the navigation bar area...
        assertBarAreas(statusBar = legacyBlue(), navigationBar = Color.White)
        // ...and the toolbar and the scrolling list sit between the bars, the first category right below the toolbar.
        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).getUnclippedBoundsInRoot()
        val content = composeTestRule.onNodeWithTag(SettingsTags.CONTENT).getUnclippedBoundsInRoot()
        val category = composeTestRule.onNodeWithTag(SettingsTags.GENERAL_CATEGORY).getUnclippedBoundsInRoot()
        assertThat(toolbar.bottom.value).isWithin(0.5f).of((root.top + TEST_STATUS_BAR_HEIGHT).value + 56f)
        assertThat(content.top.value).isWithin(0.5f).of(toolbar.bottom.value)
        assertThat(content.bottom.value).isWithin(0.5f).of((root.bottom - TEST_NAVIGATION_BAR_HEIGHT).value)
        assertThat(category.top.value).isWithin(0.5f).of(toolbar.bottom.value)
    }
}
