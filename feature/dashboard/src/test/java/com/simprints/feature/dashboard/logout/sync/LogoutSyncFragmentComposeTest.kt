package com.simprints.feature.dashboard.logout.sync

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.navigation.Navigation
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.compose.installViewTreeOwnersOnNewActivities
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineTags
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiAction
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiEffect
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiState
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineViewModel
import com.simprints.feature.dashboard.settings.syncinfo.RecordSyncVisibleState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionModules
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionRecords
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoTags
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiEffect
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.enterSettingsPassword
import com.simprints.feature.dashboard.tools.seedNavigationResult
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.feature.login.LoginContract
import com.simprints.feature.login.LoginParams
import com.simprints.feature.login.LoginResult
import com.simprints.feature.moduleselector.ModuleSelectorContract
import com.simprints.feature.moduleselector.ModuleSelectorResult
import com.simprints.infra.uibase.navigation.toBundle
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import com.simprints.testtools.hilt.HiltTestActivity
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import com.simprints.feature.login.R as LoginR
import com.simprints.feature.module.selector.R as ModuleSelectorR
import com.simprints.infra.resources.R as IDR

/**
 * Compose wiring of the [LogoutSyncFragment] shell (handoff section 13.2, flag on): the Logout Navigation 3 host with the
 * `LogoutSyncKey` entry; the shell-owned pre-logout sync info (`HostAttached(true)` before any collection and again for a
 * re-created view, results on `logOutSyncFragment`, navigation, intents and the login effect; moved here from
 * SyncInfoFragmentComposeTest, which covered the nested panel of PR-2); the info text and "log out without sync" button for
 * every state (flag-on twins of LogoutSyncFragmentTest, which covers the legacy layout with the flag off); decline (the
 * `LogoutSyncDeclineKey` entry since PR-6: the XML destination stays `logOutSyncFragment`), its password dialog on the shell's
 * child FragmentManager and the shell's unlock bridge (CP-X3, BR-7), up, and back (not consumed at the start entry, popping
 * Decline when it is on top). The auto-logout while Decline is on top runs in LogoutSyncPreLogoutParityTest with the real sync
 * info ViewModel, in both modes; rotation and process death in LogoutNavRoundTripTest.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class LogoutSyncFragmentComposeTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @BindValue
    @JvmField
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val logoutSyncDeclineViewModel = mockk<LogoutSyncDeclineViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<LogoutSyncUiState, LogoutSyncUiEffect>
    private lateinit var syncMvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>
    private lateinit var declineMvi: MviStubs<LogoutSyncDeclineUiState, LogoutSyncDeclineUiEffect>
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<HiltTestActivity>? = null
    private var viewTreeOwners: AutoCloseable? = null
    private lateinit var hostActivity: FragmentActivity
    private lateinit var fragment: LogoutSyncFragment
    private lateinit var navController: TestNavHostController

    // Sync info state collectors at the moment each HostAttached action arrived
    private val collectorsAtHostAttached = mutableListOf<Int>()

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        // The sync panel shows indeterminate spinners while its counters are blank (see disableAnimations)
        context.disableAnimations()
        viewTreeOwners = (context as Application).installViewTreeOwnersOnNewActivities()
        mvi = logoutSyncViewModel.stubMvi(LogoutSyncUiState())
        syncMvi = syncInfoViewModel.stubMvi(SyncInfoUiState())
        declineMvi = logoutSyncDeclineViewModel.stubMvi(LogoutSyncDeclineUiState())
        every { syncInfoViewModel.onAction(any<SyncInfoUiAction.HostAttached>()) } answers {
            collectorsAtHostAttached += syncMvi.state.subscriptionCount.value
        }
        // Reached from About, as in the app (`action_aboutFragment_to_logout_navigation`)
        navController = testNavController(R.navigation.graph_dashboard, R.id.aboutFragment).also {
            it.navigate(R.id.action_aboutFragment_to_logout_navigation)
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        viewTreeOwners?.close()
    }

    // Shell (sections 7.2, 8)

    @Test
    fun `shell hosts the Compose logout screen with its own sync panel and no nested Fragments`() {
        launch()

        assertThat(fragment.requireView()).isInstanceOf(ComposeView::class.java)
        assertThat(fragment.childFragmentManager.fragments).isEmpty()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule
            .onNode(hasTestTag(SyncInfoTags.STATUS_HEADER) and hasAnyAncestor(hasTestTag(LogoutSyncTags.SYNC_CARD)))
            .assertIsDisplayed()
    }

    // Moved from SyncInfoFragmentComposeTest (`logout panel nests the Compose panel in pre-logout mode`): the panel has the
    // logout panel configuration of fragment_logout_sync.xml
    @Test
    fun `logout card shows the sync panel with the logout panel config`() {
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.STATUS_HEADER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.COMBO_IMAGES_TO_UPLOAD).assertExists()
        composeTestRule.onNodeWithTag(SyncInfoTags.SECTION_FOOTER).assertExists()
        composeTestRule.onNodeWithTag(SyncInfoTags.DETAILS_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.RECORDS_HEADER).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.IMAGE_SECTION).assertDoesNotExist()
    }

    // CP-L4, CP-S17, PC-39: pre-logout mode is attached before anything collects
    @Test
    fun `shell attaches the sync info in pre-logout mode before any collection`() {
        launch()

        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true)) }
        verify(exactly = 0) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        assertThat(collectorsAtHostAttached).containsExactly(0)
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    @Test
    fun `re-created view attaches again in pre-logout mode before collecting`() {
        launch()
        val firstView = fragment.requireView()

        recreateView()

        assertThat(fragment.requireView()).isNotSameInstanceAs(firstView)
        assertThat(fragment.requireView()).isInstanceOf(ComposeView::class.java)
        assertThat(collectorsAtHostAttached).containsExactly(0, 0).inOrder()
        verify(exactly = 0) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // Results (CP-S16, PC-42); moved from SyncInfoFragmentComposeTest

    @Test
    fun `module selection and login results on the logout sync entry reach the shell's sync info after attaching`() {
        navController.seedNavigationResult(
            R.id.logOutSyncFragment,
            ModuleSelectorContract.DESTINATION,
            ModuleSelectorResult(isConfirmed = true),
        )
        navController.seedNavigationResult(R.id.logOutSyncFragment, LoginContract.DESTINATION, LoginResult(isSuccess = true))

        launch()

        verifyOrder {
            syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true))
            syncInfoViewModel.onAction(SyncInfoUiAction.ModuleSelectionResultReceived(ModuleSelectorResult(isConfirmed = true)))
        }
        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.LoginResultReceived(LoginResult(isSuccess = true))) }
    }

    // CP-L2 (flag-on twins of LogoutSyncFragmentTest)

    @Test
    fun `instant logout button and instructions are visible when ready to be seen`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launch()

        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun `instant logout button and instructions are not visible when not ready to be seen`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launch()
        val cardTop = cardTop()

        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = false)
        idle()

        // INVISIBLE, not GONE: the layout keeps its space
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertDoesNotExist()
        assertThat(cardTop()).isEqualTo(cardTop)
    }

    @Test
    fun `visibility is re-rendered on every value including visible to hidden and back`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launch()
        assertLogoutWithoutSyncShown(true)

        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = false)
        idle()
        assertLogoutWithoutSyncShown(false)

        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        idle()
        assertLogoutWithoutSyncShown(true)
    }

    @Test
    fun `before the first value the button keeps its visible and the info text its invisible xml default`() {
        launch()

        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
    }

    @Test
    fun `state is rendered once the view is started without waiting for resume`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launch(initialState = Lifecycle.State.STARTED)

        // Compose test rules only see resumed roots: check the collection while only STARTED, then that the value it rendered
        // is shown on resume without another emission
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)
        moveTo(Lifecycle.State.RESUMED)
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()
    }

    // Section 5.8: the entry collects the logout state while STARTED, as the legacy repeatOnLifecycle(STARTED)
    @Test
    fun `logout state is collected only while the screen is started and its view exists`() {
        launch()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)

        moveTo(Lifecycle.State.CREATED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)

        moveTo(Lifecycle.State.RESUMED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)

        fragment.parentFragmentManager.commitNow { detach(fragment) }
        idle()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        idle()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // Navigation (CP-L3, PC-82, PC-101)

    // Twin of LogoutSyncFragmentTest `logout without sync button opens the decline screen`: with the flag on Decline is the
    // host's Navigation 3 entry, so the XML destination does not change
    @Test
    fun `logout without sync button opens the decline screen`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launch()

        openDecline()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.logOutSyncFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        assertThat(fragment.childFragmentManager.fragments).isEmpty()
    }

    @Test
    fun `decline cancel and up go back to the logout sync screen without logging out`() {
        launch()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()

        openDecline()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.UP_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.logOutSyncFragment)
        verify(exactly = 0) { logoutSyncDeclineViewModel.onAction(any()) }
    }

    // Section 7.5: back pops Decline first (Navigation 3), then falls through at the start entry
    @Test
    fun `system back with decline on top pops only the decline entry`() {
        launch()
        openDecline()

        assertThat(hostActivity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
        hostActivity.onBackPressedDispatcher.onBackPressed()
        idle()

        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(hostActivity.isFinishing).isFalse()
        assertThat(navController.currentDestination?.id).isEqualTo(R.id.logOutSyncFragment)
        assertThat(hostActivity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    // CP-X3: the Decline entry's password effect shows the settings password dialog on the shell's child FragmentManager, with the
    // logout title and no action key, as the legacy Decline Fragment
    @Test
    fun `decline password effect shows the password dialog with the logout title`() {
        launch()
        openDecline()

        declineMvi.effects.trySend(LogoutSyncDeclineUiEffect.ShowPasswordDialog(PASSWORD))
        idle()

        val dialog = checkNotNull(fragment.childFragmentManager.findFragmentByTag(SettingsPasswordDialogFragment.TAG))
        assertThat(dialog.requireArguments().getInt("titleRes")).isEqualTo(IDR.string.dashboard_password_lock_title_logout)
        assertThat(dialog.requireArguments().getString("toMatch")).isEqualTo(PASSWORD)
        assertThat(dialog.requireArguments().getString("action")).isNull()
        onView(withText(IDR.string.dashboard_password_lock_title_logout)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    // CP-X3, PC-84, BR-7: the shell's bridge registration. The real dialog on the shell's child FragmentManager reaches the Decline
    // entry, which confirms the logout once; a wrong password confirms nothing.
    @Test
    fun `the correct password in the decline password dialog confirms the logout`() {
        launch()
        openDecline()
        declineMvi.effects.trySend(LogoutSyncDeclineUiEffect.ShowPasswordDialog(PASSWORD))
        idle()

        enterSettingsPassword("9999")
        idle()
        verify(exactly = 0) { logoutSyncDeclineViewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }

        enterSettingsPassword(PASSWORD)
        idle()
        verify(exactly = 1) { logoutSyncDeclineViewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }
    }

    // The registration follows the view: after the shell's view is re-created (an XML round trip) the unlock still arrives once
    @Test
    fun `the decline password dialog still confirms the logout after the view is re-created`() {
        launch()
        recreateView()
        openDecline()
        declineMvi.effects.trySend(LogoutSyncDeclineUiEffect.ShowPasswordDialog(PASSWORD))
        idle()

        enterSettingsPassword(PASSWORD)
        idle()

        verify(exactly = 1) { logoutSyncDeclineViewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }
    }

    @Test
    fun `toolbar up pops one level`() {
        launch()

        composeTestRule.onNodeWithTag(LogoutSyncTags.UP_BUTTON).performClick()
        idle()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.aboutFragment)
    }

    @Test
    fun `system back at the logout sync screen is not consumed by the screen`() {
        launch()

        assertThat(hostActivity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        hostActivity.onBackPressedDispatcher.onBackPressed()
        idle()

        assertThat(hostActivity.isFinishing).isTrue()
    }

    // Sync info: collection (CP-S18), navigation and intents (CP-S6, CP-S13, CP-S19), login effect (CP-S4)

    @Test
    fun `sync info is collected only while the logout screen is started and its view exists`() {
        launch()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)

        moveTo(Lifecycle.State.CREATED)
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(0)

        moveTo(Lifecycle.State.RESUMED)
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)

        fragment.parentFragmentManager.commitNow { detach(fragment) }
        idle()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(0)
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        idle()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    @Test
    fun `no modules instruction and select modules button open module selection`() {
        syncMvi.state.value = SyncInfoUiState(
            syncInfo = SyncInfo(
                syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = RecordSyncVisibleState.NO_MODULES_ERROR),
                syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true),
            ),
        )
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.NO_MODULES_ERROR)).performClick()
        idle()
        assertThat(navController.currentDestination?.id).isEqualTo(ModuleSelectorR.id.moduleSelectionFragment)

        navController.popBackStack()
        idle()
        composeTestRule.onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON).performClick()
        idle()
        assertThat(navController.currentDestination?.id).isEqualTo(ModuleSelectorR.id.moduleSelectionFragment)
    }

    @Test
    fun `commcare permission and offline instructions open the system settings`() {
        renderRecords(RecordSyncVisibleState.COMM_CARE_ERROR)
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.COMM_CARE_ERROR)).performClick()
        val appDetails = shadowOf(hostActivity).nextStartedActivity
        assertThat(appDetails.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(appDetails.data).isEqualTo(Uri.fromParts("package", context.packageName, null))

        renderRecords(RecordSyncVisibleState.OFFLINE_ERROR)
        idle()
        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.OFFLINE_ERROR)).performClick()
        assertThat(shadowOf(hostActivity).nextStartedActivity.action).isEqualTo(Settings.ACTION_WIRELESS_SETTINGS)
    }

    @Test
    fun `sync and login buttons send their actions to the shell's sync info`() {
        syncMvi.state.value = SyncInfoUiState(
            syncInfo = SyncInfo(
                isLoginPromptSectionVisible = true,
                syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = true, isSyncButtonEnabled = true),
            ),
        )
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.SYNC_RECORDS_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SyncInfoTags.LOGIN_BUTTON).performClick()
        idle()

        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.SyncRecordsClicked) }
        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.RequestLogin) }
    }

    // The logout host hides the records button unless the state shows it (SyncInfoRenderRules.isSyncButtonVisible)
    @Test
    fun `records button follows the state in the logout panel`() {
        syncMvi.state.value = SyncInfoUiState(
            syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = false, isSyncButtonEnabled = true)),
        )
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.SYNC_RECORDS_BUTTON).assertDoesNotExist()
    }

    @Test
    fun `login effect navigates to login once with the login params`() {
        launch()

        sendLoginRequest()

        assertLoginNavigations(count = 1)
    }

    @Test
    fun `login effect sent while the logout screen is stopped navigates once it starts again`() {
        launch()
        moveTo(Lifecycle.State.CREATED)
        sendLoginRequest()
        assertLoginNavigations(count = 0)

        moveTo(Lifecycle.State.RESUMED)

        assertLoginNavigations(count = 1)
    }

    // Like launchFragmentInHiltContainer, but keeps the scenario so the activity can be paused and stopped with the view kept.
    private fun launch(initialState: Lifecycle.State = Lifecycle.State.RESUMED) {
        val intent = Intent.makeMainActivity(ComponentName(context, HiltTestActivity::class.java))
        scenario = ActivityScenario.launch<HiltTestActivity>(intent).onActivity { activity ->
            val logoutFragment = LogoutSyncFragment()
            logoutFragment.viewLifecycleOwnerLiveData.observeForever { owner ->
                if (owner != null) Navigation.setViewNavController(logoutFragment.requireView(), navController)
            }
            activity.supportFragmentManager.commitNow { add(android.R.id.content, logoutFragment) }
            hostActivity = activity
            fragment = logoutFragment
        }
        if (initialState != Lifecycle.State.RESUMED) checkNotNull(scenario).moveToState(initialState)
        idle()
    }

    // Destroys and re-creates the view while the Fragment (and its ViewModels) stays, as when going to another destination and
    // coming back.
    private fun recreateView() {
        fragment.parentFragmentManager.commitNow { detach(fragment) }
        idle()
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        idle()
    }

    private fun moveTo(state: Lifecycle.State) {
        checkNotNull(scenario).moveToState(state)
        idle()
    }

    private fun openDecline() {
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
    }

    private fun cardTop() = composeTestRule.onNodeWithTag(LogoutSyncTags.SYNC_CARD).getUnclippedBoundsInRoot().top

    private fun assertLogoutWithoutSyncShown(shown: Boolean) {
        if (shown) {
            composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()
            composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed()
        } else {
            composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
            composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertDoesNotExist()
        }
    }

    private fun renderRecords(state: RecordSyncVisibleState) {
        syncMvi.state.value =
            SyncInfoUiState(syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = state)))
    }

    private fun sendLoginRequest() {
        syncMvi.effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        idle()
    }

    @Suppress("DEPRECATION")
    private fun assertLoginNavigations(count: Int) {
        val loginEntries = navController.backStack.filter { it.destination.id == LoginR.id.loginFormFragment }
        assertThat(loginEntries).hasSize(count)
        val paramsKey = LOGIN_PARAMS.toBundle().keySet().single()
        loginEntries.forEach { assertThat(it.arguments?.getSerializable(paramsKey)).isEqualTo(LOGIN_PARAMS) }
    }

    // The v2 Compose test rule runs Dispatchers.Main on its test scheduler (effect collection, recomposition), so settle through
    // the rule as well as the main looper.
    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val PASSWORD = "1234"
        val LOGIN_PARAMS = LoginParams(projectId = "projectId", userId = TokenizableString.Raw("userId"))
    }
}
