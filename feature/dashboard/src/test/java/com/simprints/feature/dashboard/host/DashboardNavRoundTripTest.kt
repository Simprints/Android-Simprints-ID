package com.simprints.feature.dashboard.host

import android.app.Activity
import android.content.Context
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import com.simprints.core.broadcasts.InternalBroadcaster
import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.core.tools.utils.LanguageHelper
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.logout.sync.LogoutSyncTags
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.requestlogin.LogoutReason
import com.simprints.feature.dashboard.requestlogin.RequestLoginTags
import com.simprints.feature.dashboard.settings.SettingsTags
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.settings.TestSettingsViewModels
import com.simprints.feature.dashboard.settings.about.AboutTags
import com.simprints.feature.dashboard.settings.about.AboutViewModel
import com.simprints.feature.dashboard.settings.about.TestAboutViewModels
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionTags
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionViewModel
import com.simprints.feature.dashboard.settings.fingerselection.TestFingerSelectionViewModels
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionModules
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionRecords
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoTags
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiEffect
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.applyDashboardAppTheme
import com.simprints.feature.dashboard.tools.currentDestinationFragment
import com.simprints.feature.dashboard.tools.dashboardNavController
import com.simprints.feature.dashboard.tools.enterSettingsPassword
import com.simprints.feature.dashboard.tools.grantNotExportedReceiverPermission
import com.simprints.feature.dashboard.tools.saveAndDestroyForProcessDeath
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.feature.login.LoginParams
import com.simprints.feature.storage.alert.ShowStorageAlertIfNecessaryUseCase
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import com.simprints.infra.eventsync.status.models.EventSyncState
import com.simprints.infra.sync.ImageSyncStatus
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import javax.inject.Inject
import com.simprints.feature.consent.R as ConsentR
import com.simprints.feature.login.R as LoginR
import com.simprints.feature.module.selector.R as ModuleSelectorR
import com.simprints.feature.troubleshooting.R as TroubleshootingR
import com.simprints.infra.resources.R as IDR

