package com.simprints.feature.dashboard

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Build
import android.os.Looper
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.Lifecycle
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.core.broadcasts.InternalBroadcaster
import com.simprints.core.tools.utils.LanguageHelper
import com.simprints.feature.dashboard.host.DashboardFragment
import com.simprints.feature.dashboard.host.DashboardFragmentArgs
import com.simprints.feature.dashboard.requestlogin.LogoutReason
import com.simprints.feature.dashboard.requestlogin.RequestLoginTags
import com.simprints.feature.dashboard.tools.applyDashboardAppTheme
import com.simprints.feature.dashboard.tools.currentDestinationFragment
import com.simprints.feature.dashboard.tools.dashboardNavController
import com.simprints.feature.dashboard.tools.grantNotExportedReceiverPermission
import com.simprints.feature.storage.alert.ShowStorageAlertIfNecessaryUseCase
import com.simprints.infra.authstore.AuthStore
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import javax.inject.Inject
import com.simprints.infra.resources.R as IDR

/**
 * Pins the setup of [DashboardActivity] (handoff PR-0, BR-8): it is not orientation-locked, goes edge-to-edge before its content view
 * is set and hosts graph_dashboard.xml, whose start destination `dashboardFragment` holds every dashboard screen; a logout replaces
 * the whole stack with a new `dashboardFragment` started at request login, with the logout reason.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class DashboardActivityTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @BindValue
    @JvmField
    val showStorageAlertIfNecessary = mockk<ShowStorageAlertIfNecessaryUseCase>(relaxed = true)

    @Inject
    lateinit var authStore: AuthStore

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var scenario: ActivityScenario<DashboardActivity>

    @Before
    fun setUp() {
        hiltRule.inject()
        LanguageHelper.init(context)
        context.applyDashboardAppTheme()
        context.grantNotExportedReceiverPermission()
        every { authStore.signedInProjectId } returns ""
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun `the manifest does not lock the orientation`() {
        val activityInfo = context.packageManager.getActivityInfo(ComponentName(context, DashboardActivity::class.java), 0)

        assertThat(activityInfo.screenOrientation).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun `the activity is edge-to-edge and still hosts the dashboard graph`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)

        scenario.onActivity { activity ->
            assertEdgeToEdge(activity)
            // The content view set by BaseActivity(contentLayoutId) after the edge-to-edge call is intact.
            assertHostsComposeGraph(activity)
        }
        assertRequestLoginShown()
    }

    @Test
    @Config(sdk = [35])
    fun `the activity is edge-to-edge and still hosts the dashboard graph on API 35`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)

        scenario.onActivity { activity ->
            assertEdgeToEdge(activity)
            assertHostsComposeGraph(activity)
        }
        assertRequestLoginShown()
    }

    @Test
    fun `the window setup survives activity re-creation`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)

        scenario.recreate()

        scenario.onActivity { activity ->
            assertEdgeToEdge(activity)
            assertHostsComposeGraph(activity)
        }
        assertRequestLoginShown()
    }

    // Every logout flow ends with the logout broadcast (BaseActivity → DashboardActivity.onLogout)
    @Test
    fun `a logout replaces the stack with a new host at request login with the project-ending reason`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)
        idle()
        val firstHost = scenario.currentDestinationFragment()

        sendLogoutBroadcast(isProjectEnded = true)

        val navController = scenario.dashboardNavController()
        assertThat(navController.currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        // popUpTo the graph, inclusive: the new host is the only destination left
        assertThat(navController.previousBackStackEntry).isNull()
        val host = scenario.currentDestinationFragment()
        assertThat(host).isNotSameInstanceAs(firstHost)
        val args = DashboardFragmentArgs.fromBundle(host.requireArguments())
        assertThat(args.isLoggedOut).isTrue()
        assertThat(args.logoutReason).isEqualTo(
            LogoutReason(
                title = context.getString(IDR.string.dashboard_sync_project_ending_alert_title),
                body = context.getString(IDR.string.dashboard_sync_project_ending_message),
            ),
        )
        assertRequestLoginShown()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
    }

    @Test
    fun `a logout without project ending starts the new host at request login without a reason`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)
        idle()

        sendLogoutBroadcast(isProjectEnded = false)

        val args = DashboardFragmentArgs.fromBundle(scenario.currentDestinationFragment().requireArguments())
        assertThat(args.isLoggedOut).isTrue()
        assertThat(args.logoutReason).isNull()
        assertRequestLoginShown()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()
    }

    @Test
    fun `a second logout while on request login does not crash and keeps a single host`() {
        scenario = ActivityScenario.launch(DashboardActivity::class.java)
        idle()
        sendLogoutBroadcast(isProjectEnded = true)
        assertThat(DashboardFragmentArgs.fromBundle(scenario.currentDestinationFragment().requireArguments()).logoutReason).isNotNull()

        // The second broadcast is proven delivered by clearing the reason again
        sendLogoutBroadcast(isProjectEnded = false)

        assertThat(scenario.state).isEqualTo(Lifecycle.State.RESUMED)
        val navController = scenario.dashboardNavController()
        assertThat(navController.currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(navController.previousBackStackEntry).isNull()
        assertThat(DashboardFragmentArgs.fromBundle(scenario.currentDestinationFragment().requireArguments()).logoutReason).isNull()
        assertRequestLoginShown()
    }

    // graph_dashboard.xml, settled on its single Compose host (the base entry redirects to request login, signed out)
    private fun assertHostsComposeGraph(activity: DashboardActivity) {
        val navController = activity.findNavController(R.id.nav_host_fragment)
        assertThat(navController.graph.id).isEqualTo(R.id.dashboard_navigation)
        assertThat(navController.currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(activity.currentDestinationFragment()).isInstanceOf(DashboardFragment::class.java)
    }

    private fun assertRequestLoginShown() {
        idle()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).assertIsDisplayed()
    }

    private fun sendLogoutBroadcast(isProjectEnded: Boolean) {
        InternalBroadcaster(context).loggedOut(isProjectEnded)
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    /**
     * Checks the window effects of `enableEdgeToEdge` that Robolectric exposes: the display cutout mode and a transparent
     * navigation bar. The status bar colour is only checked below API 35, where the window scrim is the Simprints dark blue;
     * from API 35 the platform ignores window bar colours, so it only shows the bar is transparent. The blue status bar on
     * API 35+ comes from the Compose top app bar drawing behind it, to be proven by a Compose screenshot at API 35 in PR-1.
     */
    private fun assertEdgeToEdge(activity: DashboardActivity) {
        val window = activity.window
        assertThat(window.attributes.layoutInDisplayCutoutMode)
            .isEqualTo(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS)
        val expectedStatusBarColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            Color.TRANSPARENT
        } else {
            context.getColor(IDR.color.simprints_blue_dark)
        }
        assertThat(window.statusBarColor).isEqualTo(expectedStatusBarColor)
        assertThat(window.navigationBarColor).isEqualTo(Color.TRANSPARENT)
    }
}
