package com.simprints.feature.dashboard.screenshots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineFragment
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiEffect
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiState
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.mockk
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
class LogoutSyncDeclineScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val viewModel = mockk<LogoutSyncDeclineViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<LogoutSyncDeclineUiState, LogoutSyncDeclineUiEffect>

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(LogoutSyncDeclineUiState())
    }

    @Test
    fun default() {
        launch()

        captureRoot("logout_sync_decline_default")
    }

    @Test
    fun `logout confirmation dialog`() {
        mvi.state.value = LogoutSyncDeclineUiState(isLogoutConfirmationVisible = true)
        launch()

        captureScreen("logout_sync_decline_logout_confirmation")
    }

    private fun launch() = launchFragmentInHiltContainer<LogoutSyncDeclineFragment>(
        themeResId = APP_THEME,
        navController = testNavController(R.navigation.graph_dashboard),
    )
}
