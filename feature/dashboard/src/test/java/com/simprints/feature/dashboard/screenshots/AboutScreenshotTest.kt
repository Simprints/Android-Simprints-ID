package com.simprints.feature.dashboard.screenshots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.settings.about.AboutFragment
import com.simprints.feature.dashboard.settings.about.AboutUiEffect
import com.simprints.feature.dashboard.settings.about.AboutUiState
import com.simprints.feature.dashboard.settings.about.AboutViewModel
import com.simprints.feature.dashboard.settings.about.SyncAndSearchConfig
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

// App version and device id come from FakeCoreModule ("version", "deviceId").
private val ABOUT_LOADED = AboutUiState(
    syncAndSearchConfig = SyncAndSearchConfig(sync = "PROJECT", search = "MODULE"),
    isScannerVersionVisible = true,
    lastScannerVersion = "SP424242",
)

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class AboutScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val viewModel = mockk<AboutViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<AboutUiState, AboutUiEffect>

    @Before
    fun setUp() {
        hiltRule.inject()
        mvi = viewModel.stubMvi(AboutUiState())
    }

    // Fingerprint project: the scanner version is shown.
    @Test
    fun fingerprint() {
        mvi.state.value = ABOUT_LOADED
        launchFragmentInHiltContainer<AboutFragment>(themeResId = APP_THEME)

        captureRoot("about_fingerprint")
    }

    @Test
    fun `no scanner version`() {
        mvi.state.value = ABOUT_LOADED.copy(isScannerVersionVisible = false)
        launchFragmentInHiltContainer<AboutFragment>(themeResId = APP_THEME)

        captureRoot("about_no_scanner")
    }

    @Test
    fun `logout confirmation dialog`() {
        mvi.state.value = ABOUT_LOADED.copy(isLogoutConfirmationVisible = true)
        launchFragmentInHiltContainer<AboutFragment>(themeResId = APP_THEME)

        captureScreen("about_logout_confirmation")
    }
}
