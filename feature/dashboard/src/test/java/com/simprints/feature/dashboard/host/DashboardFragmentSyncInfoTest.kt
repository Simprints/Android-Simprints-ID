package com.simprints.feature.dashboard.host

import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.settings.SettingsTags
import com.simprints.feature.dashboard.settings.SettingsUiState
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.settings.syncinfo.RecordSyncVisibleState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionImages
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionModules
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionRecords
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoTags
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiEffect
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.seedNavigationResult
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.feature.login.LoginContract
import com.simprints.feature.login.LoginParams
import com.simprints.feature.login.LoginResult
import com.simprints.feature.moduleselector.ModuleSelectorContract
import com.simprints.feature.moduleselector.ModuleSelectorResult
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.uibase.navigation.toBundle
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.flow.update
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

/**
 * Wiring of the [DashboardFragment] shell for the sync info of Main's card and of the standalone screen (Compose UI flag on;
 * handoff section 13.2). Each host is a Navigation 3 entry with its own `SyncInfoViewModel`; here each entry gets its own mock
 * ([mainSync] for Main's card, [standaloneSync] for the `SyncInfoKey` entry), so the routing to the right one is asserted. Covers
 * what MainFragmentComposeTest and SyncInfoFragmentComposeTest asserted for the former Fragment shells, adapted to the single
 * shell:
 * - `HostAttached` with the host's configuration before any collection, again for a re-created view (CP-S17);
 * - the module selection and login results, registered on `dashboardFragment`, reaching the sync info of the entry on top (CP-S16);
 * - the standalone screen (the former `syncInfoFragment` destination) as an entry: the XML destination stays `dashboardFragment`;
 * - module selection and login on the shell's XML graphs, and the system settings intents, in their legacy form (CP-S3, CP-S6,
 *   CP-S13, CP-S19); the login effect once per effect, also while stopped or after a re-created view (CP-S4);
 * - collection while the entry is started and its view exists (CP-S18).
 * The logout panel's sync info is in DashboardFragmentLogoutTest; SyncInfoFragmentTest covers the legacy Fragment.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class DashboardFragmentSyncInfoTest {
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

    private val mainSync = mockk<SyncInfoViewModel>(relaxed = true)
    private val standaloneSync = mockk<SyncInfoViewModel>(relaxed = true)

    // Unscoped: read each time an entry asks for its sync info ViewModel, so each entry gets the mock set before it is opened
    @BindValue
    @JvmField
    internal var syncInfoViewModel: SyncInfoViewModel = mainSync

    @Inject
    lateinit var authStore: AuthStore

    private lateinit var mainMvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>
    private lateinit var standaloneMvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>
    private lateinit var shell: DashboardShellHarness

    // State collectors of each mock at the moment each of its HostAttached actions arrived
    private val mainCollectorsAtHostAttached = mutableListOf<Int>()
    private val standaloneCollectorsAtHostAttached = mutableListOf<Int>()

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        every { authStore.signedInProjectId } returns "project"
        mainViewModel.stubMvi(MainUiState())
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState())
        dailyActivityViewModel.stubMvi(DailyActivityUiState())
        settingsViewModel.stubMvi(SettingsUiState())
        mainMvi = mainSync.stubMvi(SyncInfoUiState())
        standaloneMvi = standaloneSync.stubMvi(SyncInfoUiState())
        every { mainSync.onAction(any<SyncInfoUiAction.HostAttached>()) } answers {
            mainCollectorsAtHostAttached += mainMvi.state.subscriptionCount.value
        }
        every { standaloneSync.onAction(any<SyncInfoUiAction.HostAttached>()) } answers {
            standaloneCollectorsAtHostAttached += standaloneMvi.state.subscriptionCount.value
        }
        shell = DashboardShellHarness(composeTestRule)
        WorkManagerTestInitHelper.initializeTestWorkManager(shell.context, Configuration.Builder().build())
    }

    @After
    fun tearDown() {
        if (::shell.isInitialized) shell.close()
    }

    // Main card: host configuration (CP-S17, section 8)

    @Test
    fun `main card shows the sync panel with the main card config`() {
        shell.launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.STATUS_HEADER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.DETAILS_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.SECTION_FOOTER).assertExists()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.RECORDS_HEADER).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.COMBO_IMAGES_TO_UPLOAD).assertDoesNotExist()
    }

    @Test
    fun `the main card sync info is attached before any collection`() {
        shell.launch()

        verify(exactly = 1) { mainSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        verify(exactly = 0) { mainSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true)) }
        assertThat(mainCollectorsAtHostAttached).containsExactly(0)
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    @Test
    fun `re-created view attaches the main card sync info again before collecting`() {
        shell.launch()
        val firstView = shell.fragment.requireView()

        shell.recreateView()

        assertThat(shell.fragment.requireView()).isNotSameInstanceAs(firstView)
        assertThat(mainCollectorsAtHostAttached).containsExactly(0, 0).inOrder()
        verify(exactly = 0) { mainSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true)) }
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // CP-S18
    @Test
    fun `main card collects only while the main screen is started and its view exists`() {
        shell.launch()
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)

        shell.moveActivityTo(Lifecycle.State.CREATED)
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(0)

        shell.moveActivityTo(Lifecycle.State.RESUMED)
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)

        val fragment = shell.fragment
        fragment.parentFragmentManager.commitNow { detach(fragment) }
        shell.idle()
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(0)
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        shell.idle()
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // Main card: results (CP-S16), registered on the shell's destination

    @Test
    fun `module selection and login results on the shell's entry reach the main card sync info after attaching`() {
        shell.navController.seedNavigationResult(
            R.id.dashboardFragment,
            ModuleSelectorContract.DESTINATION,
            ModuleSelectorResult(isConfirmed = true),
        )
        shell.navController.seedNavigationResult(R.id.dashboardFragment, LoginContract.DESTINATION, LoginResult(isSuccess = true))

        shell.launch()

        verifyOrder {
            mainSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false))
            mainSync.onAction(SyncInfoUiAction.ModuleSelectionResultReceived(ModuleSelectorResult(isConfirmed = true)))
        }
        verify(exactly = 1) { mainSync.onAction(SyncInfoUiAction.LoginResultReceived(LoginResult(isSuccess = true))) }
    }

    // The round trip as in the app: module selection opened from the card, its result set, back to the re-created shell view
    @Test
    fun `a module selection result after the round trip reaches the main card sync info once`() {
        mainMvi.state.value = SyncInfoUiState(syncInfo = SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true)))
        shell.launch()
        composeTestRule.onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON).performClick()
        shell.idle()

        returnWithResult(ModuleSelectorContract.DESTINATION, ModuleSelectorResult(isConfirmed = true))

        verify(exactly = 1) {
            mainSync.onAction(SyncInfoUiAction.ModuleSelectionResultReceived(ModuleSelectorResult(isConfirmed = true)))
        }
    }

    // Main card: navigation and intents (CP-S3, CP-S6, CP-S13, CP-S19)

    // The former `syncInfoFragment` destination is the host's `SyncInfoKey` entry
    @Test
    fun `details link opens the standalone sync info screen`() {
        shell.launch()
        syncInfoViewModel = standaloneSync

        shell.openSyncInfoFromMain()

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
        // Main's card is no longer composed: only the standalone screen collects
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(0)
        assertThat(standaloneMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    @Test
    fun `select modules button on the main card opens module selection`() {
        mainMvi.state.value = SyncInfoUiState(syncInfo = SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true)))
        shell.launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON).performClick()
        shell.idle()

        assertModuleSelectionOpened()
    }

    @Test
    fun `commcare permission and offline instructions on the main card open the system settings`() {
        mainMvi.renderRecords(RecordSyncVisibleState.COMM_CARE_ERROR)
        shell.launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.COMM_CARE_ERROR)).performClick()
        assertAppDetailsSettingsOpened()

        mainMvi.renderRecords(RecordSyncVisibleState.OFFLINE_ERROR)
        shell.idle()
        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.OFFLINE_ERROR)).performClick()
        assertThat(shadowOf(shell.activity).nextStartedActivity.action).isEqualTo(Settings.ACTION_WIRELESS_SETTINGS)
    }

    @Test
    fun `sync and login buttons on the main card send their actions to its sync info`() {
        mainMvi.state.value = SyncInfoUiState(
            syncInfo = SyncInfo(
                isLoginPromptSectionVisible = true,
                syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = true, isSyncButtonEnabled = true),
            ),
        )
        shell.launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.SYNC_RECORDS_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SyncInfoTags.LOGIN_BUTTON).performClick()
        shell.idle()

        verify(exactly = 1) { mainSync.onAction(SyncInfoUiAction.SyncRecordsClicked) }
        verify(exactly = 1) { mainSync.onAction(SyncInfoUiAction.RequestLogin) }
    }

    // Main card: login effect (CP-S4)

    @Test
    fun `main card login effect navigates to login once with the login params`() {
        shell.launch()

        mainMvi.sendLoginRequest()

        assertLoginNavigations(count = 1)
    }

    @Test
    fun `main card login effect sent while the main screen is stopped navigates once it starts again`() {
        shell.launch()
        shell.moveActivityTo(Lifecycle.State.CREATED)
        mainMvi.sendLoginRequest()
        assertLoginNavigations(count = 0)

        shell.moveActivityTo(Lifecycle.State.RESUMED)

        assertLoginNavigations(count = 1)
    }

    // Standalone: host configuration (CP-S17)

    @Test
    fun `standalone sync info is attached with its config before collecting`() {
        shell.launch()
        syncInfoViewModel = standaloneSync

        shell.openSyncInfoFromMain()

        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.RECORDS_HEADER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.STATUS_HEADER).assertDoesNotExist()
        verify(exactly = 1) { standaloneSync.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        assertThat(standaloneCollectorsAtHostAttached).containsExactly(0)
        assertThat(standaloneMvi.state.subscriptionCount.value).isEqualTo(1)
        // Main's card was attached once, when Main was shown
        verify(exactly = 1) { mainSync.onAction(ofType<SyncInfoUiAction.HostAttached>()) }
    }

    // Standalone: results (CP-S16) reach the entry on top, not Main's card below it

    @Test
    fun `module selection and login results reach the standalone sync info, not the main card`() {
        standaloneMvi.renderRecords(RecordSyncVisibleState.NO_MODULES_ERROR)
        shell.launch()
        syncInfoViewModel = standaloneSync
        shell.openSyncInfoFromMain()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.NO_MODULES_ERROR)).performClick()
        shell.idle()
        assertModuleSelectionOpened()
        returnWithResult(ModuleSelectorContract.DESTINATION, ModuleSelectorResult(isConfirmed = true))

        standaloneMvi.sendLoginRequest()
        assertLoginNavigations(count = 1)
        returnWithResult(LoginContract.DESTINATION, LoginResult(isSuccess = true))

        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        verify(exactly = 1) {
            standaloneSync.onAction(SyncInfoUiAction.ModuleSelectionResultReceived(ModuleSelectorResult(isConfirmed = true)))
        }
        verify(exactly = 1) { standaloneSync.onAction(SyncInfoUiAction.LoginResultReceived(LoginResult(isSuccess = true))) }
        verify(exactly = 0) { mainSync.onAction(ofType<SyncInfoUiAction.ModuleSelectionResultReceived>()) }
        verify(exactly = 0) { mainSync.onAction(ofType<SyncInfoUiAction.LoginResultReceived>()) }
    }

    // Standalone: navigation and intents (CP-S3, CP-S6, CP-S13, CP-S19)

    @Test
    fun `standalone no modules instruction opens module selection`() {
        standaloneMvi.renderRecords(RecordSyncVisibleState.NO_MODULES_ERROR)
        shell.launch()
        syncInfoViewModel = standaloneSync
        shell.openSyncInfoFromMain()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.NO_MODULES_ERROR)).performClick()
        shell.idle()

        assertModuleSelectionOpened()
    }

    @Test
    fun `standalone commcare permission instruction opens the app details settings`() {
        standaloneMvi.renderRecords(RecordSyncVisibleState.COMM_CARE_ERROR)
        shell.launch()
        syncInfoViewModel = standaloneSync
        shell.openSyncInfoFromMain()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.COMM_CARE_ERROR)).performClick()

        assertAppDetailsSettingsOpened()
    }

    @Test
    fun `standalone records and images offline instructions open the wireless settings`() {
        standaloneMvi.state.value = SyncInfoUiState(
            syncInfo = SyncInfo(
                isImageSyncSectionVisible = true,
                syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = RecordSyncVisibleState.OFFLINE_ERROR),
                syncInfoSectionImages = SyncInfoSectionImages(isInstructionOfflineVisible = true),
            ),
        )
        shell.launch()
        syncInfoViewModel = standaloneSync
        shell.openSyncInfoFromMain()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.OFFLINE_ERROR)).performClick()
        assertThat(shadowOf(shell.activity).nextStartedActivity.action).isEqualTo(Settings.ACTION_WIRELESS_SETTINGS)
        composeTestRule.onNodeWithTag(SyncInfoTags.IMAGES_INSTRUCTION_OFFLINE).performClick()
        assertThat(shadowOf(shell.activity).nextStartedActivity.action).isEqualTo(Settings.ACTION_WIRELESS_SETTINGS)
    }

    // The legacy `popBackStack()` from `syncInfoFragment` reached from Settings: back to Settings, now an entry pop
    @Test
    fun `standalone toolbar up goes back to the previous screen`() {
        shell.launch()
        syncInfoViewModel = standaloneSync
        shell.openSyncInfoFromSettings()

        composeTestRule.onNodeWithTag(SyncInfoTags.UP_BUTTON).performClick()
        shell.idle()

        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertDoesNotExist()
        shell.assertXmlDestinationIsShell()
    }

    // Standalone: login effect (CP-S4, KI-1 fix)

    @Test
    fun `one standalone login request navigates to login once with the login params`() {
        shell.launch()
        syncInfoViewModel = standaloneSync
        shell.openSyncInfoFromMain()

        standaloneMvi.sendLoginRequest()
        standaloneMvi.state.update { it.copy(syncInfo = SyncInfo(isLoginPromptSectionVisible = true)) }
        shell.idle()

        assertLoginNavigations(count = 1)
    }

    @Test
    fun `re-creating the view does not navigate to login again`() {
        shell.launch()
        syncInfoViewModel = standaloneSync
        shell.openSyncInfoFromMain()
        val firstView = shell.fragment.requireView()
        standaloneMvi.sendLoginRequest()

        shell.recreateView()

        assertThat(shell.fragment.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        assertLoginNavigations(count = 1)
    }

    @Test
    fun `a standalone login request sent while the view is stopped navigates once when it starts again`() {
        shell.launch()
        syncInfoViewModel = standaloneSync
        shell.openSyncInfoFromMain()
        shell.moveActivityTo(Lifecycle.State.CREATED)
        standaloneMvi.sendLoginRequest()
        assertLoginNavigations(count = 0)

        shell.moveActivityTo(Lifecycle.State.RESUMED)

        assertLoginNavigations(count = 1)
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

    private fun assertAppDetailsSettingsOpened() {
        val appDetails = shadowOf(shell.activity).nextStartedActivity
        assertThat(appDetails.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(appDetails.data).isEqualTo(Uri.fromParts("package", shell.context.packageName, null))
    }

    private fun MviStubs<SyncInfoUiState, SyncInfoUiEffect>.renderRecords(state: RecordSyncVisibleState) {
        this.state.value = SyncInfoUiState(syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = state)))
    }

    private fun MviStubs<SyncInfoUiState, SyncInfoUiEffect>.sendLoginRequest() {
        effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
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
        val LOGIN_PARAMS = LoginParams(projectId = "projectId", userId = TokenizableString.Raw("userId"))
    }
}
