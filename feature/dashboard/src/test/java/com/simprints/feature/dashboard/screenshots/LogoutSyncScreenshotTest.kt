package com.simprints.feature.dashboard.screenshots

import android.content.Context
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.logout.sync.LogoutSyncFragment
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiEffect
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiState
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiEffect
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

/** The logout screen, with the sync info embedded in its pre-logout up-sync mode. */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class LogoutSyncScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<LogoutSyncUiState, LogoutSyncUiEffect>
    private lateinit var syncInfoMvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>

    @Before
    fun setUp() {
        assumeFalse(BuildConfig.COMPOSE_UI_ENABLED) // the sync info renders in Compose with the flag on (P2-D8)
        hiltRule.inject()
        val ctx: Context = getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx, Configuration.Builder().build())
        mvi = logoutSyncViewModel.stubMvi(LogoutSyncUiState())
        syncInfoMvi = syncInfoViewModel.stubMvi(SyncInfoUiState())
    }

    // Sync running, logging out without sync is offered.
    @Test
    fun `sync in progress`() {
        launch(isLogoutWithoutSyncVisible = true, syncInfo = SYNC_INFO_PRE_LOGOUT_IN_PROGRESS)

        captureRoot("logout_sync_in_progress")
    }

    // Everything uploaded: the logout-without-sync option is hidden, the footer says the device is logging out.
    @Test
    fun `ready to log out`() {
        launch(isLogoutWithoutSyncVisible = false, syncInfo = SYNC_INFO_PRE_LOGOUT_READY)

        captureRoot("logout_sync_ready_to_log_out")
    }

    private fun launch(
        isLogoutWithoutSyncVisible: Boolean,
        syncInfo: SyncInfo,
    ) {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = isLogoutWithoutSyncVisible)
        syncInfoMvi.state.value = SyncInfoUiState(isPreLogoutUpSync = true, syncInfo = syncInfo)
        val navController = testNavController(R.navigation.graph_dashboard, R.id.aboutFragment).also {
            it.navigate(R.id.action_aboutFragment_to_logout_navigation)
        }
        launchFragmentInHiltContainer<LogoutSyncFragment>(themeResId = APP_THEME, navController = navController)
    }
}
