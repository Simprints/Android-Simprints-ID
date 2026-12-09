package com.simprints.feature.dashboard.screenshots.compose

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import com.simprints.core.tools.utils.LanguageHelper
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.host.DashboardFragment
import com.simprints.feature.dashboard.logout.sync.LogoutSyncTags
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.settings.SettingsTags
import com.simprints.feature.dashboard.settings.about.AboutTags
import com.simprints.feature.dashboard.settings.about.AboutUiEffect
import com.simprints.feature.dashboard.tools.applyDashboardAppTheme
import com.simprints.feature.dashboard.tools.grantNotExportedReceiverPermission
import dagger.hilt.android.testing.HiltAndroidRule
import kotlinx.coroutines.channels.Channel
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import com.simprints.infra.resources.R as IDR

/**
 * Harness of the API 35 edge-to-edge screenshot tests (`*EdgeToEdgeComposeScreenshotTest`): the real [DashboardActivity] with the
 * flag on. Every dashboard screen is an entry of the single Navigation 3 host inside `DashboardFragment`, so the Compose view of
 * any screen is [dashboardComposeView]; a test reaches its screen the way a user does, from the start entry. Each test class keeps its own `@HiltAndroidTest`, Robolectric configuration, `@BindValue` mocks and `@Inject` fields, and
 * stubs them in its own `@Before`, which runs after [setUpDashboard].
 *
 * [withSyncWork]: the signed-in screens (Main and the screens opened from it) start sync work and show progress indicators, so the
 * harness initialises a test WorkManager and turns animations off; request login (signed out) does neither.
 */
abstract class DashboardEdgeToEdgeScreenshotTest(
    private val withSyncWork: Boolean = true,
) {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    protected val context: Context = ApplicationProvider.getApplicationContext()

    protected lateinit var scenario: ActivityScenario<DashboardActivity>

    @Before
    fun setUpDashboard() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        if (withSyncWork) {
            context.disableAnimations()
            WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        }
        LanguageHelper.init(context)
        context.applyDashboardAppTheme()
        context.grantNotExportedReceiverPermission()
    }

    @After
    fun closeDashboard() {
        if (::scenario.isInitialized) scenario.close()
    }

    /** From Main (signed in, on top): the menu's settings entry. */
    protected fun openSettingsFromMain() {
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
    }

    /**
     * From Main to the logout sync entry, as a user gets there: Main → Settings → About, then About's logout navigation, sent on the
     * (mocked) About ViewModel's [aboutEffects] as the confirmed logout with pending data does.
     */
    internal fun openLogoutSyncFromMain(aboutEffects: Channel<AboutUiEffect>) {
        openSettingsFromMain()
        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertExists()
        aboutEffects.trySend(AboutUiEffect.NavigateToLogoutSync)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertExists()
    }

    /** The legacy `simprints_blue`. */
    protected fun legacyBlue(): Color = Color(context.getColor(IDR.color.simprints_blue))

    /** The Compose screen covers the whole window, bar areas included. */
    protected fun assertCoversWindow(composeView: ComposeView) {
        val location = IntArray(2).also(composeView::getLocationInWindow)
        assertThat(location.toList()).containsExactly(0, 0).inOrder()
        assertThat(composeView.height).isEqualTo(composeView.rootView.height)
    }

    /** The screen draws [statusBar] in the simulated status bar area and [navigationBar] in the navigation bar area. */
    protected fun assertBarAreas(
        statusBar: Color,
        navigationBar: Color,
    ) {
        val image = composeTestRule.onRoot().captureToImage().toPixelMap()
        val density = context.resources.displayMetrics.density
        val statusBarPx = (TEST_STATUS_BAR_HEIGHT.value * density).toInt()
        val navigationBarPx = (TEST_NAVIGATION_BAR_HEIGHT.value * density).toInt()
        (0 until statusBarPx step 8).forEach { y -> assertThat(image[image.width / 2, y]).isEqualTo(statusBar) }
        (image.height - navigationBarPx until image.height step 8).forEach { y ->
            assertThat(image[image.width / 2, y]).isEqualTo(navigationBar)
        }
    }
}

/** The Fragment shown by the activity's `nav_host_fragment`. */
internal inline fun <reified T : Fragment> FragmentActivity.currentFragment(): T {
    val navHost = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
    return navHost.childFragmentManager.primaryNavigationFragment as T
}

/**
 * The Compose view of every dashboard screen with the flag on: the whole view of the `DashboardFragment` shell, whose Navigation 3
 * host shows the screen on top. The XML destination is `dashboardFragment` for every dashboard screen (graph_dashboard_compose.xml).
 */
internal fun FragmentActivity.dashboardComposeView(): ComposeView = currentFragment<DashboardFragment>().requireView() as ComposeView
