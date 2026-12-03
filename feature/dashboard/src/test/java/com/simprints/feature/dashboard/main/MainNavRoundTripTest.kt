package com.simprints.feature.dashboard.main

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.findNavController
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
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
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
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionRecords
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.applyDashboardAppTheme
import com.simprints.feature.dashboard.tools.enterSettingsPassword
import com.simprints.feature.dashboard.tools.stubMvi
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
import com.simprints.infra.resources.R as IDR

/**
 * BR-5 / BR-6 / BR-7 (handoff sections 7.5, 7.6, 13.2, PR-4 stop conditions and PR-7 obligations), flag on, in the real
 * [DashboardActivity] (a TestNavHostController does not destroy and re-create the shell's view):
 *
 * - The Main host's start entry: an XML round trip out of `mainFragment` and a rotation keep the `MainKey` entry's saved state (its
 *   scroll position) and its `hiltViewModel()` ViewModels (`MainViewModel` and both card ViewModels are not cleared); after process
 *   death the entry's saved state is restored; back at Main is not consumed by Navigation 3 and finishes the Activity (CP-M7).
 *   DashboardActivity installs its own view tree owners (no test helper for it).
 * - The Settings entry (PR-7; it replaces PR-4's test-only host): Main → Settings (Navigation 3) → standalone sync info (XML) → back
 *   shows Settings with its scroll position and the same `SettingsViewModel`; a rotation and process death keep Settings on top (H2:
 *   the back stack is saved, a rebuilt `remember { NavBackStack(MainKey) }` would come back on Main); back with Settings on top pops
 *   Settings, not `mainFragment`, also after stop/start and after a rotation (the Navigation 3 back callback keeps its priority over
 *   the NavHostFragment's), and popping clears its ViewModel; BR-7: an unlock in the language password dialog, restored after a
 *   rotation or process death, opens the language dialog in the Settings entry's ViewModel of that moment.
 * - The Finger selection entry (PR-8): Main → Settings → Finger selection (all Navigation 3) → rotation keeps Finger selection on top
 *   with the same ViewModel → back pops it to Settings (its ViewModel cleared) → back pops Settings to Main; the XML destination
 *   stays `mainFragment` throughout. Process death and stop/start back priority are the shared host mechanics covered by the
 *   Settings tests above (expedited PR-8 profile).
 * - The About entry (PR-9): Main → Settings → About (all Navigation 3) → rotation keeps About on top with the same ViewModel → the
 *   confirmed logout with pending data opens the logout sync screen (XML `logout_navigation`) → back pops the logout graph and shows
 *   About again with the same ViewModel → back pops About to Settings (its ViewModel cleared) → back pops Settings to Main. BR-7: a
 *   `logout` unlock in the password dialog restored after a rotation reaches the retained About ViewModel, which opens the logout
 *   sync screen. Process death and stop/start back priority are the shared host mechanics covered by the Settings tests above
 *   (expedited PR-9 profile).
 *
 * The Settings, Finger selection, About and Logout sync ViewModels are real, one per ViewModel store (TestSettingsViewModelModule
 * and its siblings, PR-5 test rule), so the test sees which instance each entry gets.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = "w851dp-h393dp-land")
class MainNavRoundTripTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @BindValue
    @JvmField
    val showStorageAlertIfNecessary = mockk<ShowStorageAlertIfNecessaryUseCase>(relaxed = true)

    @BindValue
    @JvmField
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)

    // Real ViewModels (with mocked collaborators), so the test can see whether the entry's ViewModel store clears them
    private val configRepository = mockk<ConfigRepository>(relaxed = true) {
        coEvery { getProject() } returns null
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
        shadowOf(context as Application).grantPermissions("${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        every { authStore.signedInProjectId } returns "projectId"
        // A sync card taller than the landscape viewport, so the main column scrolls
        syncInfoViewModel.stubMvi(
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

    // Main host (real MainFragment, real graph)

    @Test
    fun `main entry keeps its state and ViewModels over an XML round trip`() {
        launchDashboard()
        val mainFragment = currentFragment()
        val firstView = mainFragment.requireView()
        val scrolled = scrollMainCards()

        // Main → standalone sync info (XML) destroys the shell's view; back re-creates it
        navController().navigate(R.id.syncInfoFragment)
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.syncInfoFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        assertThat(currentFragment()).isSameInstanceAs(mainFragment)
        assertThat(mainFragment.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(mainCardsScroll()).isEqualTo(scrolled)
        assertThat(clearedViewModels).isEmpty()
        // The shell attaches its sync info again for the new view, as the nested SyncInfoFragment did (the ViewModel mock is
        // shared: main, standalone sync info, main again)
        verify(exactly = 3) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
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

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
        assertThat(mainCardsScroll()).isEqualTo(scrolled)
        assertThat(clearedViewModels).isEmpty()
    }

    // Section 7.6 (c): after process death DashboardActivity restores the Main shell's view state, so the MainKey entry's saved
    // state comes back (scroll position, open overflow menu); the ViewModels are new in a real process
    @Test
    fun `main entry restores its saved state after process death`() {
        val first = Robolectric.buildActivity(DashboardActivity::class.java).setup()
        dashboardControllers += first
        idle()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        val scrolled = scrollMainCards()
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
        val saved = Bundle().also { first.saveInstanceState(it) }.parcelled()
        first.pause().stop().destroy()
        dashboardControllers -= first
        idle()

        dashboardControllers += Robolectric.buildActivity(DashboardActivity::class.java).setup(saved)
        idle()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
        assertThat(mainCardsScroll()).isEqualTo(scrolled)
    }

    @Test
    fun `back at main is not consumed by the Navigation 3 host and finishes the activity`() {
        launchDashboard()
        lateinit var activity: Activity
        checkNotNull(dashboard).onActivity { activity = it }
        // Main is the root of the graph (popUpTo inclusive), so only the Activity's default handling is left
        assertThat(navController().previousBackStackEntry).isNull()

        pressBack()

        assertThat(activity.isFinishing).isTrue()
    }

    // Settings entry (PR-7)

    // PR-4 follow-up: Main → Settings (Navigation 3) → standalone sync info (XML) → back shows Settings with the same ViewModel
    @Test
    fun `settings entry keeps back stack, state and ViewModel over an XML round trip`() {
        launchDashboard()
        openSettings()
        val mainFragment = currentFragment()
        val firstView = mainFragment.requireView()
        val scrolled = scrollSettings()
        val settingsViewModel = settingsViewModels.created.single()

        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.syncInfoFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        assertThat(currentFragment()).isSameInstanceAs(mainFragment)
        assertThat(mainFragment.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsScroll()).isEqualTo(scrolled)
        assertThat(settingsViewModels.created).containsExactly(settingsViewModel)
        assertThat(settingsViewModels.cleared).isEmpty()
        assertThat(clearedViewModels).isEmpty()
    }

    // H2 (PR-4 obligation): the back stack is saved with the shell's view, so a pushed Settings survives a rotation...
    @Test
    fun `settings entry stays on top over a rotation`() {
        launchDashboard()
        openSettings()
        val scrolled = scrollSettings()
        val settingsViewModel = settingsViewModels.created.single()

        checkNotNull(dashboard).recreate()
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsScroll()).isEqualTo(scrolled)
        // Same entry, same ViewModel (its store survives the configuration change)
        assertThat(settingsViewModels.created).containsExactly(settingsViewModel)
        assertThat(settingsViewModels.cleared).isEmpty()
    }

    // ...and process death (a rebuilt `remember { NavBackStack(MainKey) }` would come back on Main)
    @Test
    fun `settings entry stays on top after process death`() {
        val first = launchDashboardForProcessDeath()
        openSettings()
        val scrolled = scrollSettings()
        val saved = Bundle().also { first.saveInstanceState(it) }.parcelled()
        first.pause().stop().destroy()
        dashboardControllers -= first
        idle()

        val second = Robolectric.buildActivity(DashboardActivity::class.java).setup(saved)
        dashboardControllers += second
        idle()

        assertThat(second.navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsScroll()).isEqualTo(scrolled)
        // A new process has new ViewModels: the old Settings ViewModel went with its activity
        assertThat(settingsViewModels.created).hasSize(2)
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.first())
        second.get().onBackPressedDispatcher.onBackPressed()
        idle()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(second.navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
    }

    // Section 7.5 (PR-4 obligation): stop/start re-adds the NavHostFragment's back callback; the Navigation 3 callback must still
    // win while Settings is on top
    @Test
    fun `back with settings on top pops settings, also after stop and start`() {
        launchDashboard()
        openSettings()
        lateinit var activity: Activity
        checkNotNull(dashboard).onActivity { activity = it }

        checkNotNull(dashboard).moveToState(Lifecycle.State.CREATED)
        checkNotNull(dashboard).moveToState(Lifecycle.State.RESUMED)
        idle()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        pressBack()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.single())
        assertThat(activity.isFinishing).isFalse()

        // At the start entry back falls through again: Main is the graph root, the Activity finishes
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

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        lateinit var activity: Activity
        checkNotNull(dashboard).onActivity { activity = it }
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
        val saved = Bundle().also { first.saveInstanceState(it) }.parcelled()
        first.pause().stop().destroy()
        dashboardControllers -= first
        idle()

        val second = Robolectric.buildActivity(DashboardActivity::class.java).setup(saved)
        dashboardControllers += second
        idle()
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

    // Finger selection entry (PR-8)

    @Test
    fun `finger selection entry stays on top over a rotation and back returns to settings, then to main`() {
        launchDashboard()
        openSettings()
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader("SimMatcher")).assertIsDisplayed()
        val fingerSelectionViewModel = fingerSelectionViewModels.created.single()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)

        checkNotNull(dashboard).recreate()
        idle()

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader("SimMatcher")).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        // Same entry, same ViewModel (its store survives the configuration change); the re-created screen loads again (CP-F4)
        assertThat(fingerSelectionViewModels.created).containsExactly(fingerSelectionViewModel)
        assertThat(fingerSelectionViewModels.cleared).isEmpty()
        assertThat(fingerSelectionViewModels.loads).isEqualTo(2)

        pressBack()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertDoesNotExist()
        assertThat(fingerSelectionViewModels.cleared).containsExactly(fingerSelectionViewModel)
        assertThat(settingsViewModels.cleared).isEmpty()

        pressBack()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.single())
        lateinit var activity: Activity
        checkNotNull(dashboard).onActivity { activity = it }
        assertThat(activity.isFinishing).isFalse()
        assertThat(clearedViewModels).isEmpty()
    }

    // About entry (PR-9)

    @Test
    fun `about entry stays on top over a rotation, round trips to the logout sync and back returns to settings, then to main`() {
        launchDashboard()
        openSettings()
        openAbout()
        val aboutViewModel = aboutViewModels.created.single()

        checkNotNull(dashboard).recreate()
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(aboutViewModels.created).containsExactly(aboutViewModel)
        assertThat(aboutViewModels.cleared).isEmpty()

        // Log out (no password, pending data): the confirmation, then the logout sync screen (XML, `logout_navigation`)
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        composeTestRule.onNodeWithTag(AboutTags.DIALOG_LOG_OUT_BUTTON).performSemanticsAction(SemanticsActions.OnClick)
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.logOutSyncFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()

        // Back at the logout start entry pops the logout graph: the Main shell's view is re-created with About still on top
        pressBack()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(aboutViewModels.created).containsExactly(aboutViewModel)
        assertThat(aboutViewModels.cleared).isEmpty()
        assertThat(aboutViewModels.logouts).isEqualTo(0)

        pressBack()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()
        assertThat(aboutViewModels.cleared).containsExactly(aboutViewModel)
        assertThat(settingsViewModels.cleared).isEmpty()

        pressBack()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(settingsViewModels.cleared).containsExactly(settingsViewModels.created.single())
        lateinit var activity: Activity
        checkNotNull(dashboard).onActivity { activity = it }
        assertThat(activity.isFinishing).isFalse()
        assertThat(clearedViewModels).isEmpty()
    }

    // BR-7: the password dialog is restored on the re-created shell's child FragmentManager; its `logout` unlock reaches the
    // re-created shell's bridge and the About entry, whose (retained) ViewModel opens the logout sync screen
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

        assertThat(navController().currentDestination?.id).isEqualTo(R.id.logOutSyncFragment)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(aboutViewModels.created).hasSize(1)
        assertThat(aboutViewModels.cleared).isEmpty()
        assertThat(
            aboutViewModels.created
                .single()
                .uiState.value.passwordConfig,
        ).isEqualTo(SettingsPasswordConfig.Unlocked)
    }

    private fun launchDashboard() {
        dashboard = ActivityScenario.launch(DashboardActivity::class.java)
        idle()
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
    }

    // As the process death test above: a real activity built by Robolectric, so its saved state can be taken and restored
    private fun launchDashboardForProcessDeath(): ActivityController<DashboardActivity> {
        val first = Robolectric.buildActivity(DashboardActivity::class.java).setup()
        dashboardControllers += first
        idle()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        return first
    }

    private fun ActivityController<DashboardActivity>.navController(): NavController = get().findNavController(R.id.nav_host_fragment)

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
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.mainFragment)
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

    /** The logout sync screen reached from About (fake sync sources, as LogoutNavRoundTripTest), one per ViewModel store. */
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

    private fun navController(): NavController {
        lateinit var navController: NavController
        checkNotNull(dashboard).onActivity { navController = it.findNavController(R.id.nav_host_fragment) }
        return navController
    }

    private fun currentFragment(): Fragment {
        lateinit var fragment: Fragment
        checkNotNull(dashboard).onActivity {
            fragment = checkNotNull(
                it.supportFragmentManager
                    .findFragmentById(R.id.nav_host_fragment)
                    ?.childFragmentManager
                    ?.primaryNavigationFragment,
            )
        }
        return fragment
    }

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

    private fun pressBack() {
        checkNotNull(dashboard).onActivity { it.onBackPressedDispatcher.onBackPressed() }
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    // Process death writes the saved state to a parcel; do the same, so only parcelable state comes back.
    private fun Bundle.parcelled(): Bundle {
        val parcel = Parcel.obtain()
        try {
            writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            return checkNotNull(Bundle.CREATOR.createFromParcel(parcel)).also { it.classLoader = javaClass.classLoader }
        } finally {
            parcel.recycle()
        }
    }

    private companion object {
        const val PASSWORD = "1234"

        lateinit var current: MainNavRoundTripTest

        // Less than the column's smallest scroll range (Robolectric measures the re-created screen once before its final
        // layout, which would clamp a larger offset)
        const val SCROLL_BY_PX = 100f
    }
}
