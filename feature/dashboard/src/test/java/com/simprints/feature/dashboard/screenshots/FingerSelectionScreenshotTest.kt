package com.simprints.feature.dashboard.screenshots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionFragment
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionItem
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionSection
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionUiEffect
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionUiState
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionViewModel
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
class FingerSelectionScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val viewModel = mockk<FingerSelectionViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<FingerSelectionUiState, FingerSelectionUiEffect>

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(FingerSelectionUiState())
    }

    @Test
    fun `two sdks`() {
        mvi.state.value = FingerSelectionUiState(
            sections = listOf(
                FingerSelectionSection(
                    sdkName = "SimMatcher",
                    items = listOf(
                        FingerSelectionItem(TemplateIdentifier.LEFT_THUMB, 1),
                        FingerSelectionItem(TemplateIdentifier.RIGHT_THUMB, 1),
                        FingerSelectionItem(TemplateIdentifier.LEFT_INDEX_FINGER, 2),
                    ),
                ),
                FingerSelectionSection(
                    sdkName = "NEC",
                    items = listOf(
                        FingerSelectionItem(TemplateIdentifier.RIGHT_INDEX_FINGER, 1),
                    ),
                ),
            ),
        )
        launchFragmentInHiltContainer<FingerSelectionFragment>(themeResId = APP_THEME)

        captureRoot("finger_selection_two_sdks")
    }
}
