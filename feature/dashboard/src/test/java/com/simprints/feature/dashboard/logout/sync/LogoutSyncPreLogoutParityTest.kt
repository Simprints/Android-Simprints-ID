package com.simprints.feature.dashboard.logout.sync

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.fragment.app.Fragment
import androidx.fragment.app.commitNow
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.base.BaseShellActions
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.compose.installViewTreeOwnersOnNewActivities
import com.simprints.feature.dashboard.host.DashboardNavHost
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineShellActions
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineTags
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineUiState
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineViewModel
import com.simprints.feature.dashboard.main.MainShellActions
import com.simprints.feature.dashboard.requestlogin.RequestLoginShellActions
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.about.AboutKey
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import com.simprints.feature.dashboard.settings.about.AboutTags
import com.simprints.feature.dashboard.settings.about.AboutUiEffect
import com.simprints.feature.dashboard.settings.about.AboutUiState
import com.simprints.feature.dashboard.settings.about.AboutViewModel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.settings.syncinfo.usecase.ObserveSyncInfoUseCase
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.eventsync.status.models.EventSyncState
import com.simprints.infra.sync.ImageSyncStatus
import com.simprints.infra.sync.OneTime
import com.simprints.infra.sync.SyncOrchestrator
import com.simprints.infra.sync.SyncStatus
import com.simprints.infra.sync.devicestate.DeviceDataState
import com.simprints.infra.sync.devicestate.DeviceStateDataTracker
import com.simprints.testtools.hilt.HiltTestActivity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import com.google.android.material.R as MR

