package com.simprints.feature.dashboard.host

import android.content.Context
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.preference.PreferenceManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.core.tools.utils.LanguageHelper
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.logout.sync.LogoutSyncTags
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineTags
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineViewModel
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.settings.SettingsTags
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.settings.TestSettingsViewModels
import com.simprints.feature.dashboard.settings.about.AboutTags
import com.simprints.feature.dashboard.settings.about.AboutViewModel
import com.simprints.feature.dashboard.settings.about.TestAboutViewModels
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionRecords
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.applyDashboardAppTheme
import com.simprints.feature.dashboard.tools.currentDestinationFragment
import com.simprints.feature.dashboard.tools.dashboardNavController
import com.simprints.feature.dashboard.tools.enterSettingsPassword
import com.simprints.feature.dashboard.tools.grantNotExportedReceiverPermission
import com.simprints.feature.dashboard.tools.saveAndDestroyForProcessDeath
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.feature.storage.alert.ShowStorageAlertIfNecessaryUseCase
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import com.simprints.infra.eventsync.status.models.EventSyncState
import com.simprints.infra.sync.ImageSyncStatus
import com.simprints.infra.sync.OneTime
import com.simprints.infra.sync.SyncOrchestrator
import com.simprints.infra.sync.SyncStatus
import com.simprints.infra.sync.devicestate.DeviceDataState
import com.simprints.infra.sync.devicestate.DeviceStateDataTracker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import javax.inject.Inject
import com.simprints.feature.module.selector.R as ModuleSelectorR
import com.simprints.infra.resources.R as IDR

