package com.simprints.feature.dashboard.screenshots.compose

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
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
import com.simprints.feature.dashboard.requestlogin.RequestLoginFragment
import com.simprints.feature.dashboard.requestlogin.RequestLoginTags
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
 * Request login in the real [DashboardActivity] with the flag on, at API 35 (handoff P2-D13; PR-0 review note). From API 35 the
 * platform ignores window bar colours, so the blue behind the transparent status bar must come from the Compose screen itself.
 *
 * Robolectric draws no system bars and reports no insets, so the test dispatches Pixel 5 sized bars to the edge-to-edge window.
 * The screenshot shows the blue status bar area above the content and the pixel checks pin it.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel5)
class RequestLoginEdgeToEdgeComposeScreenshotTest : DashboardEdgeToEdgeScreenshotTest(withSyncWork = false) {
    @BindValue
    @JvmField
    val showStorageAlertIfNecessary = mockk<ShowStorageAlertIfNecessaryUseCase>(relaxed = true)

    @Inject
    lateinit var authStore: AuthStore

    @Before
    fun setUp() {
        // Signed out: the activity settles on request login.
        every { authStore.signedInProjectId } returns ""
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `default at API 35 draws the blue background behind the status bar`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)
        lateinit var composeView: ComposeView
        scenario.onActivity { activity ->
            composeView = activity.currentFragment<RequestLoginFragment>().requireView() as ComposeView
            activity.simulateSystemBars()
        }
        composeTestRule.waitForIdle()

        captureScreenRoboImage(composeScreenshotPath("request_login_default_api35"))

        // The Compose screen covers the whole window, status bar and navigation bar areas included...
        assertCoversWindow(composeView)
        // ...draws the legacy blue there...
        val image = composeTestRule.onRoot().captureToImage().toPixelMap()
        val blue = legacyBlue()
        val statusBarPx = (TEST_STATUS_BAR_HEIGHT.value * context.resources.displayMetrics.density).toInt()
        (0 until statusBarPx step 8).forEach { y -> assertThat(image[image.width / 2, y]).isEqualTo(blue) }
        assertThat(image[image.width / 2, image.height - 1]).isEqualTo(blue)
        // ...and keeps its content centred between the bars.
        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val logo = composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).getUnclippedBoundsInRoot()
        val deviceId = composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).getUnclippedBoundsInRoot()
        val safeCentre = (root.top + TEST_STATUS_BAR_HEIGHT + root.bottom - TEST_NAVIGATION_BAR_HEIGHT - 16.dp) / 2
        assertThat(((logo.top + deviceId.bottom) / 2).value).isWithin(1f).of(safeCentre.value)
    }
}
