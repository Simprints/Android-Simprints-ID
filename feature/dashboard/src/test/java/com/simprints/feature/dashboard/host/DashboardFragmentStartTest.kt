package com.simprints.feature.dashboard.host

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.base.BaseTags
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.main.MainUiEffect
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.requestlogin.LogoutReason
import com.simprints.feature.dashboard.requestlogin.RequestLoginTags
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.di.FakeCoreModule
import com.simprints.feature.dashboard.tools.stubMvi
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
import org.robolectric.shadows.ShadowDialog
import javax.inject.Inject
import com.simprints.feature.troubleshooting.R as TroubleshootingR
import com.simprints.infra.resources.R as IDR

/**
 * Wiring of the [DashboardFragment] shell's start (handoff section 13.2): the shell's whole view is the
 * Navigation 3 host, which starts at the base splash (`BaseKey`), or at request login (`RequestLoginKey`) with the logout reason
 * after a logout (`isLoggedOut`). Covers what BaseFragmentComposeTest and RequestLoginFragmentComposeTest asserted for the former
 * Fragment shells: the resume redirects (CP-B2, CP-R6) now replace the Navigation 3 entry and keep the XML destination
 * `dashboardFragment`; the injected device ID and version (CP-R2); the 10-tap troubleshooting navigation, which stays XML (CP-R3);
 * the logout reason shown once and kept open over a re-creation until it is closed (CP-R4, CP-R5); and back not consumed by a
 * single-entry stack (CP-B3, CP-R7).
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class DashboardFragmentStartTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    // Main's ViewModels, for the redirects of a signed-in user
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

    @Inject
    lateinit var authStore: AuthStore

    private lateinit var mainMvi: MviStubs<MainUiState, MainUiEffect>
    private lateinit var shell: DashboardShellHarness

    @Before
    fun setUp() {
        hiltRule.inject()
        every { authStore.signedInProjectId } returns ""
        mainMvi = mainViewModel.stubMvi(MainUiState())
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState.NotLoaded)
        dailyActivityViewModel.stubMvi(DailyActivityUiState())
        syncInfoViewModel.stubMvi(SyncInfoUiState())
        shell = DashboardShellHarness(composeTestRule)
    }

    @After
    fun tearDown() {
        if (::shell.isInitialized) shell.close()
    }

    // Base (CP-B1…CP-B3)

    @Test
    fun `the shell's view is the Compose host with no nested Fragments`() {
        shell.launch()

        assertThat(shell.fragment.requireView()).isInstanceOf(ComposeView::class.java)
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
        shell.assertXmlDestinationIsShell()
    }

    // Compose test rules only see resumed roots, so the splash shown before the first resume is read from the shell's composition
    @Test
    fun `the base splash is shown until the shell resumes`() {
        shell.launch(shellState = Lifecycle.State.STARTED)

        assertThat(shell.composedTestTags()).contains(BaseTags.LOGO)
        assertThat(shell.composedTestTags()).doesNotContain(RequestLoginTags.DEVICE_ID_LABEL)

        shell.moveShellTo(Lifecycle.State.RESUMED)

        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertDoesNotExist()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
    }

    @Test
    fun `signed in the base splash redirects to main only once the shell resumes`() {
        every { authStore.signedInProjectId } returns "project"
        shell.launch(shellState = Lifecycle.State.STARTED)

        assertThat(shell.composedTestTags()).contains(BaseTags.LOGO)
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(0)

        shell.moveShellTo(Lifecycle.State.RESUMED)

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertDoesNotExist()
    }

    @Test
    fun `signed out on resume the base splash is replaced by request login without a logout reason`() {
        shell.launch()

        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertDoesNotExist()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        shell.assertXmlDestinationIsShell()
    }

    @Test
    fun `signed in on resume the base splash is replaced by main`() {
        every { authStore.signedInProjectId } returns "project"

        shell.launch()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertDoesNotExist()
        shell.assertXmlDestinationIsShell()
    }

    @Test
    fun `system back at the base splash is not consumed and reaches the activity`() {
        shell.launch(shellState = Lifecycle.State.STARTED)
        assertThat(shell.composedTestTags()).contains(BaseTags.LOGO)

        // No BackHandler or other callback (CP-B3, PC-101): Navigation's default back applies, here finishing the host activity.
        assertThat(shell.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        shell.activity.onBackPressedDispatcher.onBackPressed()

        assertThat(shell.activity.isFinishing).isTrue()
    }

    // The redirect replaces the whole stack (popUpTo the graph): request login is then the only entry
    @Test
    fun `system back at request login after the base redirect is not consumed and reaches the activity`() {
        shell.launch()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()

        assertThat(shell.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        shell.activity.onBackPressedDispatcher.onBackPressed()

        assertThat(shell.activity.isFinishing).isTrue()
    }

    // Request login (CP-R1…CP-R7)

    @Test
    fun `request login shows the injected device ID and version`() {
        shell.launch(loggedOut())

        composeTestRule
            .onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL)
            .assertIsDisplayed()
            .assertTextEquals(shell.context.getString(IDR.string.dashboard_request_login_device_id, FakeCoreModule.DEVICE_ID))
        composeTestRule
            .onNodeWithTag(RequestLoginTags.VERSION_LABEL)
            .assertTextEquals("Simprints ID: ${FakeCoreModule.PACKAGE_VERSION_NAME}")
    }

    @Test
    fun `logged out start shows request login without the base splash`() {
        shell.launch(loggedOut(), shellState = Lifecycle.State.STARTED)

        assertThat(shell.composedTestTags()).contains(RequestLoginTags.DEVICE_ID_LABEL)
        assertThat(shell.composedTestTags()).doesNotContain(BaseTags.LOGO)
    }

    @Test
    fun `signed out on resume stays on request login`() {
        shell.launch(loggedOut(), shellState = Lifecycle.State.STARTED)

        shell.moveShellTo(Lifecycle.State.RESUMED)

        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        shell.assertXmlDestinationIsShell()
    }

    @Test
    fun `signed in on resume request login is replaced by main`() {
        every { authStore.signedInProjectId } returns "project"
        shell.launch(loggedOut(), shellState = Lifecycle.State.STARTED)
        assertThat(shell.composedTestTags()).contains(RequestLoginTags.DEVICE_ID_LABEL)

        shell.moveShellTo(Lifecycle.State.RESUMED)

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertDoesNotExist()
        // The logout reason dialog left with its entry
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        shell.assertXmlDestinationIsShell()
        // Main replaced request login: it is the only entry, so back is not handled by the host
        assertThat(shell.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    // A sign-in elsewhere (for example the troubleshooting graph) is seen on the next resume of request login
    @Test
    fun `signing in while request login is paused redirects to main on the next resume`() {
        shell.launch(loggedOut())
        shell.moveActivityTo(Lifecycle.State.STARTED)
        every { authStore.signedInProjectId } returns "project"

        shell.moveActivityTo(Lifecycle.State.RESUMED)

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
    }

    @Test
    fun `ten quick taps on the logo navigate to the troubleshooting graph`() {
        shell.launch(loggedOut())

        tapLogo(times = 10)

        assertThat(shell.navController.currentDestination?.id).isEqualTo(TroubleshootingR.id.troubleshootingFragment)
        assertThat(
            shell.navController.currentDestination
                ?.parent
                ?.id,
        ).isEqualTo(TroubleshootingR.id.graph_troubleshooting)
        assertThat(
            shell.navController.previousBackStackEntry
                ?.destination
                ?.id,
        ).isEqualTo(R.id.dashboardFragment)
    }

    @Test
    fun `nine quick taps on the logo stay on request login`() {
        shell.launch(loggedOut())
        val backStackBefore = shell.navController.backStack.map { it.destination.id }

        tapLogo(times = 9)

        shell.assertXmlDestinationIsShell()
        assertThat(shell.navController.backStack.map { it.destination.id })
            .containsExactlyElementsIn(backStackBefore)
            .inOrder()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
    }

    @Test
    fun `logged out start without a logout reason shows no dialog`() {
        shell.launch(loggedOut(reason = null))

        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `logout reason argument shows a dialog with its title and body that the close button dismisses`() {
        shell.launch(loggedOut())

        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText(LOGOUT_REASON.title).assertIsDisplayed()
        composeTestRule.onNodeWithText(LOGOUT_REASON.body).assertIsDisplayed()
        closeDialog()

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
    }

    @Test
    fun `a touch outside the logout reason dialog dismisses it`() {
        shell.launch(loggedOut())
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()

        // Above and left of the dialog window: the dimmed screen around it.
        val dialog = checkNotNull(ShadowDialog.getLatestDialog())
        val time = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            MotionEvent.obtain(time, time, action, -50f, -50f, 0).also(dialog::dispatchTouchEvent).recycle()
        }
        shell.idle()

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
    }

    @Test
    fun `an open logout reason dialog stays open when the activity is re-created with saved state`() {
        shell.launch(loggedOut())
        val originalShell = shell.fragment
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()

        shell.recreateActivity()

        val recreatedShell = shell.fragment
        assertThat(recreatedShell).isNotSameInstanceAs(originalShell)
        assertThat(recreatedShell.requireView()).isInstanceOf(ComposeView::class.java)
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
        shell.assertXmlDestinationIsShell()

        closeDialog()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `a closed logout reason dialog is not shown again when the activity is re-created with saved state`() {
        shell.launch(loggedOut())
        closeDialog()

        shell.recreateActivity()

        assertThat(DashboardFragmentArgs.fromBundle(shell.fragment.requireArguments()).logoutReason).isEqualTo(LOGOUT_REASON)
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `logout reason dialog is not shown again when the view is re-created after it was closed`() {
        shell.launch(loggedOut())
        val firstView = shell.fragment.requireView()
        closeDialog()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()

        // Same Fragment, new view: what a back-stack return from troubleshooting does.
        shell.recreateView()

        assertThat(shell.fragment.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    // The troubleshooting round trip itself: the shell's view is re-created on the way back and the dialog stays closed
    @Test
    fun `logout reason dialog is not shown again after a round trip to troubleshooting`() {
        shell.launch(loggedOut())
        closeDialog()
        tapLogo(times = 10)
        assertThat(shell.navController.currentDestination?.id).isEqualTo(TroubleshootingR.id.troubleshootingFragment)

        shell.navController.popBackStack()
        shell.recreateView()

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    private fun loggedOut(reason: LogoutReason? = LOGOUT_REASON) = DashboardFragmentArgs(isLoggedOut = true, logoutReason = reason)

    /** Taps back to back without advancing the clock between taps, so all taps fall inside the counter window. */
    private fun tapLogo(times: Int) {
        repeat(times) { composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).performClick() }
        shell.idle()
    }

    private fun closeDialog() {
        composeTestRule.onNodeWithTag(RequestLoginTags.CLOSE_BUTTON).performClick()
        shell.idle()
    }

    private companion object {
        val LOGOUT_REASON = LogoutReason(title = "T", body = "B")
    }
}
