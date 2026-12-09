package com.simprints.feature.dashboard.host

import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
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
import com.simprints.feature.dashboard.logout.sync.LogoutSyncTags
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiEffect
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiState
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineTags
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiAction
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiEffect
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiState
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineViewModel
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.settings.SettingsUiAction
import com.simprints.feature.dashboard.settings.SettingsUiState
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.settings.about.AboutTags
import com.simprints.feature.dashboard.settings.about.AboutUiAction
import com.simprints.feature.dashboard.settings.about.AboutUiEffect
import com.simprints.feature.dashboard.settings.about.AboutUiState
import com.simprints.feature.dashboard.settings.about.AboutViewModel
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
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.uibase.navigation.toBundle
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import javax.inject.Inject
import com.simprints.feature.login.R as LoginR
import com.simprints.feature.module.selector.R as ModuleSelectorR
import com.simprints.infra.resources.R as IDR

/**
 * Wiring of the [DashboardFragment] shell for the logout screens (Compose UI flag on; handoff section 13.2): the `LogoutSyncKey`
 * entry (the former `logOutSyncFragment`, start of `logout_navigation`), reached from About as in the app, and the
 * `LogoutSyncDeclineKey` entry. Covers what LogoutSyncFragmentComposeTest asserted for the former Logout shell, adapted to the
 * single shell (the XML destination stays `dashboardFragment` throughout):
 * - the screen with its own sync panel in the logout panel configuration and no nested Fragment; the pre-logout sync info attached
 *   before any collection, again for a re-created view (CP-L4, CP-S17, PC-39); the results registered on `dashboardFragment`
 *   reaching the logout panel's sync info (CP-S16, PC-42);
 * - the "log out without sync" info and button for every state (CP-L2);
 * - Decline, its cancel and up, its password dialog on the shell's child FragmentManager (logout title, no action key) and its
 *   unlock routed by the shell's bridge (CP-X3, PC-84, BR-7); up and back (CP-L3, PC-82, PC-101): with About below on the single
 *   back stack, back at the logout sync screen now pops to About instead of reaching the activity;
 * - the panel's navigation, intents and login effect (CP-S4, CP-S6, CP-S13, CP-S19) and its collection (CP-S18).
 * The auto-logout while Decline is on top is in LogoutSyncPreLogoutParityTest; LogoutSyncFragmentTest covers the legacy Fragment.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class DashboardFragmentLogoutTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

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
    internal val settingsViewModel = mockk<SettingsViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val aboutViewModel = mockk<AboutViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val logoutSyncDeclineViewModel = mockk<LogoutSyncDeclineViewModel>(relaxed = true)

    private val mainCardSync = mockk<SyncInfoViewModel>(relaxed = true)
    private val logoutPanelSync = mockk<SyncInfoViewModel>(relaxed = true)

    // Unscoped: read each time an entry asks for its sync info ViewModel; the logout panel's is set before About opens it
    @BindValue
    @JvmField
    internal var syncInfoViewModel: SyncInfoViewModel = mainCardSync

    @Inject
    lateinit var authStore: AuthStore

    private lateinit var mvi: MviStubs<LogoutSyncUiState, LogoutSyncUiEffect>
    private lateinit var syncMvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>
    private lateinit var declineMvi: MviStubs<LogoutSyncDeclineUiState, LogoutSyncDeclineUiEffect>
    private lateinit var aboutMvi: MviStubs<AboutUiState, AboutUiEffect>
    private lateinit var shell: DashboardShellHarness

    // Logout panel sync info state collectors at the moment each of its HostAttached actions arrived
    private val collectorsAtHostAttached = mutableListOf<Int>()

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        every { authStore.signedInProjectId } returns "project"
        mainViewModel.stubMvi(MainUiState())
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState())
        dailyActivityViewModel.stubMvi(DailyActivityUiState())
        settingsViewModel.stubMvi(SettingsUiState())
        aboutMvi = aboutViewModel.stubMvi(AboutUiState())
        mainCardSync.stubMvi(SyncInfoUiState())
        mvi = logoutSyncViewModel.stubMvi(LogoutSyncUiState())
        syncMvi = logoutPanelSync.stubMvi(SyncInfoUiState())
        declineMvi = logoutSyncDeclineViewModel.stubMvi(LogoutSyncDeclineUiState())
        every { logoutPanelSync.onAction(any<SyncInfoUiAction.HostAttached>()) } answers {
            collectorsAtHostAttached += syncMvi.state.subscriptionCount.value
        }
        shell = DashboardShellHarness(composeTestRule)
        WorkManagerTestInitHelper.initializeTestWorkManager(shell.context, Configuration.Builder().build())
    }

    @After
    fun tearDown() {
        if (::shell.isInitialized) shell.close()
    }

    // Logout sync entry (sections 7.2, 8)

    @Test
    fun `about's logout opens the logout screen with its own sync panel and no nested Fragments`() {
        launchAtLogoutSync()

        shell.assertXmlDestinationIsShell()
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule
            .onNode(hasTestTag(SyncInfoTags.STATUS_HEADER) and hasAnyAncestor(hasTestTag(LogoutSyncTags.SYNC_CARD)))
            .assertIsDisplayed()
    }

    // The logout panel configuration of fragment_logout_sync.xml
    @Test
    fun `logout card shows the sync panel with the logout panel config`() {
        launchAtLogoutSync()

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
    fun `the logout panel sync info is attached in pre-logout mode before any collection`() {
        launchAtLogoutSync()

        verify(exactly = 1) { logoutPanelSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true)) }
        verify(exactly = 0) { logoutPanelSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        assertThat(collectorsAtHostAttached).containsExactly(0)
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)
        // Main's card keeps its own sync info, never in pre-logout mode
        verify(exactly = 0) { mainCardSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true)) }
    }

    @Test
    fun `re-created view attaches the logout panel sync info again in pre-logout mode before collecting`() {
        launchAtLogoutSync()
        val firstView = shell.fragment.requireView()

        shell.recreateView()

        assertThat(shell.fragment.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(collectorsAtHostAttached).containsExactly(0, 0).inOrder()
        verify(exactly = 0) { logoutPanelSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // Results (CP-S16, PC-42): registered on the shell's destination, delivered to the entry on top

    @Test
    fun `module selection and login results reach the logout panel sync info, not the main card`() {
        syncMvi.state.value = SyncInfoUiState(syncInfo = SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true)))
        launchAtLogoutSync()

        composeTestRule.onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON).performClick()
        shell.idle()
        assertModuleSelectionOpened()
        returnWithResult(ModuleSelectorContract.DESTINATION, ModuleSelectorResult(isConfirmed = true))

        sendLoginRequest()
        assertLoginNavigations(count = 1)
        returnWithResult(LoginContract.DESTINATION, LoginResult(isSuccess = true))

        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        verify(exactly = 1) {
            logoutPanelSync.onAction(SyncInfoUiAction.ModuleSelectionResultReceived(ModuleSelectorResult(isConfirmed = true)))
        }
        verify(exactly = 1) { logoutPanelSync.onAction(SyncInfoUiAction.LoginResultReceived(LoginResult(isSuccess = true))) }
        verify(exactly = 0) { mainCardSync.onAction(ofType<SyncInfoUiAction.ModuleSelectionResultReceived>()) }
        verify(exactly = 0) { mainCardSync.onAction(ofType<SyncInfoUiAction.LoginResultReceived>()) }
    }

    // CP-L2

    @Test
    fun `instant logout button and instructions are visible when ready to be seen`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launchAtLogoutSync()

        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun `instant logout button and instructions are not visible when not ready to be seen`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launchAtLogoutSync()
        val cardTop = cardTop()

        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = false)
        shell.idle()

        // INVISIBLE, not GONE: the layout keeps its space
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertDoesNotExist()
        assertThat(cardTop()).isEqualTo(cardTop)
    }

    @Test
    fun `visibility is re-rendered on every value including visible to hidden and back`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launchAtLogoutSync()
        assertLogoutWithoutSyncShown(true)

        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = false)
        shell.idle()
        assertLogoutWithoutSyncShown(false)

        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        shell.idle()
        assertLogoutWithoutSyncShown(true)
    }

    @Test
    fun `before the first value the button keeps its visible and the info text its invisible xml default`() {
        launchAtLogoutSync()

        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
    }

    // Compose test rules only see resumed roots, so the state rendered while only STARTED is read from the shell's composition
    @Test
    fun `state is rendered once the view is started without waiting for resume`() {
        launchAtLogoutSync()
        shell.moveActivityTo(Lifecycle.State.CREATED)
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)

        shell.moveActivityTo(Lifecycle.State.STARTED)

        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)
        assertThat(shell.composedTestTags()).contains(LogoutSyncTags.INFO)
    }

    // Section 5.8: the entry collects the logout state while STARTED, as the legacy repeatOnLifecycle(STARTED)
    @Test
    fun `logout state is collected only while the screen is started and its view exists`() {
        launchAtLogoutSync()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)

        shell.moveActivityTo(Lifecycle.State.CREATED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)

        shell.moveActivityTo(Lifecycle.State.STARTED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)

        shell.moveActivityTo(Lifecycle.State.RESUMED)
        val fragment = shell.fragment
        fragment.parentFragmentManager.commitNow { detach(fragment) }
        shell.idle()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        shell.idle()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // Navigation (CP-L3, PC-82, PC-101)

    // Decline is the host's Navigation 3 entry, so the XML destination does not change
    @Test
    fun `logout without sync button opens the decline screen`() {
        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        launchAtLogoutSync()

        shell.openDecline()

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
    }

    @Test
    fun `decline cancel and up go back to the logout sync screen without logging out`() {
        launchAtLogoutSync()
        shell.openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        shell.idle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()

        shell.openDecline()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.UP_BUTTON).performClick()
        shell.idle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()

        shell.assertXmlDestinationIsShell()
        verify(exactly = 0) { logoutSyncDeclineViewModel.onAction(any()) }
    }

    // Section 7.5: back pops Decline first (Navigation 3)
    @Test
    fun `system back with decline on top pops only the decline entry`() {
        launchAtLogoutSync()
        shell.openDecline()

        assertThat(shell.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
        shell.activity.onBackPressedDispatcher.onBackPressed()
        shell.idle()

        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(shell.activity.isFinishing).isFalse()
        shell.assertXmlDestinationIsShell()
    }

    // The legacy `popBackStack()` from `logOutSyncFragment`: back to About, now an entry pop
    @Test
    fun `toolbar up pops one level to about`() {
        launchAtLogoutSync()

        composeTestRule.onNodeWithTag(LogoutSyncTags.UP_BUTTON).performClick()
        shell.idle()

        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        shell.assertXmlDestinationIsShell()
    }

    // The former logout graph's start destination left back to Navigation's default, which popped to About: About is now the
    // entry below on the single back stack, so the host pops to it
    @Test
    fun `system back at the logout sync screen pops to about`() {
        launchAtLogoutSync()

        assertThat(shell.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
        shell.activity.onBackPressedDispatcher.onBackPressed()
        shell.idle()

        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(shell.activity.isFinishing).isFalse()
        shell.assertXmlDestinationIsShell()
    }

    // CP-X3: the Decline entry's password effect shows the settings password dialog on the shell's child FragmentManager, with the
    // logout title and no action key, as the legacy Decline Fragment
    @Test
    fun `decline password effect shows the password dialog with the logout title`() {
        launchAtLogoutSync()
        shell.openDecline()

        declineMvi.effects.trySend(LogoutSyncDeclineUiEffect.ShowPasswordDialog(PASSWORD))
        shell.idle()

        val dialog = checkNotNull(shell.fragment.childFragmentManager.findFragmentByTag(SettingsPasswordDialogFragment.TAG))
        assertThat(dialog.requireArguments().getInt("titleRes")).isEqualTo(IDR.string.dashboard_password_lock_title_logout)
        assertThat(dialog.requireArguments().getString("toMatch")).isEqualTo(PASSWORD)
        assertThat(dialog.requireArguments().getString("action")).isNull()
        onView(withText(IDR.string.dashboard_password_lock_title_logout)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    // CP-X3, PC-84, BR-7: the shell's bridge registration. The real dialog on the shell's child FragmentManager reaches the Decline
    // entry, which confirms the logout once; a wrong password confirms nothing, and no other entry is unlocked.
    @Test
    fun `the correct password in the decline password dialog confirms the logout`() {
        launchAtLogoutSync()
        shell.openDecline()
        declineMvi.effects.trySend(LogoutSyncDeclineUiEffect.ShowPasswordDialog(PASSWORD))
        shell.idle()

        enterSettingsPassword("9999")
        shell.idle()
        verify(exactly = 0) { logoutSyncDeclineViewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }

        enterSettingsPassword(PASSWORD)
        shell.idle()
        verify(exactly = 1) { logoutSyncDeclineViewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }
        verify(exactly = 0) { aboutViewModel.onAction(ofType<AboutUiAction.PasswordUnlocked>()) }
        verify(exactly = 0) { settingsViewModel.onAction(ofType<SettingsUiAction.PasswordUnlocked>()) }
    }

    // The registration follows the Fragment: after the shell's view is re-created (an XML round trip) the unlock still arrives once
    @Test
    fun `the decline password dialog still confirms the logout after the view is re-created`() {
        launchAtLogoutSync()
        shell.recreateView()
        shell.openDecline()
        declineMvi.effects.trySend(LogoutSyncDeclineUiEffect.ShowPasswordDialog(PASSWORD))
        shell.idle()

        enterSettingsPassword(PASSWORD)
        shell.idle()

        verify(exactly = 1) { logoutSyncDeclineViewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }
    }

    // Sync info: collection (CP-S18), navigation and intents (CP-S6, CP-S13, CP-S19), login effect (CP-S4)

    @Test
    fun `sync info is collected only while the logout screen is started and its view exists`() {
        launchAtLogoutSync()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)

        shell.moveActivityTo(Lifecycle.State.CREATED)
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(0)

        shell.moveActivityTo(Lifecycle.State.RESUMED)
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)

        val fragment = shell.fragment
        fragment.parentFragmentManager.commitNow { detach(fragment) }
        shell.idle()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(0)
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        shell.idle()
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
        launchAtLogoutSync()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.NO_MODULES_ERROR)).performClick()
        shell.idle()
        assertModuleSelectionOpened()

        shell.navController.popBackStack()
        shell.recreateView()
        composeTestRule.onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON).performClick()
        shell.idle()
        assertModuleSelectionOpened()
    }

    @Test
    fun `commcare permission and offline instructions open the system settings`() {
        renderRecords(RecordSyncVisibleState.COMM_CARE_ERROR)
        launchAtLogoutSync()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.COMM_CARE_ERROR)).performClick()
        val appDetails = shadowOf(shell.activity).nextStartedActivity
        assertThat(appDetails.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(appDetails.data).isEqualTo(Uri.fromParts("package", shell.context.packageName, null))

        renderRecords(RecordSyncVisibleState.OFFLINE_ERROR)
        shell.idle()
        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.OFFLINE_ERROR)).performClick()
        assertThat(shadowOf(shell.activity).nextStartedActivity.action).isEqualTo(Settings.ACTION_WIRELESS_SETTINGS)
    }

    @Test
    fun `sync and login buttons send their actions to the logout panel sync info`() {
        syncMvi.state.value = SyncInfoUiState(
            syncInfo = SyncInfo(
                isLoginPromptSectionVisible = true,
                syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = true, isSyncButtonEnabled = true),
            ),
        )
        launchAtLogoutSync()

        composeTestRule.onNodeWithTag(SyncInfoTags.SYNC_RECORDS_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SyncInfoTags.LOGIN_BUTTON).performClick()
        shell.idle()

        verify(exactly = 1) { logoutPanelSync.onAction(SyncInfoUiAction.SyncRecordsClicked) }
        verify(exactly = 1) { logoutPanelSync.onAction(SyncInfoUiAction.RequestLogin) }
        verify(exactly = 0) { mainCardSync.onAction(SyncInfoUiAction.SyncRecordsClicked) }
    }

    // The logout host hides the records button unless the state shows it (SyncInfoRenderRules.isSyncButtonVisible)
    @Test
    fun `records button follows the state in the logout panel`() {
        syncMvi.state.value = SyncInfoUiState(
            syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = false, isSyncButtonEnabled = true)),
        )
        launchAtLogoutSync()

        composeTestRule.onNodeWithTag(SyncInfoTags.SYNC_RECORDS_BUTTON).assertDoesNotExist()
    }

    @Test
    fun `login effect navigates to login once with the login params`() {
        launchAtLogoutSync()

        sendLoginRequest()

        assertLoginNavigations(count = 1)
    }

    @Test
    fun `login effect sent while the logout screen is stopped navigates once it starts again`() {
        launchAtLogoutSync()
        shell.moveActivityTo(Lifecycle.State.CREATED)
        sendLoginRequest()
        assertLoginNavigations(count = 0)

        shell.moveActivityTo(Lifecycle.State.RESUMED)

        assertLoginNavigations(count = 1)
    }

    /** Signed in: Main → Settings → About → logout sync, with the logout panel's sync info mock for the new entry. */
    private fun launchAtLogoutSync() {
        shell.launch()
        syncInfoViewModel = logoutPanelSync
        shell.openLogoutSync(aboutMvi.effects)
    }

    /**
     * Back from another module's graph as in the app: [result] is set for the shell's entry, the graph is popped and the shell's
     * view is re-created (its result listeners read the result when registered).
     */
    private fun returnWithResult(
        targetDestinationId: Int,
        result: java.io.Serializable,
    ) {
        shell.navController.seedNavigationResult(R.id.dashboardFragment, targetDestinationId, result)
        shell.navController.popBackStack()
        shell.recreateView()
        shell.assertXmlDestinationIsShell()
    }

    private fun assertModuleSelectionOpened() {
        assertThat(shell.navController.currentDestination?.id).isEqualTo(ModuleSelectorR.id.moduleSelectionFragment)
        assertThat(shell.navController.previousBackStackEntry?.destination?.id).isEqualTo(R.id.dashboardFragment)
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
        shell.idle()
    }

    @Suppress("DEPRECATION")
    private fun assertLoginNavigations(count: Int) {
        val loginEntries = shell.navController.backStack.filter { it.destination.id == LoginR.id.loginFormFragment }
        assertThat(loginEntries).hasSize(count)
        val paramsKey = LOGIN_PARAMS.toBundle().keySet().single()
        loginEntries.forEach { assertThat(it.arguments?.getSerializable(paramsKey)).isEqualTo(LOGIN_PARAMS) }
    }

    private companion object {
        const val PASSWORD = "1234"
        val LOGIN_PARAMS = LoginParams(projectId = "projectId", userId = TokenizableString.Raw("userId"))
    }
}