/**
 * BR-5 / BR-6 / BR-7 of the logout entries of the dashboard's single Navigation 3 host (handoff sections 7.5, 7.6, 13.2), flag on,
 * in the real [DashboardActivity]: Main → Settings → About → confirmed logout → the `LogoutSyncKey` entry (legacy
 * `logout_navigation`), all inside the `dashboardFragment` destination, then
 *
 * - an XML round trip (module selection, an XML exit of the logout panel, and back) keeps the shell Fragment, re-creates its view,
 *   restores the `LogoutSyncKey` entry's saved state (its scroll position), keeps the entry's `hiltViewModel()`
 *   `LogoutSyncViewModel` and attaches its sync info panel in pre-logout mode again;
 * - a rotation keeps the entry, its scroll position and its ViewModel;
 * - after process death the logout entry and its saved state come back;
 * - with the Decline entry pushed, a rotation and process death keep Decline on top (H2: the back stack is saved); back with
 *   Decline on top pops Decline, also after stop/start and after a rotation (the Navigation 3 back callback keeps its priority
 *   over the NavHostFragment's);
 * - BR-7: an unlock in the Decline password dialog, restored after a rotation or process death, confirms the logout in the
 *   Decline entry's ViewModel of that moment;
 * - back and toolbar up at the logout entry pop it (the legacy `logout_navigation` pop): About again, the logout ViewModel cleared.
 *
 * The Decline ViewModels are real, one per ViewModel store (TestDeclineViewModelModule, PR-5 test rule), each with its own sync
 * orchestrator, so the test sees which instance logs out.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = "w851dp-h393dp-land")
class DashboardLogoutNavRoundTripTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @BindValue
    @JvmField
    val showStorageAlertIfNecessary = mockk<ShowStorageAlertIfNecessaryUseCase>(relaxed = true)

    @BindValue
    @JvmField
    internal val mainViewModel = mockk<MainViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val projectDetailsViewModel = mockk<ProjectDetailsViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val dailyActivityViewModel = mockk<DailyActivityViewModel>(relaxed = true)

    // Shared by the main card and the logout panel (one binding); each entry attaches it with its own mode
    @BindValue
    @JvmField
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)

    // Real entry ViewModel (fake sync sources), so the test can see whether the entry's ViewModel store clears it
    @BindValue
    @JvmField
    internal val logoutSyncViewModel = LogoutSyncViewModel(
        syncOrchestrator = mockk<SyncOrchestrator>(relaxed = true) {
            every { observeSyncState() } returns MutableStateFlow(
                SyncStatus(
                    eventSyncState = mockk<EventSyncState>(relaxed = true),
                    imageSyncStatus = ImageSyncStatus(isSyncing = false, progress = null, lastUpdateTimeMillis = null),
                ),
            )
        },
        deviceStateDataTracker = mockk<DeviceStateDataTracker>(relaxed = true) {
            every { observeDeviceDataState() } returns MutableStateFlow(mockk<DeviceDataState>(relaxed = true))
        },
    )

    @Inject
    lateinit var authStore: AuthStore

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var dashboard: ActivityScenario<DashboardActivity>? = null
    private val dashboardControllers = mutableListOf<ActivityController<DashboardActivity>>()
    private var isLogoutViewModelCleared = false

    // The Settings and About entries on the way to the logout screen (real ViewModels, one per ViewModel store)
    private val settingsViewModels = TestSettingsViewModels()
    private val aboutViewModels = TestAboutViewModels()

    // Every Decline ViewModel Hilt created (TestDeclineViewModelModule), with its own sync orchestrator, in creation order
    private val declineViewModels = mutableListOf<Pair<LogoutSyncDeclineViewModel, SyncOrchestrator>>()
    private val clearedDeclineViewModels = mutableListOf<LogoutSyncDeclineViewModel>()

    init {
        current = this
    }

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        context.disableAnimations()
        PreferenceManager
            .getDefaultSharedPreferences(context)
            .edit()
            .clear()
            .commit()
        LanguageHelper.init(context)
        context.applyDashboardAppTheme()
        context.grantNotExportedReceiverPermission()
        every { authStore.signedInProjectId } returns "projectId"
        mainViewModel.stubMvi(MainUiState(isConsentRequired = true))
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState())
        dailyActivityViewModel.stubMvi(DailyActivityUiState())
        // A panel taller than the landscape viewport, so the logout column scrolls
        syncInfoViewModel.stubMvi(
            SyncInfoUiState(
                isPreLogoutUpSync = true,
                syncInfo = SyncInfo(
                    isLoginPromptSectionVisible = true,
                    syncInfoSectionRecords = SyncInfoSectionRecords(
                        counterTotalRecords = "10",
                        counterRecordsToUpload = "1",
                        counterImagesToUpload = "2",
                        isSyncButtonVisible = true,
                        isSyncButtonEnabled = true,
                        isFooterLastSyncTimeVisible = true,
                    ),
                ),
            ),
        )
        logoutSyncViewModel.addCloseable { isLogoutViewModelCleared = true }
    }

    @After
    fun tearDown() {
        dashboard?.close()
        dashboardControllers.forEach { runCatching { it.pause().stop().destroy() } }
    }

    @Test
    fun `logout entry keeps its state and ViewModel over an XML round trip`() {
        launchLogout()
        val shell = currentFragment()
        val firstView = shell.requireView()
        val scrolled = scrollLogoutContent()

        // Logout sync → module selection (XML, the panel's select modules navigation) destroys the shell's view; back re-creates it
        navController().navigate(R.id.action_dashboardFragment_to_moduleSelection)
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(ModuleSelectorR.id.moduleSelectionFragment)
        assertThat(shell.view).isNull()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(currentFragment()).isSameInstanceAs(shell)
        assertThat(shell.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(logoutContentScroll()).isEqualTo(scrolled)
        assertThat(isLogoutViewModelCleared).isFalse()
        assertThat(aboutViewModels.cleared).isEmpty()
        // Main attached its card once; the logout entry attached its panel for both of its compositions, always in pre-logout mode
        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        verify(exactly = 2) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true)) }
    }

    @Test
    fun `logout entry keeps its state and ViewModel over a rotation`() {
        launchLogout()
        val scrolled = scrollLogoutContent()

        checkNotNull(dashboard).recreate()
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(logoutContentScroll()).isEqualTo(scrolled)
        assertThat(isLogoutViewModelCleared).isFalse()
    }

    // Section 7.6 (c): DashboardActivity restores the shell's view state, so the back stack and the LogoutSyncKey entry's saved
    // state come back; the ViewModels are new in a real process
    @Test
    fun `logout entry restores its saved state after process death`() {
        val first = launchLogoutForProcessDeath()
        val scrolled = scrollLogoutContent()

        val second = restoreAfterProcessDeath(first)

        assertThat(second.dashboardNavController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(logoutContentScroll()).isEqualTo(scrolled)
        // The restored back stack still has About below the logout entry
        second.get().onBackPressedDispatcher.onBackPressed()
        idle()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
    }

    // H2: the back stack is saved with the shell's view, so a pushed Decline survives a rotation...
    @Test
    fun `decline entry stays on top over a rotation`() {
        launchLogout()
        openDecline()
        val declineViewModel = declineViewModels.single().first

        checkNotNull(dashboard).recreate()
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        // Same entry, same ViewModel (its store survives the configuration change)
        assertThat(declineViewModels.map { it.first }).containsExactly(declineViewModel)
        assertThat(clearedDeclineViewModels).isEmpty()
    }

    // ...and process death
    @Test
    fun `decline entry stays on top after process death`() {
        val first = launchLogoutForProcessDeath()
        openDecline()

        val second = restoreAfterProcessDeath(first)

        assertThat(second.dashboardNavController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        // A new process has new ViewModels: the old Decline ViewModel went with its activity
        assertThat(declineViewModels).hasSize(2)
        assertThat(clearedDeclineViewModels).containsExactly(declineViewModels.first().first)
        second.get().onBackPressedDispatcher.onBackPressed()
        idle()
        assertThat(second.dashboardNavController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
    }

    // Section 7.5: stop/start re-adds the NavHostFragment's back callback; the Navigation 3 callback must still win while Decline
    // is on top
    @Test
    fun `back with decline on top pops decline, also after stop and start`() {
        launchLogout()
        openDecline()

        checkNotNull(dashboard).moveToState(Lifecycle.State.CREATED)
        checkNotNull(dashboard).moveToState(Lifecycle.State.RESUMED)
        idle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertDoesNotExist()
        assertThat(clearedDeclineViewModels).hasSize(1)

        // Back again pops the logout entry: About
        pressBack()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
    }

    @Test
    fun `back with decline on top pops decline after a rotation`() {
        launchLogout()
        openDecline()

        checkNotNull(dashboard).recreate()
        idle()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertDoesNotExist()
        pressBack()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
    }

    // BR-7: the password dialog is restored on the re-created shell's child FragmentManager; its unlock reaches the re-created
    // shell's bridge and the Decline entry, whose (retained) ViewModel logs out once
    @Test
    fun `decline password unlock after a rotation confirms the logout`() {
        launchLogout()
        openDecline()
        askForThePassword()

        checkNotNull(dashboard).recreate()
        idle()
        enterSettingsPassword(PASSWORD)
        idle()

        val (viewModel, orchestrator) = declineViewModels.single()
        verify(exactly = 1) { orchestrator.execute(OneTime.Logout.start()) }
        assertThat(clearedDeclineViewModels).doesNotContain(viewModel)
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
    }

    // BR-7 after process death: the dialog, the Decline entry and the bridge are all new; the unlock reaches the new ViewModel
    @Test
    fun `decline password unlock after process death confirms the logout`() {
        val first = launchLogoutForProcessDeath()
        openDecline()
        askForThePassword()

        restoreAfterProcessDeath(first)
        enterSettingsPassword(PASSWORD)
        idle()

        assertThat(declineViewModels).hasSize(2)
        verify(exactly = 0) { declineViewModels.first().second.execute(OneTime.Logout.start()) }
        verify(exactly = 1) { declineViewModels.last().second.execute(OneTime.Logout.start()) }
    }

    // The legacy back at the start of `logout_navigation` popped the logout graph back to About; the entry pops the same way
    @Test
    fun `back at the logout entry pops it back to about and clears its ViewModel`() {
        launchLogout()
        val aboutViewModel = aboutViewModels.created.single()

        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        assertThat(isLogoutViewModelCleared).isTrue()
        assertThat(aboutViewModels.created).containsExactly(aboutViewModel)
        assertThat(aboutViewModels.cleared).isEmpty()
    }

    @Test
    fun `toolbar up at the logout entry pops it back to about`() {
        launchLogout()

        composeTestRule.onNodeWithTag(LogoutSyncTags.UP_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(isLogoutViewModelCleared).isTrue()
    }

    private fun launchLogout() {
        dashboard = ActivityScenario.launch(DashboardActivity::class.java)
        idle()
        openLogoutFromMain()
        assertThat(currentFragment()).isInstanceOf(DashboardFragment::class.java)
    }

    // A real activity built by Robolectric, so its saved state can be taken and restored
    private fun launchLogoutForProcessDeath(): ActivityController<DashboardActivity> {
        val first = Robolectric.buildActivity(DashboardActivity::class.java).setup()
        dashboardControllers += first
        idle()
        openLogoutFromMain()
        return first
    }

    private fun restoreAfterProcessDeath(first: ActivityController<DashboardActivity>): ActivityController<DashboardActivity> {
        val saved = first.saveAndDestroyForProcessDeath()
        dashboardControllers -= first
        idle()
        return Robolectric.buildActivity(DashboardActivity::class.java).setup(saved).also { second ->
            dashboardControllers += second
            idle()
        }
    }

    // What the user does: Main → Settings → About → log out (no password, pending data) → confirm; all entries of the one host
    private fun openLogoutFromMain() {
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(AboutTags.DIALOG_LOG_OUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
    }

    private fun openDecline() {
        composeTestRule
            .onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON)
            .performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
    }

    // The project has a settings password: log out asks for it (the shell shows the dialog on its child FragmentManager)
    private fun askForThePassword() {
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON)
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        idle()
        onView(withText(IDR.string.dashboard_password_lock_title_logout)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    // A real Decline ViewModel, as Hilt would build it, with a password-locked project and its own orchestrator
    private fun newDeclineViewModel(): LogoutSyncDeclineViewModel {
        val orchestrator = mockk<SyncOrchestrator>(relaxed = true) {
            every { execute(any<OneTime>()) } returns Job().apply { complete() }
        }
        val configRepository = mockk<ConfigRepository> {
            coEvery { getProjectConfiguration() } returns mockk<ProjectConfiguration> {
                every { general.settingsPassword } returns SettingsPasswordConfig.Locked(PASSWORD)
            }
        }
        return LogoutSyncDeclineViewModel(configRepository = configRepository, syncOrchestrator = orchestrator).also { viewModel ->
            declineViewModels += viewModel to orchestrator
            viewModel.addCloseable { clearedDeclineViewModels += viewModel }
        }
    }

    /** Hilt creates a new Decline ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestDeclineViewModelModule {
        @Provides
        fun declineViewModel(): LogoutSyncDeclineViewModel = current.newDeclineViewModel()
    }

    /** Hilt creates a new Settings ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestSettingsViewModelModule {
        @Provides
        fun settingsViewModel(): SettingsViewModel = current.settingsViewModels.create()
    }

    /** Hilt creates a new About ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestAboutViewModelModule {
        @Provides
        fun aboutViewModel(): AboutViewModel = current.aboutViewModels.create()
    }

    private fun navController(): NavController = checkNotNull(dashboard).dashboardNavController()

    private fun currentFragment() = checkNotNull(dashboard).currentDestinationFragment()

    private fun scrollLogoutContent(): Float {
        composeTestRule
            .onNodeWithTag(LogoutSyncTags.CONTENT)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, SCROLL_BY_PX) }
        idle()
        val scrolled = logoutContentScroll()
        assertThat(scrolled).isGreaterThan(0f)
        return scrolled
    }

    private fun logoutContentScroll(): Float = composeTestRule
        .onNodeWithTag(LogoutSyncTags.CONTENT)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .value()

    private fun pressBack() {
        checkNotNull(dashboard).onActivity { it.onBackPressedDispatcher.onBackPressed() }
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val PASSWORD = "1234"

        lateinit var current: DashboardLogoutNavRoundTripTest

        // Less than the column's smallest scroll range (Robolectric measures the re-created screen once before its final layout,
        // which would clamp a larger offset)
        const val SCROLL_BY_PX = 100f
    }
}