/**
 * PR-5 stop condition (handoff section 14: "auto-logout or pre-logout gating differs from legacy", PC-37, PC-39, CP-L4), run
 * unguarded with the flag off and on. Both use the real [SyncInfoViewModel] with fake sync sources:
 * - flag off (legacy layout): a real NavHostFragment on the legacy dashboard graph, started at `logout_navigation` or About; the
 *   panel is a nested SyncInfoFragment of `LogoutSyncFragment`;
 * - flag on (Compose): the dashboard's Navigation 3 host (`DashboardNavHost`, the content of the `DashboardFragment` shell) started
 *   at the logout entry or at About; the panel's ViewModel is the logout entry's own (`hiltViewModel()` in the entry).
 *
 * - Pre-logout gating (PC-39): the sync info is only ever observed in pre-logout mode, and the initial sync is an up-sync
 *   (`Events.restart(isDownSyncAllowed = false)`), never a down-sync.
 * - Auto-logout (PC-37): exactly one `Logout.start()` 3 s after the device is ready to log out, none before; also while the
 *   Decline screen is on top (CP-L4, lower bound: the ViewModel lives as long as the logout destination / entry is on the back
 *   stack). Flag off, Decline is opened two ways: by the XML action (the logout view is destroyed) and by the "log out without
 *   sync" button, which is what a user does; flag on, both are the button, which pushes the Decline entry over the logout entry
 *   (its sync panel is no longer composed, its ViewModel store stays).
 * - Upper bound: leaving the logout screen (back to About) clears that ViewModel and no auto-logout follows, in both variants
 *   (legacy: the nested Fragment's ViewModel; Compose: the logout entry's, not an Activity-scoped one), also when it is left from
 *   the Decline screen with back.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class LogoutSyncPreLogoutParityTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    // Manages Dispatchers.Main and the Compose clocks the same way in both modes
    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    // Fake sync sources: event sync running, nothing uploaded yet
    private val syncStatus = MutableStateFlow(syncStatus(isEventSyncCompleted = false))
    private val deviceDataState = MutableStateFlow(deviceDataState(hasDataToUpload = true))
    private val observedModes = mutableListOf<Boolean>()
    private val syncOrchestrator = mockk<SyncOrchestrator>(relaxed = true) {
        every { observeSyncState() } returns syncStatus
        every { execute(any<OneTime>()) } returns Job().apply { complete() }
    }
    private val deviceStateDataTracker = mockk<DeviceStateDataTracker>(relaxed = true) {
        every { observeDeviceDataState() } returns deviceDataState
    }
    private val observeSyncInfo = mockk<ObserveSyncInfoUseCase> {
        every { this@mockk.invoke(any()) } answers {
            observedModes += firstArg<Boolean>()
            flowOf(SyncInfo())
        }
    }

    // The ViewModel's IO work (sync info stream, auto-logout debounce) runs here, on a clock the test moves
    private val ioScheduler = TestCoroutineScheduler()

    // Every SyncInfoViewModel Hilt creates for this test (TestSyncInfoViewModelModule), in creation order
    private val createdSyncInfoViewModels = mutableListOf<SyncInfoViewModel>()

    init {
        current = this
    }

    @BindValue
    @JvmField
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val aboutViewModel = mockk<AboutViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val logoutSyncDeclineViewModel = mockk<LogoutSyncDeclineViewModel>(relaxed = true)

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<HiltTestActivity>? = null
    private var viewTreeOwners: AutoCloseable? = null

    // Flag off: the logout destination's Fragment (LogoutSyncFragment)
    private lateinit var logoutFragment: Fragment

    // Flag on: the About entry's effects, to open the logout entry as About does
    private lateinit var aboutStubs: MviStubs<AboutUiState, AboutUiEffect>

    @Before
    fun setUp() {
        hiltRule.inject()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        // The panel shows indeterminate spinners while its counters are blank (see disableAnimations)
        context.disableAnimations()
        // The Compose host needs the owners DashboardActivity installs (see installViewTreeOwnersOnNewActivities)
        viewTreeOwners = (context as Application).installViewTreeOwnersOnNewActivities()
        logoutSyncViewModel.stubMvi(LogoutSyncUiState(isLogoutWithoutSyncVisible = true))
        logoutSyncDeclineViewModel.stubMvi(LogoutSyncDeclineUiState())
        aboutStubs = aboutViewModel.stubMvi(AboutUiState())
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        viewTreeOwners?.close()
    }

    // PC-39
    @Test
    fun `logout screen runs the sync info in pre-logout mode only, with an up-sync`() {
        launch()

        assertThat(observedModes).isNotEmpty()
        assertThat(observedModes.distinct()).containsExactly(true)
        verify(exactly = 1) { syncOrchestrator.execute(OneTime.Events.restart(isDownSyncAllowed = false)) }
        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Events.restart(isDownSyncAllowed = true)) }
        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Logout.start()) }
        assertLogoutView(shown = true)
        assertOneSyncInfoViewModel()
    }

    // PC-37
    @Test
    fun `logout screen logs out once 3 s after the device is ready`() {
        launch()

        becomeReadyToLogOut()
        advanceIo(byMillis = 2_900)
        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Logout.start()) }

        advanceIo(byMillis = 200)
        verify(exactly = 1) { syncOrchestrator.execute(OneTime.Logout.start()) }

        advanceIo(byMillis = 10_000)
        verify(exactly = 1) { syncOrchestrator.execute(OneTime.Logout.start()) }
        assertOneSyncInfoViewModel()
    }

    // CP-L4: the Decline screen replaces the logout screen's view; the pre-logout sync and its auto-logout keep running
    @Test
    fun `auto-logout keeps running while the decline screen is on top`() {
        launch()

        openDeclineWithoutTheButton()
        assertLogoutView(shown = false)

        becomeReadyToLogOut()
        advanceIo(byMillis = 2_900)
        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Logout.start()) }
        advanceIo(byMillis = 200)

        verify(exactly = 1) { syncOrchestrator.execute(OneTime.Logout.start()) }
        assertThat(observedModes.distinct()).containsExactly(true)
        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Events.restart(isDownSyncAllowed = true)) }
        assertOneSyncInfoViewModel()
    }

    // PC-37 / CP-L4 upper bound: leaving the logout screen ends the pre-logout sync. Legacy: the nested Fragment and its ViewModel
    // go with the logout destination; Compose: the shell's ViewModel does too (an Activity-scoped one would keep logging out).
    @Test
    fun `leaving the logout screen clears its sync info and stops the auto-logout`() {
        launch(fromAbout = true)
        assertOneSyncInfoViewModel()
        var isCleared = false
        createdSyncInfoViewModels.single().addCloseable { isCleared = true }

        leaveTheLogoutScreen()
        assertAboutShown()
        becomeReadyToLogOut()
        advanceIo(byMillis = 10_000)

        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Logout.start()) }
        assertThat(isCleared).isTrue()
        assertOneSyncInfoViewModel()
    }

    // CP-L4 lower bound through the button (PR-6): flag off the XML Decline destination replaces the logout view; flag on the
    // Decline entry covers the logout entry inside the same view. Either way the pre-logout sync keeps running and logs out once.
    @Test
    fun `auto-logout keeps running while the decline screen opened by its button is on top`() {
        launch()

        openDeclineByItsButton()
        becomeReadyToLogOut()
        advanceIo(byMillis = 2_900)
        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Logout.start()) }
        advanceIo(byMillis = 200)

        verify(exactly = 1) { syncOrchestrator.execute(OneTime.Logout.start()) }
        assertThat(observedModes.distinct()).containsExactly(true)
        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Events.restart(isDownSyncAllowed = true)) }
        assertOneSyncInfoViewModel()
        assertDeclineShown()
    }

    // Upper bound from Decline: back pops Decline, back again leaves the logout screen; the pre-logout sync ends with it
    @Test
    fun `leaving the logout screen from the decline screen clears its sync info and stops the auto-logout`() {
        launch(fromAbout = true)
        var isCleared = false
        createdSyncInfoViewModels.single().addCloseable { isCleared = true }
        openDeclineByItsButton()

        pressBack()
        assertLogoutView(shown = true)
        assertThat(isCleared).isFalse()
        pressBack()
        assertAboutShown()
        becomeReadyToLogOut()
        advanceIo(byMillis = 10_000)

        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Logout.start()) }
        assertThat(isCleared).isTrue()
        assertOneSyncInfoViewModel()
    }

    // A device that is never ready (data still pending) is never logged out, on the logout screen or behind Decline
    @Test
    fun `no auto-logout while data is pending`() {
        launch()
        syncStatus.value = syncStatus(isEventSyncCompleted = true)
        advanceIo(byMillis = 10_000)

        openDeclineWithoutTheButton()
        advanceIo(byMillis = 10_000)

        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Logout.start()) }
    }

    // Starts on the logout screen; with [fromAbout] on About, then opens the logout screen as About does
    private fun launch(fromAbout: Boolean = false) {
        if (BuildConfig.COMPOSE_UI_ENABLED) launchComposeHost(fromAbout) else launchLegacyNavHost(fromAbout)
    }

    private fun launchLegacyNavHost(fromAbout: Boolean) {
        val intent = Intent
            .makeMainActivity(ComponentName(context, HiltTestActivity::class.java))
            .putExtra(
                "androidx.fragment.app.testing.FragmentScenario.EmptyFragmentActivity.THEME_EXTRAS_BUNDLE_KEY",
                MR.style.Theme_MaterialComponents,
            )
        scenario = ActivityScenario.launch<HiltTestActivity>(intent).onActivity { activity ->
            val navHost = if (fromAbout) AboutGraphNavHostFragment() else LogoutGraphNavHostFragment()
            activity.supportFragmentManager.commitNow {
                add(android.R.id.content, navHost, NAV_HOST_TAG)
                setPrimaryNavigationFragment(navHost)
            }
        }
        advanceIo(byMillis = 0)
        if (fromAbout) {
            navController().navigate(R.id.action_aboutFragment_to_logout_navigation)
            advanceIo(byMillis = 0)
        }
        assertThat(navController().currentDestination?.id).isEqualTo(R.id.logOutSyncFragment)
        logoutFragment = checkNotNull(navHost().childFragmentManager.primaryNavigationFragment as? LogoutSyncFragment)
    }

    // The dashboard's Navigation 3 host, as the DashboardFragment shell shows it, started at the logout entry or at About. The shell's
    // navigation out of the host (XML graphs, dialogs, intents) is not part of this test: its actions do nothing.
    private fun launchComposeHost(fromAbout: Boolean) {
        val startKey = if (fromAbout) AboutKey else LogoutSyncKey
        scenario = ActivityScenario.launch(HiltTestActivity::class.java).onActivity { activity ->
            activity.setContent {
                SimComposeRoot {
                    DashboardNavHost(
                        startKey = startKey,
                        base = BaseShellActions(isSignedIn = { true }),
                        requestLogin = RequestLoginShellActions(
                            deviceId = "deviceId",
                            packageVersionName = "version",
                            isSignedIn = { true },
                            onOpenTroubleshooting = {},
                        ),
                        main = MainShellActions(onPrivacyNotice = {}),
                        settings = SettingsShellActions(
                            onShowPasswordDialog = { _, _ -> },
                            onConfigUpdated = {},
                            onRelaunchApp = {},
                            passwordUnlocks = emptyFlow(),
                        ),
                        about = AboutShellActions(
                            packageVersionName = "version",
                            deviceId = "deviceId",
                            onShowPasswordDialog = { _, _ -> },
                            onNavigateToTroubleshooting = {},
                            onCopyDeviceId = {},
                            passwordUnlocks = emptyFlow(),
                        ),
                        syncInfo = SyncInfoShellActions(
                            onNavigateToLogin = {},
                            onSelectModules = {},
                            onOpenAppDetailsSettings = {},
                            onOpenWirelessSettings = {},
                            results = emptyFlow(),
                        ),
                        logoutSyncDecline = LogoutSyncDeclineShellActions(onShowPasswordDialog = {}, passwordUnlocks = emptyFlow()),
                    )
                }
            }
        }
        advanceIo(byMillis = 0)
        if (fromAbout) {
            assertAboutShown()
            // As About does after the confirmed logout (AboutScreen: NavigateToLogoutSync pushes the logout entry)
            aboutStubs.effects.trySend(AboutUiEffect.NavigateToLogoutSync)
            advanceIo(byMillis = 0)
        }
        assertLogoutView(shown = true)
    }

    // Flag off: the XML action to Decline (the logout view is destroyed). Flag on there is no such action: the button, the only
    // way to the Decline entry.
    private fun openDeclineWithoutTheButton() {
        if (BuildConfig.COMPOSE_UI_ENABLED) {
            openDeclineByItsButton()
        } else {
            navController().navigate(R.id.action_logoutSyncFragment_to_logoutSyncDeclineFragment)
            idle()
            assertThat(navController().currentDestination?.id).isEqualTo(R.id.logOutSyncDeclineFragment)
        }
    }

    // Back to About: flag off the XML pop of `logout_navigation`, flag on the logout entry's toolbar up, which pops the entry
    private fun leaveTheLogoutScreen() {
        if (BuildConfig.COMPOSE_UI_ENABLED) {
            composeTestRule.onNodeWithTag(LogoutSyncTags.UP_BUTTON).performClick()
            advanceIo(byMillis = 0)
        } else {
            navController().popBackStack()
            idle()
        }
    }

    private fun assertAboutShown() {
        if (BuildConfig.COMPOSE_UI_ENABLED) {
            composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
            composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        } else {
            assertThat(navController().currentDestination?.id).isEqualTo(R.id.aboutFragment)
        }
    }

    // What the user does: tap "log out without sync" (legacy button / Compose button), then wait for the screen to settle
    private fun openDeclineByItsButton() {
        if (BuildConfig.COMPOSE_UI_ENABLED) {
            composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).performClick()
        } else {
            onView(withId(R.id.logoutWithoutSyncButton)).perform(click())
        }
        advanceIo(byMillis = 0)
        assertDeclineShown()
    }

    // Flag off: the XML Decline destination, the logout view destroyed. Flag on: the Decline entry over the logout entry, whose
    // sync panel is no longer composed.
    private fun assertDeclineShown() {
        if (BuildConfig.COMPOSE_UI_ENABLED) {
            composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
            composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
            composeTestRule.onNodeWithTag(LogoutSyncTags.SYNC_CARD).assertDoesNotExist()
        } else {
            assertThat(navController().currentDestination?.id).isEqualTo(R.id.logOutSyncDeclineFragment)
            assertLogoutView(shown = false)
        }
    }

    private fun pressBack() {
        checkNotNull(scenario).onActivity { it.onBackPressedDispatcher.onBackPressed() }
        advanceIo(byMillis = 0)
    }

    private fun becomeReadyToLogOut() {
        syncStatus.value = syncStatus(isEventSyncCompleted = true)
        deviceDataState.value = deviceDataState(hasDataToUpload = false)
    }

    // Moves the IO clock and lets the main thread and the Compose test dispatcher catch up, both ways round
    private fun advanceIo(byMillis: Long) {
        idle()
        ioScheduler.advanceTimeBy(byMillis)
        repeat(3) {
            ioScheduler.runCurrent()
            idle()
        }
    }

    private fun navHost(): NavHostFragment {
        lateinit var navHost: NavHostFragment
        checkNotNull(scenario).onActivity { navHost = it.supportFragmentManager.findFragmentByTag(NAV_HOST_TAG) as NavHostFragment }
        return navHost
    }

    private fun navController(): NavController = navHost().navController

    private fun assertLogoutView(shown: Boolean) {
        if (BuildConfig.COMPOSE_UI_ENABLED) {
            // The logout entry on top, with its sync panel, or covered (by Decline) and not composed
            if (shown) {
                composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
                composeTestRule.onNodeWithTag(LogoutSyncTags.SYNC_CARD).assertExists()
            } else {
                composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
            }
            return
        }
        val expectedDestination = if (shown) R.id.logOutSyncFragment else R.id.logOutSyncDeclineFragment
        assertThat(navController().currentDestination?.id).isEqualTo(expectedDestination)
        // The same Fragment instance throughout: replaced by Decline, it stays on the back stack (created, without a view)
        val fragment = logoutFragment
        assertThat(fragment.isRemoving || fragment.isDetached || fragment.isAdded).isTrue()
        assertThat(fragment.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.CREATED)).isTrue()
        assertThat(fragment.view != null).isEqualTo(shown)
        if (shown) {
            // The nested SyncInfoFragment
            assertThat(fragment.childFragmentManager.fragments).isNotEmpty()
        }
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    private fun syncStatus(isEventSyncCompleted: Boolean) = SyncStatus(
        eventSyncState = mockk<EventSyncState>(relaxed = true) {
            every { isUninitialized() } returns false
            every { isSyncCompleted() } returns isEventSyncCompleted
            every { isSyncRunning() } returns !isEventSyncCompleted
            every { isSyncInProgress() } returns !isEventSyncCompleted
            every { lastSyncTime } returns null
        },
        imageSyncStatus = ImageSyncStatus(isSyncing = false, progress = null, lastUpdateTimeMillis = null),
    )

    private fun deviceDataState(hasDataToUpload: Boolean) = mockk<DeviceDataState>(relaxed = true) {
        every { this@mockk.hasDataToUpload } returns hasDataToUpload
    }

    // A real ViewModel with the fake sources above, as Hilt would build it
    private fun newSyncInfoViewModel() = SyncInfoViewModel(
        configRepository = mockk(relaxed = true),
        authStore = mockk(relaxed = true),
        recentUserActivityManager = mockk(relaxed = true),
        timeHelper = mockk(relaxed = true),
        observeSyncInfo = observeSyncInfo,
        syncOrchestrator = syncOrchestrator,
        deviceStateDataTracker = deviceStateDataTracker,
        ioDispatcher = StandardTestDispatcher(ioScheduler),
    ).also { createdSyncInfoViewModels += it }

    // One sync info ViewModel for the logout destination in both variants (the nested Fragment's / the entry's), attached in
    // pre-logout mode: the panel renders the same instance whose pre-logout sync and auto-logout run
    private fun assertOneSyncInfoViewModel() {
        assertThat(createdSyncInfoViewModels).hasSize(1)
    }

    /**
     * Hilt creates a new SyncInfoViewModel for every ViewModel store that asks for one, as in the app (a `@BindValue` would hand
     * the same instance to every store, so a panel with its own ViewModel would look attached).
     */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestSyncInfoViewModelModule {
        @Provides
        fun syncInfoViewModel(): SyncInfoViewModel = current.newSyncInfoViewModel()
    }

    private companion object {
        const val NAV_HOST_TAG = "logoutNavHost"

        lateinit var current: LogoutSyncPreLogoutParityTest
    }
}

/** NavHostFragment on the legacy dashboard graph, started at `logout_navigation` (the logout screen, as reached from About). */
internal class LogoutGraphNavHostFragment : NavHostFragment() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        navController.graph = navController.navInflater.inflate(R.navigation.graph_dashboard).apply {
            setStartDestination(R.id.logout_navigation)
        }
    }
}

/** NavHostFragment on the legacy dashboard graph, started at About (the logout screen's only entry point). */
internal class AboutGraphNavHostFragment : NavHostFragment() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        navController.graph = navController.navInflater.inflate(R.navigation.graph_dashboard).apply {
            setStartDestination(R.id.aboutFragment)
        }
    }
}
