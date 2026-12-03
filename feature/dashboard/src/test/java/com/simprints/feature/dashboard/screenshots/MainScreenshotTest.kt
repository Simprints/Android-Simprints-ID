package com.simprints.feature.dashboard.screenshots

import android.content.Context
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.espresso.Espresso.openContextualActionModeOverflowMenu
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.main.MainFragment
import com.simprints.feature.dashboard.main.MainUiEffect
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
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

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class MainScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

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

    private lateinit var mvi: MviStubs<MainUiState, MainUiEffect>

    private val navController = testNavController(R.navigation.graph_dashboard, R.id.mainFragment)

    @Before
    fun setUp() {
        assumeFalse(BuildConfig.COMPOSE_UI_ENABLED) // the sync info renders in Compose with the flag on (P2-D8)
        hiltRule.inject()
        val ctx: Context = getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx, Configuration.Builder().build())
        mvi = mainViewModel.stubMvi(MainUiState())
        projectDetailsViewModel.stubMvi(PROJECT_DETAILS_LOADED)
        dailyActivityViewModel.stubMvi(DAILY_ACTIVITY_ALL_COUNTS)
        syncInfoViewModel.stubMvi(SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = SYNC_INFO_IDLE))
    }

    @Test
    fun default() {
        mvi.state.value = MainUiState(isConsentRequired = true)
        launchFragmentInHiltContainer<MainFragment>(themeResId = APP_THEME, navController = navController)

        captureRoot("main_default")
    }

    @Test
    fun `menu open`() {
        mvi.state.value = MainUiState(isConsentRequired = true)
        launchFragmentInHiltContainer<MainFragment>(themeResId = APP_THEME, navController = navController)
        openContextualActionModeOverflowMenu()

        captureScreen("main_menu_open")
    }

    @Test
    fun `rooted device`() {
        mvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true)
        launchFragmentInHiltContainer<MainFragment>(themeResId = APP_THEME, navController = navController)

        captureRoot("main_rooted_device")
    }
}
