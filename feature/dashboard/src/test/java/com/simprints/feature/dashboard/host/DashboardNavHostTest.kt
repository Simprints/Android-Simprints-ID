package com.simprints.feature.dashboard.host

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.core.domain.tokenization.asTokenizableEncrypted
import com.simprints.feature.dashboard.base.BaseKey
import com.simprints.feature.dashboard.base.BaseTags
import com.simprints.feature.dashboard.compose.ManualLifecycleOwner
import com.simprints.feature.dashboard.logout.sync.LogoutSyncTags
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiState
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineShellActions
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineTags
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineViewModel
import com.simprints.feature.dashboard.main.MainKey
import com.simprints.feature.dashboard.main.MainShellActions
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.requestlogin.LogoutReason
import com.simprints.feature.dashboard.requestlogin.RequestLoginKey
import com.simprints.feature.dashboard.requestlogin.RequestLoginShellActions
import com.simprints.feature.dashboard.requestlogin.RequestLoginTags
import com.simprints.feature.dashboard.settings.SettingsGatedAction
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.SettingsTags
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.settings.TestSettingsViewModels
import com.simprints.feature.dashboard.settings.about.AboutGatedAction
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import com.simprints.feature.dashboard.settings.about.AboutTags
import com.simprints.feature.dashboard.settings.about.AboutViewModel
import com.simprints.feature.dashboard.settings.about.TestAboutViewModels
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionTags
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionViewModel
import com.simprints.feature.dashboard.settings.fingerselection.TestFingerSelectionViewModels
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoTags
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiEffect
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.feature.login.LoginParams
import com.simprints.feature.login.LoginResult
import com.simprints.feature.moduleselector.ModuleSelectorResult
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import com.simprints.infra.sync.OneTime
import com.simprints.infra.sync.SyncOrchestrator
import com.simprints.testtools.hilt.HiltTestActivity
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The dashboard's single Navigation 3 host (handoff sections 7.2, 7.4, 7.5, 13.1), tested at the composable level with a fake
 * per-screen shell actions that record every shell call and channels for the shell's unlock and result flows.
 *
 * - Base replaces the stack with Main or request login on resume (`isSignedIn`); request login replaces it with Main when signed in
 *   on resume, shows its logout reason once and opens troubleshooting through the shell.
 * - Main → Settings → Finger selection / About / Sync information; Main's sync card details → Sync information; About's logout →
 *   Logout sync → Decline. Up and back pop the top entry; back with one entry is not handled by the host (CP-M7).
 * - Pushes, pops and the entries' navigation to the XML graphs (shell lambdas, password dialogs) act only while their own entry is
 *   on top, as the legacy `navigateSafely`.
 * - Each entry has its own `hiltViewModel()` (BR-6), cleared when it is popped (section 7.4); the entries' effects reach the shell,
 *   and the shell's unlocks and sync info results reach the entry on top (P2-D4, CP-S16).
 * - The back stack and the entries' saved state are restored (StateRestorationTester). XML round trips, rotation and process death
 *   are covered at the Fragment level.
 *
 * The Settings, Finger selection, About and Decline ViewModels are real, and the sync info ViewModels are mocks, one per ViewModel
 * store (the nested test modules), so the test sees which instance each entry gets; a `@BindValue` would hand every ViewModel store
 * the same instance and hide a scope change (PR-5 test rule).
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class DashboardNavHostTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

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
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    private lateinit var logoutSyncMvi: MviStubs<LogoutSyncUiState, *>

    private val settingsViewModels = TestSettingsViewModels()
    private val fingerSelectionViewModels = TestFingerSelectionViewModels()
    private val aboutViewModels = TestAboutViewModels()
    private val syncInfoViewModels = TestSyncInfoViewModels()

    // The Decline ViewModels' collaborators, and every Decline ViewModel Hilt created, in creation order
    private var declinePassword: SettingsPasswordConfig = SettingsPasswordConfig.NotSet
    private val declineSyncOrchestrator = mockk<SyncOrchestrator>(relaxed = true) {
        every { execute(any<OneTime>()) } returns Job().apply { complete() }
    }
    private val declineConfigRepository = mockk<ConfigRepository> {
        coEvery { getProjectConfiguration() } answers {
            mockk<ProjectConfiguration> { every { general.settingsPassword } returns declinePassword }
        }
    }
    private val declineViewModels = mutableListOf<LogoutSyncDeclineViewModel>()
    private val clearedDeclineViewModels = mutableListOf<LogoutSyncDeclineViewModel>()

    private var signedIn = true
    private val shellCalls = mutableListOf<String>()
    private val settingsUnlocks = Channel<SettingsGatedAction>(Channel.BUFFERED)
    private val aboutUnlocks = Channel<AboutGatedAction>(Channel.BUFFERED)
    private val declineUnlocks = Channel<Unit>(Channel.BUFFERED)
    private val syncInfoResults = Channel<SyncInfoUiAction>(Channel.BUFFERED)
    private val syncInfoResultsFlow = syncInfoResults.receiveAsFlow()
    private val requestLoginActions = RequestLoginShellActions(
        deviceId = DEVICE_ID,
        packageVersionName = VERSION,
        onOpenTroubleshooting = { shellCalls += "troubleshooting" },
    )
    private val mainActions = MainShellActions(onPrivacyNotice = { shellCalls += "privacy" })
    private val settingsActions = SettingsShellActions(
        onShowPasswordDialog = { password, key -> shellCalls += "password:$password:$key" },
        onConfigUpdated = { shellCalls += "configUpdated" },
        onRelaunchApp = { shellCalls += "relaunch" },
        passwordUnlocks = settingsUnlocks.receiveAsFlow(),
    )
    private val aboutActions = AboutShellActions(
        packageVersionName = VERSION,
        deviceId = DEVICE_ID,
        onShowPasswordDialog = { password, key -> shellCalls += "password:$password:$key" },
        onNavigateToTroubleshooting = { shellCalls += "troubleshooting" },
        onCopyDeviceId = { shellCalls += "copyDeviceId" },
        passwordUnlocks = aboutUnlocks.receiveAsFlow(),
    )
    private val syncInfoActions = SyncInfoShellActions(
        onNavigateToLogin = { params -> shellCalls += "login:${params.projectId}" },
        onSelectModules = { shellCalls += "selectModules" },
        onOpenAppDetailsSettings = { shellCalls += "appDetailsSettings" },
        onOpenWirelessSettings = { shellCalls += "wirelessSettings" },
    )
    private val logoutSyncDeclineActions = LogoutSyncDeclineShellActions(
        onShowPasswordDialog = { password -> shellCalls += "declinePassword:$password" },
        passwordUnlocks = declineUnlocks.receiveAsFlow(),
    )

    init {
        current = this
    }

    @Before
    fun setUp() {
        hiltRule.inject()
        mainViewModel.stubMvi(MainUiState(isConsentRequired = true))
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState.Loaded(title = "Project", lastUser = "user"))
        dailyActivityViewModel.stubMvi(DailyActivityUiState(DailyActivityUiState.DailyActivityUi(1, 2, 3, "Today")))
        logoutSyncMvi = logoutSyncViewModel.stubMvi(LogoutSyncUiState(isLogoutWithoutSyncVisible = true))
    }

    // Base entry (legacy baseFragment)

    @Test
    fun `base entry replaces the back stack with the main screen when signed in`() {
        signedIn = true
        setHost(startKey = BaseKey)

        assertOnMain()
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertDoesNotExist()
        assertThat(shellCalls).isEmpty()
    }

    @Test
    fun `base entry replaces the back stack with request login when signed out`() {
        signedIn = false
        setHost(startKey = BaseKey)

        composeTestRule.onNodeWithTag(RequestLoginTags.MESSAGE_LABEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertDoesNotExist()
        // Request login is the only entry: back is not handled by the host
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    // The redirect waits for the resume, as the legacy BaseFragment.onResume
    @Test
    fun `base entry redirects only once it is resumed`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.STARTED)
        setHost(startKey = BaseKey, lifecycleOwner = lifecycleOwner)
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)

        assertOnMain()
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertDoesNotExist()
    }

    // Request login entry (legacy requestLoginFragment)

    @Test
    fun `request login shows the injected device ID and version`() {
        signedIn = false
        setHost(startKey = RequestLoginKey())

        composeTestRule.onNodeWithText(DEVICE_ID, substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText(VERSION, substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()
    }

    // The reason is shown once per entry: an open dialog survives a restore, a closed one does not come back
    @Test
    fun `request login shows the logout reason once`() {
        signedIn = false
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent(startKey = RequestLoginKey(LOGOUT_REASON)) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText(LOGOUT_REASON.title).assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()

        composeTestRule.onNodeWithTag(RequestLoginTags.CLOSE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(RequestLoginTags.MESSAGE_LABEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()
    }

    @Test
    fun `request login logout reason dialog closes`() {
        signedIn = false
        setHost(startKey = RequestLoginKey(LOGOUT_REASON))

        composeTestRule.onNodeWithTag(RequestLoginTags.CLOSE_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(RequestLoginTags.MESSAGE_LABEL).assertIsDisplayed()
    }

    // As the legacy RequestLoginFragment.onResume: a login made elsewhere (troubleshooting, another app) shows the main screen
    @Test
    fun `request login replaces the back stack with the main screen when signed in on resume`() {
        signedIn = false
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED)
        setHost(startKey = RequestLoginKey(), lifecycleOwner = lifecycleOwner)
        composeTestRule.onNodeWithTag(RequestLoginTags.MESSAGE_LABEL).assertIsDisplayed()

        signedIn = true
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        composeTestRule.onNodeWithTag(RequestLoginTags.MESSAGE_LABEL).assertIsDisplayed()
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)

        assertOnMain()
        composeTestRule.onNodeWithTag(RequestLoginTags.MESSAGE_LABEL).assertDoesNotExist()
    }

    @Test
    fun `ten quick taps on the request login logo open troubleshooting through the shell`() {
        signedIn = false
        setHost(startKey = RequestLoginKey())

        repeat(10) { composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).performClick() }
        composeTestRule.waitForIdle()

        assertThat(shellCalls).containsExactly("troubleshooting")
    }

    // Main entry

    @Test
    fun `main entry shows the main screen with its own sync info card`() {
        setHost()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule
            .onNode(hasTestTag(SyncInfoTags.STATUS_HEADER) and hasAnyAncestor(hasTestTag(MainTags.SYNC_CARD)))
            .assertIsDisplayed()
        composeTestRule
            .onNode(hasTestTag(SyncInfoTags.DETAILS_BUTTON) and hasAnyAncestor(hasTestTag(MainTags.SYNC_CARD)), useUnmergedTree = true)
            .assertExists()
        assertThat(syncInfoViewModels.created).hasSize(1)
        assertThat(syncInfoViewModels.actionsOf(0)).containsExactly(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false))
        assertThat(settingsViewModels.created).isEmpty()
    }

    @Test
    fun `privacy notice in the menu calls the shell's navigation`() {
        setHost()

        openMenu()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).performClick()

        assertThat(shellCalls).containsExactly("privacy")
    }

    // Section 7.5: only the start entry, so back falls through to the Fragment / Activity
    @Test
    fun `back at the main entry is not handled by the host`() {
        setHost()

        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertThat(composeTestRule.activity.isFinishing).isTrue()
    }

    // The sync card's "Details" is the host's entry (legacy action to syncInfoFragment)
    @Test
    fun `main sync card details pushes the sync info entry with its own view model`() {
        setHost()

        openSyncInfoFromMain()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(syncInfoViewModels.created).hasSize(2)
        assertThat(syncInfoViewModels.actionsOf(1)).containsExactly(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false))
        assertThat(shellCalls).isEmpty()
    }

    // Up and back pop the standalone screen back to Main, whose card keeps its ViewModel; a new visit gets a new one
    @Test
    fun `sync info up and back pop back to the main screen, which keeps its card's view model`() {
        setHost()
        openSyncInfoFromMain()

        composeTestRule.onNodeWithTag(SyncInfoTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertOnMain()

        openSyncInfoFromMain()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnMain()

        // The card's ViewModel, then one per visit of the standalone screen. The card is attached again each time Main is composed
        // again, as the legacy SyncInfoFragment did from each onCreateView; the ViewModel keeps the first mode (CP-S17).
        assertThat(syncInfoViewModels.created).hasSize(3)
        assertThat(syncInfoViewModels.actionsOf(0).toSet()).containsExactly(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false))
    }

    @Test
    fun `a double tap on the sync card details opens one sync info screen`() {
        setHost()

        clickTwiceBeforeTheNextFrame(SyncInfoTags.DETAILS_BUTTON)
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertOnMain()
        assertThat(syncInfoViewModels.created).hasSize(2)
    }

    // CP-S16: the module selection and login results reach the sync info entry on top only
    @Test
    fun `sync info results from the shell reach the view model of the sync info entry on top`() {
        val moduleSelection = SyncInfoUiAction.ModuleSelectionResultReceived(ModuleSelectorResult(isConfirmed = true))
        val login = SyncInfoUiAction.LoginResultReceived(LoginResult(isSuccess = true))
        setHost()

        syncInfoResults.trySend(moduleSelection)
        composeTestRule.waitForIdle()
        assertThat(syncInfoViewModels.resultsOf(0)).containsExactly(moduleSelection)

        openSyncInfoFromMain()
        syncInfoResults.trySend(login)
        composeTestRule.waitForIdle()
        assertThat(syncInfoViewModels.resultsOf(1)).containsExactly(login)
        assertThat(syncInfoViewModels.resultsOf(0)).containsExactly(moduleSelection)

        composeTestRule.onNodeWithTag(SyncInfoTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()
        syncInfoResults.trySend(login)
        composeTestRule.waitForIdle()
        assertThat(syncInfoViewModels.resultsOf(0)).containsExactly(moduleSelection, login).inOrder()
        assertThat(syncInfoViewModels.resultsOf(1)).containsExactly(login)
    }

    // The sync info ViewModel's NavigateToLogin effect reaches the shell's login navigation while its entry is on top
    @Test
    fun `sync info login effect of the main card reaches the shell`() {
        setHost()

        syncInfoViewModels.stubsOf(0).effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        composeTestRule.waitForIdle()

        assertThat(shellCalls).containsExactly("login:${LOGIN_PARAMS.projectId}")
    }

    // Settings entry

    // CP-M6: Settings is the host's entry, not the shell's XML navigation
    @Test
    fun `settings in the menu pushes the settings entry with its own view model`() {
        setHost()

        openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(settingsViewModels.created).hasSize(1)
        assertThat(shellCalls).isEmpty()
    }

    // CP-T9: up pops back to Main (the legacy `popBackStack()`), not through the shell
    @Test
    fun `settings toolbar up pops back to the main screen`() {
        setHost()
        openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertOnMain()
        assertThat(shellCalls).isEmpty()
    }

    // Section 7.5: with Settings on top the host handles back (an enabled callback), and pops only Settings
    @Test
    fun `back with settings on top pops the settings entry`() {
        setHost()
        openSettings()
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()

        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertOnMain()
        assertThat(composeTestRule.activity.isFinishing).isFalse()
    }

    // As the legacy navigateSafely: a second tap before the screen changed pushes nothing more
    @Test
    fun `a double tap on settings in the menu opens one settings screen`() {
        setHost()
        openMenu()

        clickTwiceBeforeTheNextFrame(MainTags.SETTINGS_BUTTON)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertOnMain()
        assertThat(settingsViewModels.created).hasSize(1)
    }

    // A second tap on the leaving Settings screen pops nothing more (Main stays: an empty back stack would crash)
    @Test
    fun `a double tap on settings up pops only the settings entry`() {
        setHost()
        openSettings()

        clickTwiceBeforeTheNextFrame(SettingsTags.UP_BUTTON)

        assertOnMain()
    }

    // Section 7.4: the Settings ViewModel lives as long as its entry; a new visit gets a new one
    @Test
    fun `popping the settings entry clears its view model and a new visit gets a new one`() {
        setHost()
        openSettings()
        val first = settingsViewModels.created.single()

        composeTestRule.onNodeWithTag(SettingsTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertThat(settingsViewModels.cleared).containsExactly(first)

        openSettings()
        assertThat(settingsViewModels.created).hasSize(2)
        assertThat(settingsViewModels.created.last()).isNotSameInstanceAs(first)
        assertThat(settingsViewModels.cleared).containsExactly(first)
    }

    // CP-T8: sync information is the host's entry, the standalone sync info screen with its own view model
    @Test
    fun `settings row for sync information pushes the sync info entry`() {
        setHost()
        openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(syncInfoViewModels.created).hasSize(2)
        assertThat(syncInfoViewModels.actionsOf(1)).containsExactly(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false))
        assertThat(shellCalls).isEmpty()
    }

    @Test
    fun `sync info opened from settings pops back to settings`() {
        setHost()
        openSettings()
        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SyncInfoTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertOnSettings()
        assertThat(settingsViewModels.cleared).isEmpty()
    }

    // A tap on a row of the leaving Settings screen navigates nowhere (nothing pushed onto Main, no shell call), as the legacy
    // navigateSafely from a destination that is no longer current
    @Test
    fun `a settings row tapped while the settings screen is leaving does not navigate`() {
        setHost()
        openSettings()
        val up = clickAction(SettingsTags.UP_BUTTON)
        val rows = listOf(SettingsTags.FINGER_SELECTION_BUTTON, SettingsTags.SYNC_INFO_BUTTON, SettingsTags.ABOUT_BUTTON).map(::clickAction)

        composeTestRule.runOnUiThread {
            up()
            rows.forEach { it() }
        }
        composeTestRule.waitForIdle()

        assertOnMain()
        assertThat(shellCalls).isEmpty()
        assertThat(syncInfoViewModels.created).hasSize(1)
    }

    // CP-T5: with a password, the Settings ViewModel's effect reaches the shell's password dialog call with the language key
    @Test
    fun `language with a password asks the shell for the password dialog with the language key`() {
        settingsViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertThat(shellCalls).containsExactly("password:$PASSWORD:${SettingsGatedAction.LANGUAGE.key}")
        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_DIALOG).assertDoesNotExist()
    }

    // P2-D4: an unlock from the shell's bridge reaches the Settings entry, which opens the language dialog
    @Test
    fun `a language unlock from the shell opens the language dialog in the settings entry`() {
        settingsViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openSettings()

        settingsUnlocks.trySend(SettingsGatedAction.LANGUAGE)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_DIALOG).assertIsDisplayed()
    }

    // Finger selection entry

    // CP-T8: Settings' "View default fingers" is the host's entry; CP-F4: it loads once
    @Test
    fun `finger selection in settings pushes the finger selection entry with its own view model`() {
        setHost()
        openSettings()

        openFingerSelection()

        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader("SimMatcher")).assertIsDisplayed()
        assertThat(fingerSelectionViewModels.created).hasSize(1)
        assertThat(fingerSelectionViewModels.loads).isEqualTo(1)
        assertThat(shellCalls).isEmpty()
    }

    // CP-F5: up and back pop back to Settings, and popping clears the entry's ViewModel; a new visit gets a new one
    @Test
    fun `finger selection up and back pop back to settings and clear its view model`() {
        setHost()
        openSettings()
        openFingerSelection()
        val first = fingerSelectionViewModels.created.single()

        composeTestRule.onNodeWithTag(FingerSelectionTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertOnSettings()
        assertThat(fingerSelectionViewModels.cleared).containsExactly(first)

        openFingerSelection()
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnSettings()
        assertThat(fingerSelectionViewModels.created).hasSize(2)
        assertThat(fingerSelectionViewModels.cleared).containsExactly(first, fingerSelectionViewModels.created.last()).inOrder()
        assertThat(settingsViewModels.cleared).isEmpty()
    }

    @Test
    fun `a double tap on finger selection opens one screen and a double tap on its up pops only that screen`() {
        setHost()
        openSettings()

        clickTwiceBeforeTheNextFrame(SettingsTags.FINGER_SELECTION_BUTTON)
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        assertThat(fingerSelectionViewModels.created).hasSize(1)

        clickTwiceBeforeTheNextFrame(FingerSelectionTags.UP_BUTTON)

        assertOnSettings()
    }

    // H2: the pushed entry and its list position are part of the saved state. A small window, so the list scrolls.
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `finger selection on top and its list position are restored, and back still returns to settings`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openSettings()
        openFingerSelection()
        val scrolled = scrollDown(FingerSelectionTags.CONTENT)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(FingerSelectionTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnSettings()
    }

    // About entry

    // CP-T8: Settings' "About" is the host's entry
    @Test
    fun `about in settings pushes the about entry with its own view model`() {
        setHost()
        openSettings()

        openAbout()

        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(AboutTags.DEVICE_ID_BUTTON).assertTextEquals("Device ID", DEVICE_ID)
        composeTestRule.onNodeWithTag(AboutTags.APP_VERSION_BUTTON).assertTextEquals("App Version", VERSION)
        assertThat(aboutViewModels.created).hasSize(1)
        assertThat(shellCalls).isEmpty()
    }

    // CP-A6: up and back pop back to Settings, and popping clears the entry's ViewModel; a new visit gets a new one
    @Test
    fun `about up and back pop back to settings and clear its view model`() {
        setHost()
        openSettings()
        openAbout()
        val first = aboutViewModels.created.single()

        composeTestRule.onNodeWithTag(AboutTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertOnSettings()
        assertThat(aboutViewModels.cleared).containsExactly(first)

        openAbout()
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnSettings()
        assertThat(aboutViewModels.created).hasSize(2)
        assertThat(aboutViewModels.cleared).containsExactly(first, aboutViewModels.created.last()).inOrder()
        assertThat(settingsViewModels.cleared).isEmpty()
    }

    @Test
    fun `a double tap on about opens one screen and a double tap on its up pops only that screen`() {
        setHost()
        openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performScrollTo()
        clickTwiceBeforeTheNextFrame(SettingsTags.ABOUT_BUTTON)
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(aboutViewModels.created).hasSize(1)

        clickTwiceBeforeTheNextFrame(AboutTags.UP_BUTTON)

        assertOnSettings()
    }

    // CP-A5: the About ViewModel's effects reach the shell (password dialog with the action's key), and the shell's logout unlock
    // reaches the About entry, whose logout pushes the logout sync entry (no longer a shell call)
    @Test
    fun `about effects reach the shell and a logout unlock from the shell pushes the logout sync entry`() {
        aboutViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openSettings()
        openAbout()

        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertThat(shellCalls).containsExactly("password:$PASSWORD:${AboutGatedAction.LOGOUT.key}")

        aboutUnlocks.trySend(AboutGatedAction.LOGOUT)
        composeTestRule.waitForIdle()
        assertOnLogoutSync()
        assertThat(shellCalls).containsExactly("password:$PASSWORD:${AboutGatedAction.LOGOUT.key}")
    }

    // CP-A3, CP-A5: the troubleshooting unlock reaches the About entry, which opens troubleshooting through the shell
    @Test
    fun `a troubleshooting unlock from the shell opens troubleshooting through the shell`() {
        setHost()
        openSettings()
        openAbout()

        aboutUnlocks.trySend(AboutGatedAction.TROUBLESHOOTING)
        composeTestRule.waitForIdle()

        assertThat(shellCalls).containsExactly("troubleshooting")
    }

    // About's navigation acts only while About is on top: an unlock that arrives as About is popped navigates nowhere
    @Test
    fun `about navigation out of the host does not act while the about screen is leaving`() {
        aboutViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openSettings()
        openAbout()
        composeTestRule.mainClock.autoAdvance = false
        val up = clickAction(AboutTags.UP_BUTTON)

        composeTestRule.runOnUiThread {
            up()
            aboutUnlocks.trySend(AboutGatedAction.TROUBLESHOOTING)
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertOnSettings()
        assertThat(shellCalls).doesNotContain("troubleshooting")
    }

    // A logout unlock that arrives as About is popped pushes no logout sync entry onto Settings
    @Test
    fun `about logout does not push the logout sync entry while the about screen is leaving`() {
        setHost()
        openSettings()
        openAbout()
        composeTestRule.mainClock.autoAdvance = false
        val up = clickAction(AboutTags.UP_BUTTON)

        composeTestRule.runOnUiThread {
            up()
            aboutUnlocks.trySend(AboutGatedAction.LOGOUT)
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertOnSettings()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
    }

    // A gated About action tapped on the leaving About screen opens no password dialog: its unlock would wait in the shell's bridge
    // and the next About visit would act on it (PR-9 review)
    @Test
    fun `about password dialog is not requested while the about screen is leaving`() {
        aboutViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openSettings()
        openAbout()
        composeTestRule.mainClock.autoAdvance = false
        val up = clickAction(AboutTags.UP_BUTTON)
        val logout = clickAction(AboutTags.LOGOUT_BUTTON)

        composeTestRule.runOnUiThread {
            up()
            logout()
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertOnSettings()
        assertThat(shellCalls).isEmpty()
    }

    // H2: the pushed entry and its scroll position are part of the saved state. A small window, so the list scrolls.
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `about on top and its scroll position are restored, and back still returns to settings`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openSettings()
        openAbout()
        val scrolled = scrollDown(AboutTags.CONTENT)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(AboutTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnSettings()
    }

    // Logout sync entry (legacy logOutSyncFragment)

    @Test
    fun `logout sync entry shows its own pre-logout sync panel in its card`() {
        setHost()
        openLogoutSync()

        composeTestRule
            .onNode(hasTestTag(SyncInfoTags.STATUS_HEADER) and hasAnyAncestor(hasTestTag(LogoutSyncTags.SYNC_CARD)))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.DETAILS_BUTTON, useUnmergedTree = true).assertDoesNotExist()
        // The Main card's ViewModel, then the logout panel's, in the pre-logout mode
        assertThat(syncInfoViewModels.created).hasSize(2)
        assertThat(syncInfoViewModels.actionsOf(1)).containsExactly(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true))
        assertThat(declineViewModels).isEmpty()
    }

    // The entry's ViewModel is the one Hilt provides (hiltViewModel() inside the entry): its state is rendered
    @Test
    fun `logout sync entry renders the state of its own view model`() {
        setHost()
        openLogoutSync()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()

        logoutSyncMvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = false)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertDoesNotExist()
    }

    // The legacy toolbar up popped logout_navigation back to About; now the host pops the entry, without the shell
    @Test
    fun `logout sync toolbar up pops back to the about screen`() {
        setHost()
        openLogoutSync()

        composeTestRule.onNodeWithTag(LogoutSyncTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertOnAbout()
        assertThat(shellCalls).isEmpty()
    }

    // The legacy back popped logout_navigation back to About; now the host handles it
    @Test
    fun `back with logout sync on top pops back to the about screen`() {
        setHost()
        openLogoutSync()
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()

        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertOnAbout()
        assertThat(composeTestRule.activity.isFinishing).isFalse()
    }

    // The logout panel's results: the module selection and login results reach the logout panel's ViewModel while it is on top
    @Test
    fun `sync info results from the shell reach the logout panel's view model`() {
        val login = SyncInfoUiAction.LoginResultReceived(LoginResult(isSuccess = true))
        setHost()
        openLogoutSync()

        syncInfoResults.trySend(login)
        composeTestRule.waitForIdle()

        assertThat(syncInfoViewModels.resultsOf(1)).containsExactly(login)
        assertThat(syncInfoViewModels.resultsOf(0)).isEmpty()
    }

    // Decline entry (legacy logOutSyncDeclineFragment)

    // CP-L3
    @Test
    fun `log out without sync pushes the decline entry with its own view model`() {
        setHost()
        openLogoutSync()

        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        assertThat(declineViewModels).hasSize(1)
        assertThat(shellCalls).isEmpty()
    }

    @Test
    fun `decline cancel pops back to the logout sync screen`() {
        setHost()
        openLogoutSync()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
    }

    @Test
    fun `decline toolbar up pops back to the logout sync screen`() {
        setHost()
        openLogoutSync()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
        assertThat(shellCalls).isEmpty()
    }

    // Section 7.5: with Decline on top the host handles back and pops only Decline
    @Test
    fun `back with decline on top pops the decline entry`() {
        setHost()
        openLogoutSync()
        openDecline()

        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
        assertThat(composeTestRule.activity.isFinishing).isFalse()
    }

    // CP-L4: the pre-logout sync keeps its ViewModel while Decline is on top, as the logout entry stays on the back stack
    @Test
    fun `logout sync entry keeps its sync info view model while decline is on top`() {
        setHost()
        openLogoutSync()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
        assertThat(syncInfoViewModels.created).hasSize(2)
        assertThat(syncInfoViewModels.actionsOf(1).toSet()).containsExactly(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true))
    }

    // As the legacy navigateSafely: a second tap before the screen changed pushes nothing more
    @Test
    fun `a double tap on log out without sync opens one decline screen`() {
        setHost()
        openLogoutSync()

        clickTwiceBeforeTheNextFrame(LogoutSyncTags.DECLINE_BUTTON)
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
        assertThat(declineViewModels).hasSize(1)
    }

    // A second tap on the leaving Decline screen pops nothing more (the logout sync entry stays)
    @Test
    fun `a double tap on decline cancel pops only the decline entry`() {
        setHost()
        openLogoutSync()
        openDecline()

        clickTwiceBeforeTheNextFrame(LogoutSyncDeclineTags.CANCEL_BUTTON)

        assertOnLogoutSync()
    }

    // Section 7.4: the Decline ViewModel lives as long as its entry; a new visit gets a new one
    @Test
    fun `popping the decline entry clears its view model and a new visit gets a new one`() {
        setHost()
        openLogoutSync()
        openDecline()
        val first = declineViewModels.single()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertThat(clearedDeclineViewModels).containsExactly(first)

        openDecline()
        assertThat(declineViewModels).hasSize(2)
        assertThat(declineViewModels.last()).isNotSameInstanceAs(first)
        assertThat(clearedDeclineViewModels).containsExactly(first)
    }

    // CP-X3: with a password, the Decline ViewModel's effect reaches the shell's Decline password dialog call
    @Test
    fun `decline log out with a password asks the shell for the decline password dialog`() {
        declinePassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openLogoutSync()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertThat(shellCalls).containsExactly("declinePassword:$PASSWORD")
        verify(exactly = 0) { declineSyncOrchestrator.execute(OneTime.Logout.start()) }
    }

    // CP-X3, PC-84: an unlock from the shell's bridge reaches the Decline entry and logs out
    @Test
    fun `an unlock from the shell confirms the logout in the decline entry`() {
        setHost()
        openLogoutSync()
        openDecline()

        declineUnlocks.trySend(Unit)
        composeTestRule.waitForIdle()

        verify(exactly = 1) { declineSyncOrchestrator.execute(OneTime.Logout.start()) }
    }

    // CP-X2: without a password the confirmation dialog shows; its log out logs out
    @Test
    fun `decline log out without a password confirms in the dialog`() {
        setHost()
        openLogoutSync()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON).performClick()
        composeTestRule.waitForIdle()

        verify(exactly = 1) { declineSyncOrchestrator.execute(OneTime.Logout.start()) }
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG).assertDoesNotExist()
        assertThat(shellCalls).isEmpty()
    }

    // The Decline password dialog is requested only while Decline is on top: an unlock from a dialog of a leaving Decline would wait
    // in the shell's bridge and the next Decline visit would log out. Legacy: the dialog died with LogoutSyncDeclineFragment.
    @Test
    fun `decline password dialog is not requested while the decline screen is leaving`() {
        declinePassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openLogoutSync()
        openDecline()
        composeTestRule.mainClock.autoAdvance = false
        val cancel = clickAction(LogoutSyncDeclineTags.CANCEL_BUTTON)
        val confirm = clickAction(LogoutSyncDeclineTags.CONFIRM_BUTTON)

        composeTestRule.runOnUiThread {
            cancel()
            confirm()
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
        assertThat(shellCalls).isEmpty()
        verify(exactly = 0) { declineSyncOrchestrator.execute(OneTime.Logout.start()) }
    }

    // H2: the pushed entries and the logout entry's scroll position are part of the saved state. A small window, so the logout
    // column scrolls.
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `logout sync on top and its saved state are restored, and back still returns to about`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openLogoutSync()
        val scrolled = scrollDown(LogoutSyncTags.CONTENT)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(LogoutSyncTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnAbout()
    }

    // H2: a small window, so the Decline content scrolls
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `decline on top and its saved state are restored, and back still returns to logout sync`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openLogoutSync()
        openDecline()
        val scrolled = scrollDown(LogoutSyncDeclineTags.CONTENT)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(LogoutSyncDeclineTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnLogoutSync()
    }

    // State restoration of the Main and Settings entries

    // A small window, so the main column scrolls
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `back stack and the main entry's saved state are restored`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        val scrolled = scrollDown(MainTags.CARDS)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(MainTags.CARDS)).isEqualTo(scrolled)
    }

    // A small window, so the Settings list scrolls
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `settings on top and its saved state are restored, and back still returns to main`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openSettings()
        val scrolled = scrollDown(SettingsTags.CONTENT)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(SettingsTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnMain()
    }

    // The base entry is replaced before any restore: a restored stack starts at Main, not at Base
    @Test
    fun `a restored back stack after the base redirect does not redirect again`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent(startKey = BaseKey) }
        composeTestRule.waitForIdle()
        openSettings()

        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnMain()
    }

    @Composable
    private fun TestHost(startKey: NavKey) {
        DashboardNavHost(
            startKey = startKey,
            isSignedIn = { signedIn },
            requestLogin = requestLoginActions,
            main = mainActions,
            settings = settingsActions,
            about = aboutActions,
            syncInfo = syncInfoActions,
            syncInfoResults = syncInfoResultsFlow,
            logoutSyncDecline = logoutSyncDeclineActions,
        )
    }

    private fun setHost(
        startKey: NavKey = MainKey,
        lifecycleOwner: ManualLifecycleOwner? = null,
    ) {
        composeTestRule.setContent { HostContent(startKey = startKey, lifecycleOwner = lifecycleOwner) }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun HostContent(
        startKey: NavKey = MainKey,
        lifecycleOwner: ManualLifecycleOwner? = null,
    ) {
        SimComposeRoot {
            if (lifecycleOwner == null) {
                TestHost(startKey = startKey)
            } else {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    TestHost(startKey = startKey)
                }
            }
        }
    }

    private fun openMenu() {
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        composeTestRule.waitForIdle()
    }

    private fun openSettings() {
        openMenu()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
    }

    private fun openSyncInfoFromMain() {
        composeTestRule.onNodeWithTag(SyncInfoTags.DETAILS_BUTTON, useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
    }

    private fun openFingerSelection() {
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
    }

    private fun openAbout() {
        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
    }

    // Main → Settings → About → logout (the unlock of a password-protected logout, with data to sync) → Logout sync
    private fun openLogoutSync() {
        openSettings()
        openAbout()
        aboutUnlocks.trySend(AboutGatedAction.LOGOUT)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
    }

    private fun openDecline() {
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
    }

    private fun assertOnMain() {
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertDoesNotExist()
        // Only Main is left: back is not handled by the host any more
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    private fun assertOnSettings() {
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
    }

    private fun assertOnAbout() {
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
    }

    private fun assertOnLogoutSync() {
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()
    }

    private fun clickAction(tag: String): () -> Boolean = checkNotNull(
        composeTestRule
            .onNodeWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.OnClick]
            .action,
    )

    // Two taps on the same element before the screen changes (as a fast double tap or a tap during the transition): the node's
    // click action twice in one main-thread turn
    private fun clickTwiceBeforeTheNextFrame(tag: String) {
        val onClick = clickAction(tag)
        composeTestRule.runOnUiThread {
            onClick()
            onClick()
        }
        composeTestRule.waitForIdle()
    }

    private fun scrollDown(tag: String): Float {
        composeTestRule
            .onNodeWithTag(tag)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        composeTestRule.waitForIdle()
        return scroll(tag).also { assertThat(it).isGreaterThan(0f) }
    }

    private fun scroll(tag: String): Float = composeTestRule
        .onNodeWithTag(tag)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .value()

    // A real Decline ViewModel with the collaborators above, as Hilt would build it
    private fun newDeclineViewModel() = LogoutSyncDeclineViewModel(
        configRepository = declineConfigRepository,
        syncOrchestrator = declineSyncOrchestrator,
    ).also { viewModel ->
        declineViewModels += viewModel
        viewModel.addCloseable { clearedDeclineViewModels += viewModel }
    }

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

    /** Hilt creates a new Decline ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestDeclineViewModelModule {
        @Provides
        fun declineViewModel(): LogoutSyncDeclineViewModel = current.newDeclineViewModel()
    }

    /** Hilt creates a new sync info ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestSyncInfoViewModelModule {
        @Provides
        fun syncInfoViewModel(): SyncInfoViewModel = current.syncInfoViewModels.create()
    }

    private companion object {
        const val PASSWORD = "1234"
        const val VERSION = "2026.4.0"
        const val DEVICE_ID = "0123456789abcdef"
        val LOGOUT_REASON = LogoutReason(title = "Logged out", body = "The project configuration has changed.")
        val LOGIN_PARAMS = LoginParams(projectId = "project", userId = "user".asTokenizableEncrypted())

        lateinit var current: DashboardNavHostTest
    }
}

/**
 * Sync info ViewModels for the host test: a MockK mock per ViewModel store (the entries' `hiltViewModel()`), each with its own stubbed
 * state and effects and a record of the actions it received, in order, so the test sees which entry's ViewModel each action reached.
 */
private class TestSyncInfoViewModels {
    private val viewModels = mutableListOf<Pair<SyncInfoViewModel, MviStubs<SyncInfoUiState, SyncInfoUiEffect>>>()
    private val actions = mutableListOf<MutableList<SyncInfoUiAction>>()

    val created: List<SyncInfoViewModel> get() = viewModels.map { it.first }

    fun actionsOf(index: Int): List<SyncInfoUiAction> = actions[index]

    // The actions other than the host's attachment: the results the shell routed to this ViewModel
    fun resultsOf(index: Int): List<SyncInfoUiAction> = actions[index].filterNot { it is SyncInfoUiAction.HostAttached }

    fun stubsOf(index: Int): MviStubs<SyncInfoUiState, SyncInfoUiEffect> = viewModels[index].second

    fun create(): SyncInfoViewModel {
        val received = mutableListOf<SyncInfoUiAction>()
        val viewModel = mockk<SyncInfoViewModel>(relaxed = true)
        val stubs = viewModel.stubMvi(SyncInfoUiState())
        every { viewModel.onAction(any()) } answers { received += firstArg<SyncInfoUiAction>() }
        viewModels += viewModel to stubs
        actions += received
        return viewModel
    }
}
