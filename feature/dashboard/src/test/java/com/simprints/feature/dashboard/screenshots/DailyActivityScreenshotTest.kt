package com.simprints.feature.dashboard.screenshots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityFragment
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiEffect
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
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
class DailyActivityScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val viewModel = mockk<DailyActivityViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<DailyActivityUiState, DailyActivityUiEffect>

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(DailyActivityUiState())
    }

    @Test
    fun `all counts`() {
        mvi.state.value = DAILY_ACTIVITY_ALL_COUNTS
        launchFragmentInHiltContainer<DailyActivityFragment>(themeResId = APP_THEME)

        captureRoot("daily_activity_all_counts")
    }

    @Test
    fun `enrolments only`() {
        mvi.state.value = DailyActivityUiState(
            activity = DAILY_ACTIVITY_ALL_COUNTS.activity!!.copy(identifications = 0, verifications = 0),
        )
        launchFragmentInHiltContainer<DailyActivityFragment>(themeResId = APP_THEME)

        captureRoot("daily_activity_enrolments_only")
    }

    // No activity hides the whole card: the reference is an empty screen.
    @Test
    fun `no activity`() {
        mvi.state.value = DAILY_ACTIVITY_EMPTY
        launchFragmentInHiltContainer<DailyActivityFragment>(themeResId = APP_THEME)

        captureRoot("daily_activity_empty")
    }
}