/**
 * BR-5 / BR-6 / BR-7 (handoff sections 7.5, 7.6, 13.2) of the dashboard's single Navigation 3 host in the real
 * [DashboardActivity] (a TestNavHostController does not destroy and re-create the shell's view). Every dashboard screen is an entry
 * of `DashboardNavHost` inside the `dashboardFragment` destination, so the XML destination stays `dashboardFragment` throughout; XML
 * round trips only happen to the other modules' graphs (privacy notice, module selection, troubleshooting), and each one destroys
 * and re-creates the shell's view while the Fragment stays on the back stack.
 *
 * - Main, the root of the signed-in stack: an XML round trip (privacy notice) and a rotation keep the `MainKey` entry's saved state
 *   (its scroll position) and its `hiltViewModel()` ViewModels; after process death the entry's saved state is restored; back at
 *   Main is not consumed by Navigation 3 and finishes the Activity (CP-M7).
 * - Settings: Main → Settings → Sync information (Navigation 3) → module selection (XML, the sync info's select modules) → back
 *   shows Sync information, back again Settings with its scroll position and the same `SettingsViewModel`; a rotation and process
 *   death keep Settings on top (H2: the back stack is saved); back with Settings on top pops Settings, also after stop/start and
 *   after a rotation (the Navigation 3 back callback keeps its priority over the NavHostFragment's), and popping clears its
 *   ViewModel; BR-7: an unlock in the language password dialog, restored after a rotation or process death, opens the language
 *   dialog in the Settings entry's ViewModel of that moment.
 * - Finger selection: rotation keeps it on top with the same ViewModel; back pops it to Settings (its ViewModel cleared), then Main.
 * - About: rotation keeps it on top with the same ViewModel; troubleshooting (XML, five taps on Sync & Search) and back show About
 *   with the same ViewModel; the confirmed logout pushes the logout sync entry and back shows About again; back pops About to
 *   Settings (its ViewModel cleared), then Main. BR-7: a `logout` unlock restored after a rotation opens the logout sync entry.
 * - Logout (`DashboardActivity.onLogout`): the whole stack is replaced by a new shell at request login, whose entries' ViewModels
 *   are new and the old ones cleared; the logout reason is shown once (not again after a rotation or process death); back at
 *   request login finishes the Activity.
 *
 * The Settings, Finger selection and About ViewModels are real, one per ViewModel store (TestSettingsViewModelModule and its
 * siblings, PR-5 test rule), so the test sees which instance each entry gets. The Main ViewModels are real single instances
 * (`@BindValue`), so the test sees when an entry's store clears them.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = "w851dp-h393dp-land")
class DashboardNavRoundTripTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @BindValue
    @JvmField
    val showStorageAlertIfNecessary = mockk<ShowStorageAlertIfNecessaryUseCase>(relaxed = true)

    // One mock for every sync info entry (Main card, standalone screen, logout panel)
    @BindValue
    @JvmField
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)
    private lateinit var syncInfoMvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>

    // Real ViewModels (with mocked collaborators), so the test can see whether the entry's ViewModel store clears them
    private val configRepository = mockk<ConfigRepository>(relaxed = true) {
        coEvery { getProject() } returns null
        // The project collects consent, so Main's menu offers the privacy notice (an XML exit of the host)
        coEvery { getProjectConfiguration().consent.collectConsent } returns true
    }

    @BindValue
    @JvmField
    internal val mainViewModel = MainViewModel(configRepository, mockk(relaxed = true), Dispatchers.Unconfined)

    @BindValue
    @JvmField
    internal val projectDetailsViewModel = ProjectDetailsViewModel(configRepository, mockk(relaxed = true), mockk(relaxed = true))

    @BindValue
    @JvmField
    internal val dailyActivityViewModel = DailyActivityViewModel(mockk(relaxed = true), mockk(relaxed = true))

    @Inject
    lateinit var authStore: AuthStore

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clearedViewModels = mutableListOf<String>()
    private var dashboard: ActivityScenario<DashboardActivity>? = null
    private val dashboardControllers = mutableListOf<ActivityController<DashboardActivity>>()

    // Every Settings ViewModel Hilt created (TestSettingsViewModelModule), in creation order
    private val settingsViewModels = TestSettingsViewModels()

    // Every Finger selection ViewModel Hilt created (TestFingerSelectionViewModelModule), in creation order
    private val fingerSelectionViewModels = TestFingerSelectionViewModels()

    // Every About ViewModel Hilt created (TestAboutViewModelModule), in creation order
    private val aboutViewModels = TestAboutViewModels()

    init {
        current = this
    }

    @Before
    fun setUp() {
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
        // A sync card taller than the landscape viewport, so the main column scrolls; the module section offers the module
        // selection (an XML exit of the sync info screens)
        syncInfoMvi = syncInfoViewModel.stubMvi(
            SyncInfoUiState(
                isPreLogoutUpSync = false,
                syncInfo = SyncInfo(
                    isLoginPromptSectionVisible = true,
                    syncInfoSectionRecords = SyncInfoSectionRecords(
                        counterTotalRecords = "10",
                        counterRecordsToUpload = "1",
                        counterRecordsToDownload = "2",
                        isSyncButtonVisible = true,
                        isSyncButtonEnabled = true,
                        isFooterLastSyncTimeVisible = true,
                    ),
                    syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true),
                ),
            ),
        )
        mainViewModel.addCloseable { clearedViewModels += "main" }
        projectDetailsViewModel.addCloseable { clearedViewModels += "projectDetails" }
        dailyActivityViewModel.addCloseable { clearedViewModels += "dailyActivity" }
    }

    @After
    fun tearDown() {
        dashboard?.close()
        dashboardControllers.forEach { runCatching { it.pause().stop().destroy() } }
    }

    // Main entry

    @Test
    fun `main entry keeps its state and ViewModels over an XML round trip`() {
        launchDashboard()
        val shell = currentFragment()
        val firstView = shell.requireView()
        val scrolled = scrollMainCards()

        // Main → privacy notice (XML, the menu entry) destroys the shell's view; back re-creates it
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).performClick()
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(ConsentR.id.privacyNoticeFragment)
        assertThat(shell.view).isNull()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(currentFragment()).isSameInstanceAs(shell)
        assertThat(shell.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(mainCardsScroll()).isEqualTo(scrolled)
        assertThat(clearedViewModels).isEmpty()
        // The Main entry attaches its sync info card again for the new composition (the ViewModel ignores a second attach)
        verify(exactly = 2) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
    }

    @Test
    fun `main entry keeps its state and ViewModels over a rotation`() {
        launchDashboard()
        val scrolled = scrollMainCards()
        // The overflow menu's open state is saveable state inside the entry too
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()

        checkNotNull(dashboard).recreate()
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
        assertThat(mainCardsScroll()).isEqualTo(scrolled)
        assertThat(clearedViewModels).isEmpty()
    }

    // Section 7.6 (c): after process death DashboardActivity restores the shell's view state, so the MainKey entry's saved state
    // comes back (scroll position, open overflow menu); the ViewModels are new in a real process
    @Test
    fun `main entry restores its saved state after process death`() {
        val first = launchDashboardForProcessDeath()
        val scrolled = scrollMainCards()
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()

        val second = restoreAfterProcessDeath(first)

        assertThat(second.dashboardNavController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
        assertThat(mainCardsScroll()).isEqualTo(scrolled)
    }

    @Test
    fun `back at main is not consumed by the Navigation 3 host and finishes the activity`() {
        launchDashboard()
        // The shell is the root of the graph and Main the only entry, so only the Activity's default handling is left
        assertThat(navController().previousBackStackEntry).isNull()

        pressBack()

        assertThat(activity().isFinishing).isTrue()
    }

    // Settings entry

    // Main → Settings → Sync information (Navigation 3) → module selection (XML) → back shows Sync information, then Settings with
    // its scroll position and the same ViewModel
    @Test
    fun `settings entry keeps back stack, state and ViewModel over an XML round trip`() {
        launchDashboard()
        openSettings()
        val shell = currentFragment()
        val firstView = shell.requireView()
        val scrolled = scrollSettings()
        val settingsViewModel = settingsViewModels.created.single()
        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)

        composeTestRule
            .onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON)
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(ModuleSelectorR.id.moduleSelectionFragment)
        assertThat(shell.view).isNull()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertDoesNotExist()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(currentFragment()).isSameInstanceAs(shell)
        assertThat(shell.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        pressBack()

        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsScroll()).isEqualTo(scrolled)
        assertThat(settingsViewModels.created).containsExactly(settingsViewModel)
        assertThat(settingsViewModels.cleared).isEmpty()
        assertThat(clearedViewModels).isEmpty()
        // Main attached its card once (not composed since); the standalone entry attached for both of its compositions
        verify(exactly = 3) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
    }

    // The Navigation 3 back stack does not change when an XML graph opens, so a second tap before the shell's view goes away reaches
    // the shell again; it must not open the graph a second time.
    @Test
    fun `a double tap on select modules opens module selection once`() {
        launchDashboard()
        openSettings()
        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        val selectModules = composeTestRule.onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON).performScrollTo().fetchSemanticsNode()
        val click = checkNotNull(selectModules.config[SemanticsActions.OnClick].action)

        composeTestRule.runOnUiThread {
            click()
            click()
        }
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(ModuleSelectorR.id.moduleSelectionFragment)
        assertThat(navController().previousBackStackEntry?.destination?.id).isEqualTo(R.id.dashboardFragment)
    }

    @Test
    fun `two login requests in a row open login once`() {
        launchDashboard()

        syncInfoMvi.effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        syncInfoMvi.effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        idle()

        val loginEntries = navController().currentBackStack.value.filter { it.destination.id == LoginR.id.loginFormFragment }
        assertThat(loginEntries).hasSize(1)
    }

    // H2: the back stack is saved with the shell's view, so a pushed Settings survives a rotation...
    @Test
    fun `settings entry stays on top over a rotation`() {
        launchDashboard()
        openSettings()
        val scrolled = scrollSettings()
        val settingsViewModel = settingsViewModels.created.single()

        checkNotNull(dashboard).recreate()
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsScroll()).isEqualTo(scrolled)
        // Same entry, same ViewModel (its store survives the configuration change)
        assertThat(settingsViewModels.created).containsExactly(settingsViewModel)
        assertThat(settingsViewModels.cleared).isEmpty()
    }

    // ...and process death (a rebuilt `remember { NavBackStack(BaseKey) }` would come back on Main)
    @Test
    fun `settings entry stays on top after process death`() {
        val first = launchDashboardForProcessDeath()
        openSettings()
        val scrolled = scrollSettings()

        val second = restoreAfterProcessDeath(first)

        assertThat(second.dashboardNavController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsScroll()).isEqualTo(scrolled)
        // A new process has new ViewModels: the old Settings ViewModel went with its activity
        assertThat(settingsViewModels.created).hasSize(2)
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.first())
        second.get().onBackPressedDispatcher.onBackPressed()
        idle()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(second.dashboardNavController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(second.get().isFinishing).isFalse()
    }

    // Section 7.5: stop/start re-adds the NavHostFragment's back callback; the Navigation 3 callback must still win while Settings
    // is on top
    @Test
    fun `back with settings on top pops settings, also after stop and start`() {
        launchDashboard()
        openSettings()
        val activity = activity()

        checkNotNull(dashboard).moveToState(Lifecycle.State.CREATED)
        checkNotNull(dashboard).moveToState(Lifecycle.State.RESUMED)
        idle()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.single())
        assertThat(activity.isFinishing).isFalse()

        // At the start entry back falls through again: the shell is the graph root, the Activity finishes
        pressBack()
        assertThat(activity.isFinishing).isTrue()
    }

    @Test
    fun `back with settings on top pops settings after a rotation`() {
        launchDashboard()
        openSettings()

        checkNotNull(dashboard).recreate()
        idle()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        val activity = activity()
        assertThat(activity.isFinishing).isFalse()
        pressBack()
        assertThat(activity.isFinishing).isTrue()
    }

    // BR-7: the password dialog is restored on the re-created shell's child FragmentManager; its unlock reaches the re-created
    // shell's bridge and the Settings entry, whose (retained) ViewModel opens the language dialog
    @Test
    fun `language password unlock after a rotation opens the language dialog`() {
        settingsViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        launchDashboard()
        openSettings()
        askForThePassword()

        checkNotNull(dashboard).recreate()
        idle()
        enterSettingsPassword(PASSWORD)
        idle()

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_DIALOG).assertIsDisplayed()
        assertThat(settingsViewModels.created).hasSize(1)
        assertThat(
            settingsViewModels.created
                .single()
                .uiState.value.isLanguageDialogVisible,
        ).isTrue()
    }

    // BR-7 after process death: the dialog, the Settings entry and the bridge are all new; the unlock reaches the new ViewModel
    @Test
    fun `language password unlock after process death opens the language dialog`() {
        settingsViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        val first = launchDashboardForProcessDeath()
        openSettings()
        askForThePassword()

        restoreAfterProcessDeath(first)
        enterSettingsPassword(PASSWORD)
        idle()

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_DIALOG).assertIsDisplayed()
        assertThat(settingsViewModels.created).hasSize(2)
        assertThat(
            settingsViewModels.created
                .first()
                .uiState.value.isLanguageDialogVisible,
        ).isFalse()
        assertThat(
            settingsViewModels.created
                .last()
                .uiState.value.isLanguageDialogVisible,
        ).isTrue()
    }

    // Finger selection entry

    @Test
    fun `finger selection entry stays on top over a rotation and back returns to settings, then to main`() {
        launchDashboard()
        openSettings()
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader("SimMatcher")).assertIsDisplayed()
        val fingerSelectionViewModel = fingerSelectionViewModels.created.single()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)

        checkNotNull(dashboard).recreate()
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader("SimMatcher")).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        // Same entry, same ViewModel (its store survives the configuration change); the re-created screen loads again (CP-F4)
        assertThat(fingerSelectionViewModels.created).containsExactly(fingerSelectionViewModel)
        assertThat(fingerSelectionViewModels.cleared).isEmpty()
        assertThat(fingerSelectionViewModels.loads).isEqualTo(2)

        pressBack()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertDoesNotExist()
        assertThat(fingerSelectionViewModels.cleared).containsExactly(fingerSelectionViewModel)
        assertThat(settingsViewModels.cleared).isEmpty()

        pressBack()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.single())
        assertThat(activity().isFinishing).isFalse()
        assertThat(clearedViewModels).isEmpty()
    }

    // About entry

    @Test
    fun `about entry stays on top over a rotation and an XML round trip, pushes the logout sync and back returns to settings, then main`() {
        launchDashboard()
        openSettings()
        openAbout()
        val shell = currentFragment()
        val aboutViewModel = aboutViewModels.created.single()

        checkNotNull(dashboard).recreate()
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(aboutViewModels.created).containsExactly(aboutViewModel)
        assertThat(aboutViewModels.cleared).isEmpty()

        // Troubleshooting (XML, five quick taps on Sync & Search, no password) destroys the shell's view; back re-creates it with
        // About still on top
        val rotatedShell = currentFragment()
        assertThat(rotatedShell).isNotSameInstanceAs(shell)
        repeat(TROUBLESHOOTING_TAPS) {
            composeTestRule.onNodeWithTag(AboutTags.SYNC_AND_SEARCH_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        }
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(TroubleshootingR.id.troubleshootingFragment)
        assertThat(rotatedShell.view).isNull()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()
        pressBack()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(currentFragment()).isSameInstanceAs(rotatedShell)
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(aboutViewModels.created).containsExactly(aboutViewModel)
        assertThat(aboutViewModels.cleared).isEmpty()

        // Log out (no password, pending data): the confirmation, then the logout sync entry (Navigation 3)
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(AboutTags.DIALOG_LOG_OUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()

        // Back at the logout sync entry pops it: About again, with the same ViewModel
        pressBack()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(aboutViewModels.created).containsExactly(aboutViewModel)
        assertThat(aboutViewModels.cleared).isEmpty()
        assertThat(aboutViewModels.logouts).isEqualTo(0)

        pressBack()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()
        assertThat(aboutViewModels.cleared).containsExactly(aboutViewModel)
        assertThat(settingsViewModels.cleared).isEmpty()

        pressBack()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.single())
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(activity().isFinishing).isFalse()
        assertThat(clearedViewModels).isEmpty()
    }

    // BR-7: the password dialog is restored on the re-created shell's child FragmentManager; its `logout` unlock reaches the
    // re-created shell's bridge and the About entry, whose (retained) ViewModel opens the logout sync entry
    @Test
    fun `logout password unlock after a rotation opens the logout sync screen`() {
        aboutViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        launchDashboard()
        openSettings()
        openAbout()
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        onView(withText(IDR.string.dashboard_password_lock_title_default)).inRoot(isDialog()).check(matches(isDisplayed()))

        checkNotNull(dashboard).recreate()
        idle()
        enterSettingsPassword(PASSWORD)
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(aboutViewModels.created).hasSize(1)
        assertThat(aboutViewModels.cleared).isEmpty()
        assertThat(
            aboutViewModels.created
                .single()
                .uiState.value.passwordConfig,
        ).isEqualTo(SettingsPasswordConfig.Unlocked)
    }

    // Logout and request login

    @Test
    fun `logout re-creates the host at request login and shows the reason once`() {
        launchDashboard()
        openSettings()
        val signedInShell = currentFragment()

        logOut(isProjectEnded = true)

        // A new shell replaces the whole stack (popUpTo the graph, inclusive), started at request login with the reason
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(navController().previousBackStackEntry).isNull()
        val loggedOutShell = currentFragment()
        assertThat(loggedOutShell).isNotSameInstanceAs(signedInShell)
        val args = DashboardFragmentArgs.fromBundle(loggedOutShell.requireArguments())
        assertThat(args.isLoggedOut).isTrue()
        assertThat(args.logoutReason).isEqualTo(projectEndingReason())
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText(projectEndingReason().title).assertIsDisplayed()
        // The signed-in entries went with the old shell: their ViewModel stores are cleared
        assertThat(clearedViewModels).containsExactly("main", "projectDetails", "dailyActivity")
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.single())

        composeTestRule.onNodeWithTag(RequestLoginTags.CLOSE_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()

        // Shown once: a rotation re-creates the entry without the reason
        checkNotNull(dashboard).recreate()
        idle()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()
    }

    @Test
    fun `logout reason dialog stays open over a rotation`() {
        launchDashboard()
        logOut(isProjectEnded = true)
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()

        checkNotNull(dashboard).recreate()
        idle()

        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
    }

    @Test
    fun `logout reason dialog stays open after process death`() {
        val first = launchDashboardForProcessDeath()
        every { authStore.signedInProjectId } returns ""
        InternalBroadcaster(context).loggedOut(true)
        idle()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()

        val second = restoreAfterProcessDeath(first)

        assertThat(second.dashboardNavController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
    }

    @Test
    fun `logout without project ending shows request login without a reason`() {
        launchDashboard()

        logOut(isProjectEnded = false)

        composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()
        assertThat(DashboardFragmentArgs.fromBundle(currentFragment().requireArguments()).logoutReason).isNull()
    }

    @Test
    fun `back at request login after a logout finishes the activity`() {
        launchDashboard()
        openSettings()
        logOut(isProjectEnded = false)
        val activity = activity()
        assertThat(navController().previousBackStackEntry).isNull()

        pressBack()

        assertThat(activity.isFinishing).isTrue()
    }

    private fun launchDashboard() {
        dashboard = ActivityScenario.launch(DashboardActivity::class.java)
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
        assertThat(currentFragment()).isInstanceOf(DashboardFragment::class.java)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
    }

    // A real activity built by Robolectric, so its saved state can be taken and restored
    private fun launchDashboardForProcessDeath(): ActivityController<DashboardActivity> {
        val first = Robolectric.buildActivity(DashboardActivity::class.java).setup()
        dashboardControllers += first
        idle()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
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

    // The logout broadcast every logout flow ends with (BaseActivity → DashboardActivity.onLogout); the user is signed out by then
    private fun logOut(isProjectEnded: Boolean) {
        every { authStore.signedInProjectId } returns ""
        InternalBroadcaster(context).loggedOut(isProjectEnded)
        idle()
    }

    private fun projectEndingReason() = LogoutReason(
        title = context.getString(IDR.string.dashboard_sync_project_ending_alert_title),
        body = context.getString(IDR.string.dashboard_sync_project_ending_message),
    )

    private fun openSettings() {
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
    }

    private fun openAbout() {
        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.dashboardFragment)
    }

    // The project has a settings password: language asks for it (the shell shows the dialog on its child FragmentManager)
    private fun askForThePassword() {
        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        onView(withText(IDR.string.dashboard_password_lock_title_default)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    private fun scrollSettings(): Float {
        composeTestRule
            .onNodeWithTag(SettingsTags.CONTENT)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, SCROLL_BY_PX) }
        idle()
        val scrolled = settingsScroll()
        assertThat(scrolled).isGreaterThan(0f)
        return scrolled
    }

    private fun settingsScroll(): Float = composeTestRule
        .onNodeWithTag(SettingsTags.CONTENT)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .value()

    private fun scrollMainCards(): Float {
        composeTestRule
            .onNodeWithTag(MainTags.CARDS)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, SCROLL_BY_PX) }
        idle()
        val scrolled = mainCardsScroll()
        assertThat(scrolled).isGreaterThan(0f)
        return scrolled
    }

    private fun mainCardsScroll(): Float = composeTestRule
        .onNodeWithTag(MainTags.CARDS)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .value()

    /** Hilt creates a new Settings ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestSettingsViewModelModule {
        @Provides
        fun settingsViewModel(): SettingsViewModel = current.settingsViewModels.create()
    }

    /** Hilt creates a new Finger selection ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestFingerSelectionViewModelModule {
        @Provides
        fun fingerSelectionViewModel(): FingerSelectionViewModel = current.fingerSelectionViewModels.create()
    }

    /** Hilt creates a new About ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestAboutViewModelModule {
        @Provides
        fun aboutViewModel(): AboutViewModel = current.aboutViewModels.create()
    }

    /** The logout sync entry reached from About (fake sync sources, as DashboardLogoutNavRoundTripTest), one per ViewModel store. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestLogoutSyncViewModelModule {
        @Provides
        fun logoutSyncViewModel(): LogoutSyncViewModel = LogoutSyncViewModel(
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
    }

    private fun navController(): NavController = checkNotNull(dashboard).dashboardNavController()

    private fun currentFragment() = checkNotNull(dashboard).currentDestinationFragment()

    private fun activity(): Activity {
        lateinit var activity: Activity
        checkNotNull(dashboard).onActivity { activity = it }
        return activity
    }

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
        val LOGIN_PARAMS = LoginParams(projectId = "projectId", userId = TokenizableString.Raw("userId"))

        // AutoResettingClickCounter's default
        const val TROUBLESHOOTING_TAPS = 5

        lateinit var current: DashboardNavRoundTripTest

        // Less than the column's smallest scroll range (Robolectric measures the re-created screen once before its final
        // layout, which would clamp a larger offset)
        const val SCROLL_BY_PX = 100f
    }
}
