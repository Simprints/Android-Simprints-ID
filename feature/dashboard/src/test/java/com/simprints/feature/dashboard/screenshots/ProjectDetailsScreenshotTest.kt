package com.simprints.feature.dashboard.screenshots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsFragment
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiEffect
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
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
class ProjectDetailsScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val viewModel = mockk<ProjectDetailsViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<ProjectDetailsUiState, ProjectDetailsUiEffect>

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(ProjectDetailsUiState())
    }

    @Test
    fun loaded() {
        mvi.state.value = PROJECT_DETAILS_LOADED
        launchFragmentInHiltContainer<ProjectDetailsFragment>(themeResId = APP_THEME)

        captureRoot("project_details_loaded")
    }

    @Test
    fun `loaded without scanner`() {
        mvi.state.value = PROJECT_DETAILS_LOADED.copy(lastScanner = "")
        launchFragmentInHiltContainer<ProjectDetailsFragment>(themeResId = APP_THEME)

        captureRoot("project_details_no_scanner")
    }
}
