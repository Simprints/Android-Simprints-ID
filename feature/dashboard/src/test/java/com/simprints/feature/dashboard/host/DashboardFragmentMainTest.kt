package com.simprints.feature.dashboard.host

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiState
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.main.MainUiEffect
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityTags
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiAction
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsTags
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiAction
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.settings.SettingsGatedAction
import com.simprints.feature.dashboard.settings.SettingsTags
import com.simprints.feature.dashboard.settings.SettingsUiAction
import com.simprints.feature.dashboard.settings.SettingsUiEffect
import com.simprints.feature.dashboard.settings.SettingsUiState
import com.simprints.feature.dashboard.settings.SettingsViewModel
import com.simprints.feature.dashboard.settings.about.AboutGatedAction
import com.simprints.feature.dashboard.settings.about.AboutTags
import com.simprints.feature.dashboard.settings.about.AboutUiAction
import com.simprints.feature.dashboard.settings.about.AboutUiEffect
import com.simprints.feature.dashboard.settings.about.AboutUiState
import com.simprints.feature.dashboard.settings.about.AboutViewModel
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionTags
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionUiAction
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionUiState
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionViewModel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoTags
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.di.FakeCoreModule
import com.simprints.feature.dashboard.tools.enterSettingsPassword
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.authstore.AuthStore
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
import org.robolectric.shadows.ShadowToast
import javax.inject.Inject
import com.simprints.feature.consent.R as PrivacyR
import com.simprints.feature.troubleshooting.R as TroubleshootingR
import com.simprints.infra.resources.R as IDR

/**
 * Wiring of the [DashboardFragment] shell for the signed-in screens (Compose UI flag on; handoff section 13.2): the `MainKey`,
 * `SettingsKey`, `FingerSelectionKey` and `AboutKey` entries of its Navigation 3 host. Covers what MainFragmentComposeTest asserted
 * for the former Main shell, adapted to the single shell:
 * - Main (CP-M1…CP-M7): the screen and its cards with no nested Fragment, the overflow menu, the privacy notice (XML, CP-M6), the
 *   rooted overlay, the card `Load`s driven by the entry's lifecycle (CP-P4, CP-D5), a re-created view keeping the entry, and back
 *   not consumed while Main is the only entry.
 * - Settings (CP-T5, CP-T8): the entries it opens (the XML destination stays `dashboardFragment`, also for sync information, the
 *   former `syncInfoFragment`), its password dialog on the shell's child FragmentManager (default title, the gated action's key)
 *   with its unlock routed by the shell's bridge (P2-D4, BR-7), the config-updated toast (P2-D7), the relaunch (PC-51/52), and back.
 * - About (CP-A2, CP-A5): the shell's injected version and device ID, the logout sync entry (the former `logout_navigation`), the
 *   troubleshooting graph (XML), the device ID copy and its password dialog and unlocks.
 * The main card's sync info wiring is in DashboardFragmentSyncInfoTest; MainFragmentTest covers the legacy Fragment.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class DashboardFragmentMainTest {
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
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)

    // No scope or lifetime is asserted here (the host tests use real ViewModels per store)
    @BindValue
    @JvmField
    internal val settingsViewModel = mockk<SettingsViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val fingerSelectionViewModel = mockk<FingerSelectionViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val aboutViewModel = mockk<AboutViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    @Inject
    lateinit var authStore: AuthStore

    private lateinit var mainMvi: MviStubs<MainUiState, MainUiEffect>
    private lateinit var projectDetailsMvi: MviStubs<ProjectDetailsUiState, *>
    private lateinit var dailyActivityMvi: MviStubs<DailyActivityUiState, *>
    private lateinit var settingsMvi: MviStubs<SettingsUiState, SettingsUiEffect>
    private lateinit var aboutMvi: MviStubs<AboutUiState, AboutUiEffect>
    private lateinit var shell: DashboardShellHarness

    private val context get() = shell.context

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        every { authStore.signedInProjectId } returns "project"
        mainMvi = mainViewModel.stubMvi(MainUiState())
        projectDetailsMvi = projectDetailsViewModel.stubMvi(ProjectDetailsUiState())
        dailyActivityMvi = dailyActivityViewModel.stubMvi(DailyActivityUiState())
        syncInfoViewModel.stubMvi(SyncInfoUiState())
        settingsMvi = settingsViewModel.stubMvi(SETTINGS)
        fingerSelectionViewModel.stubMvi(FingerSelectionUiState())
        aboutMvi = aboutViewModel.stubMvi(AboutUiState())
        logoutSyncViewModel.stubMvi(LogoutSyncUiState())
        shell = DashboardShellHarness(composeTestRule)
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
    }

    @After
    fun tearDown() {
        if (::shell.isInitialized) shell.close()
    }

    // Main (sections 7.2, 8)

    @Test
    fun `signed in the shell shows the main screen with the cards and no nested Fragments`() {
        projectDetailsMvi.state.value = ProjectDetailsUiState(isLoaded = true, title = "Project", lastUser = "user")
        dailyActivityMvi.state.value = DailyActivityUiState(DailyActivityUiState.DailyActivityUi(1, 0, 0, "Today"))

        shell.launch()

        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals("Project")
        composeTestRule.onNodeWithTag(MainTags.SYNC_CARD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertIsDisplayed()
    }

    @Test
    fun `re-created view keeps the main entry without reloading`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true)
        shell.launch()
        val firstView = shell.fragment.requireView()

        shell.recreateView()

        assertThat(shell.fragment.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertIsDisplayed()
        // The only load is the ViewModel's init one: neither the shell nor the screen reloads, also not for a new view
        verify(exactly = 0) { mainViewModel.onAction(any()) }
    }

    // Section 5: the route collects the main state while the entry is STARTED, as the legacy repeatOnLifecycle(STARTED)
    @Test
    fun `main state is collected only while the screen is started`() {
        shell.launch()
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)

        shell.moveActivityTo(Lifecycle.State.CREATED)
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(0)

        shell.moveActivityTo(Lifecycle.State.RESUMED)
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // Overflow menu (CP-M1, CP-M6)

    @Test
    fun `privacy notice is not in the menu when consent is not required`() {
        mainMvi.state.value = MainUiState(isConsentRequired = false)
        shell.launch()

        shell.openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `privacy notice is in the menu when consent is required`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true)
        shell.launch()

        shell.openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `no consent state yet keeps the privacy notice in the menu`() {
        shell.launch()

        shell.openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertIsDisplayed()
    }

    // The privacy notice is another module's graph: XML navigation from the shell (action_dashboardFragment_to_privacy)
    @Test
    fun `privacy notice in the menu opens the privacy notice`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true)
        shell.launch()

        shell.openMenu()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).performClick()
        shell.idle()

        assertThat(shell.navController.currentDestination?.id).isEqualTo(PrivacyR.id.privacyNoticeFragment)
        assertThat(shell.navController.previousBackStackEntry?.destination?.id).isEqualTo(R.id.dashboardFragment)
    }

    // Settings is the host's Navigation 3 entry (CP-M6), so the XML destination does not change
    @Test
    fun `settings in the menu opens the settings screen`() {
        shell.launch()

        shell.openSettings()

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
    }

    // Rooted device overlay (CP-M4)

    @Test
    fun `rooted device shows the overlay below the toolbar`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true)

        shell.launch()

        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
    }

    @Test
    fun `rooted device state arriving after the screen is shown displays the overlay`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true)
        shell.launch()
        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertDoesNotExist()

        mainMvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true)
        shell.idle()

        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertIsDisplayed()
    }

    @Test
    fun `safe device keeps the overlay hidden`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = false)

        shell.launch()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertDoesNotExist()
    }

    // Cards inside the host (CP-P4, CP-D5): Load follows the MainKey entry's lifecycle, which follows the shell's view

    @Test
    fun `cards load when the entry resumes and again on every return to the screen`() {
        shell.launch()
        verifyCardLoads(times = 1)

        // Paused only (for example a dialog over the screen): no load
        shell.moveActivityTo(Lifecycle.State.STARTED)
        verifyCardLoads(times = 1)
        shell.moveActivityTo(Lifecycle.State.RESUMED)
        verifyCardLoads(times = 2)

        // Stopped (app in the background) and back
        shell.moveActivityTo(Lifecycle.State.CREATED)
        shell.moveActivityTo(Lifecycle.State.RESUMED)
        verifyCardLoads(times = 3)

        // Back from another module's destination: a new view and a new composition of the entry
        shell.recreateView()
        verifyCardLoads(times = 4)
    }

    // Back from a pushed entry: Main is composed again and resumes
    @Test
    fun `cards load again when main is back on top`() {
        shell.launch()
        shell.openSettings()
        verifyCardLoads(times = 1)

        composeTestRule.onNodeWithTag(SettingsTags.UP_BUTTON).performClick()
        shell.idle()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        verifyCardLoads(times = 2)
    }

    @Test
    fun `card state changes do not reload`() {
        shell.launch()
        verifyCardLoads(times = 1)

        projectDetailsMvi.state.value = ProjectDetailsUiState(isLoaded = true, title = "Project", lastUser = "user")
        dailyActivityMvi.state.value = DailyActivityUiState(DailyActivityUiState.DailyActivityUi(1, 2, 3, "Today"))
        shell.idle()

        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals("Project")
        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertIsDisplayed()
        verifyCardLoads(times = 1)
    }

    // Back (CP-M7, section 7.5)

    @Test
    fun `system back at main is not consumed by the host`() {
        shell.launch()

        assertThat(shell.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        shell.activity.onBackPressedDispatcher.onBackPressed()
        shell.idle()

        assertThat(shell.activity.isFinishing).isTrue()
    }

    // Section 7.5: back pops Settings first (Navigation 3), then falls through at the start entry
    @Test
    fun `system back with settings on top pops only the settings entry`() {
        shell.launch()
        shell.openSettings()

        assertThat(shell.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
        shell.activity.onBackPressedDispatcher.onBackPressed()
        shell.idle()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(shell.activity.isFinishing).isFalse()
        shell.assertXmlDestinationIsShell()
        assertThat(shell.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    // Settings: entries it opens (CP-T8, section 7.3)

    // The former `syncInfoFragment` destination is the host's `SyncInfoKey` entry
    @Test
    fun `settings sync information opens the standalone sync info screen`() {
        shell.launch()
        shell.openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performClick()
        shell.idle()

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
    }

    @Test
    fun `settings finger selection opens the finger selection screen`() {
        shell.launch()
        shell.openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).performClick()
        shell.idle()

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
        verify(exactly = 1) { fingerSelectionViewModel.onAction(FingerSelectionUiAction.Load) }
    }

    // About's version and device ID are the shell's injected values (FakeCoreModule), as the legacy AboutFragment's
    @Test
    fun `settings about opens the about screen with the injected version and device id`() {
        shell.launch()

        shell.openAbout()

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
        composeTestRule
            .onNodeWithTag(AboutTags.APP_VERSION_BUTTON)
            .assertTextEquals(context.getString(IDR.string.dashboard_preference_app_version_title), FakeCoreModule.PACKAGE_VERSION_NAME)
        composeTestRule
            .onNodeWithTag(AboutTags.DEVICE_ID_BUTTON)
            .assertTextEquals(context.getString(IDR.string.dashboard_preference_device_id_title), FakeCoreModule.DEVICE_ID)
    }

    // Settings: effects (CP-T5) and the password bridge (P2-D4, BR-7)

    @Test
    fun `settings password effect shows the password dialog with the language key`() {
        shell.launch()
        shell.openSettings()

        settingsMvi.effects.trySend(SettingsUiEffect.ShowPasswordDialog(PASSWORD, SettingsGatedAction.LANGUAGE))
        shell.idle()

        assertPasswordDialog(IDR.string.dashboard_password_lock_title_default, actionKey = SettingsGatedAction.LANGUAGE.key)
    }

    @Test
    fun `the correct password in the settings password dialog unlocks the language`() {
        shell.launch()
        shell.openSettings()
        settingsMvi.effects.trySend(SettingsUiEffect.ShowPasswordDialog(PASSWORD, SettingsGatedAction.LANGUAGE))
        shell.idle()

        enterSettingsPassword("9999")
        shell.idle()
        verify(exactly = 0) { settingsViewModel.onAction(ofType<SettingsUiAction.PasswordUnlocked>()) }

        enterSettingsPassword(PASSWORD)
        shell.idle()
        verify(exactly = 1) { settingsViewModel.onAction(SettingsUiAction.PasswordUnlocked(SettingsGatedAction.LANGUAGE)) }
        verify(exactly = 0) { aboutViewModel.onAction(ofType<AboutUiAction.PasswordUnlocked>()) }
    }

    // The registration follows the Fragment: after the shell's view is re-created (an XML round trip) the unlock still arrives once
    @Test
    fun `the settings password dialog still unlocks the language after the view is re-created`() {
        shell.launch()
        shell.openSettings()
        shell.recreateView()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        settingsMvi.effects.trySend(SettingsUiEffect.ShowPasswordDialog(PASSWORD, SettingsGatedAction.LANGUAGE))
        shell.idle()

        enterSettingsPassword(PASSWORD)
        shell.idle()

        verify(exactly = 1) { settingsViewModel.onAction(SettingsUiAction.PasswordUnlocked(SettingsGatedAction.LANGUAGE)) }
    }

    // P2-D7: a platform toast, as the legacy SettingsFragment
    @Test
    fun `settings configuration updated effect shows the toast`() {
        shell.launch()
        shell.openSettings()

        settingsMvi.effects.trySend(SettingsUiEffect.ConfigUpdated)
        shell.idle()

        assertThat(ShadowToast.shownToastCount()).isEqualTo(1)
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo(context.getString(IDR.string.dashboard_preference_update_config_finished))
        assertThat(ShadowToast.getLatestToast().duration).isEqualTo(Toast.LENGTH_SHORT)
    }

    // PC-51/52: the relaunch finishes the task and starts the dashboard again, as the legacy SettingsFragment
    @Test
    fun `settings relaunch effect finishes the activity and starts the dashboard`() {
        shell.launch()
        shell.openSettings()
        val hostActivity = shell.activity
        assertThat(hostActivity.isFinishing).isFalse()

        settingsMvi.effects.trySend(SettingsUiEffect.RelaunchApp)
        shell.idle()

        assertThat(hostActivity.isFinishing).isTrue()
        assertThat(shadowOf(hostActivity).nextStartedActivity.component?.className).isEqualTo(DashboardActivity::class.java.name)
    }

    // About: navigation (CP-A5, section 7.3), the device ID copy (CP-A2) and the password bridge (P2-D4, BR-7)

    // The former `action_aboutFragment_to_logout_navigation` is the host's `LogoutSyncKey` entry
    @Test
    fun `about logout sync effect opens the logout sync screen`() {
        shell.launch()

        shell.openLogoutSync(aboutMvi.effects)

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()
        assertThat(shell.fragment.childFragmentManager.fragments).isEmpty()
    }

    // The troubleshooting graph stays XML: the shell's action_dashboardFragment_to_troubleshooting
    @Test
    fun `about troubleshooting effect opens the troubleshooting destination`() {
        shell.launch()
        shell.openAbout()

        aboutMvi.effects.trySend(AboutUiEffect.NavigateToTroubleshooting)
        shell.idle()

        assertThat(shell.navController.currentDestination?.id).isEqualTo(TroubleshootingR.id.troubleshootingFragment)
        assertThat(shell.navController.currentDestination?.parent?.id).isEqualTo(TroubleshootingR.id.graph_troubleshooting)
        assertThat(shell.navController.previousBackStackEntry?.destination?.id).isEqualTo(R.id.dashboardFragment)
    }

    // Back from troubleshooting re-creates the shell's view: About is still on top
    @Test
    fun `about is still on top after a round trip to troubleshooting`() {
        shell.launch()
        shell.openAbout()
        aboutMvi.effects.trySend(AboutUiEffect.NavigateToTroubleshooting)
        shell.idle()

        shell.navController.popBackStack()
        shell.recreateView()

        shell.assertXmlDestinationIsShell()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
    }

    // CP-A2: the legacy short "Copied to clipboard" toast and the injected device ID on the clipboard; nothing sent to the ViewModel
    @Test
    fun `about device id copies the device id with the legacy toast`() {
        shell.launch()
        shell.openAbout()

        composeTestRule.onNodeWithTag(AboutTags.DEVICE_ID_BUTTON).performClick()
        shell.idle()

        assertThat(ShadowToast.shownToastCount()).isEqualTo(1)
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo(context.getString(IDR.string.dashboard_preference_copied_to_clipboard))
        assertThat(ShadowToast.getLatestToast().duration).isEqualTo(Toast.LENGTH_SHORT)
        val clip = checkNotNull((context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip)
        assertThat(clip.getItemAt(0).text.toString()).isEqualTo(FakeCoreModule.DEVICE_ID)
        assertThat(clip.description.label.toString()).isEqualTo(FakeCoreModule.DEVICE_ID)
        verify(exactly = 0) { aboutViewModel.onAction(any()) }
        shell.assertXmlDestinationIsShell()
    }

    // CP-A5: the About entry's password effect shows the settings password dialog on the shell's child FragmentManager, with the
    // default title and the gated action's key, as the legacy AboutFragment; the real dialog's correct password reaches the About
    // entry through the shell's bridge once (a wrong password unlocks nothing; the Settings entry gets nothing)
    @Test
    fun `the correct password in the about password dialog unlocks logout`() {
        assertAboutPasswordUnlock(AboutGatedAction.LOGOUT)
    }

    @Test
    fun `the correct password in the about password dialog unlocks troubleshooting`() {
        assertAboutPasswordUnlock(AboutGatedAction.TROUBLESHOOTING)
    }

    private fun assertAboutPasswordUnlock(action: AboutGatedAction) {
        shell.launch()
        shell.openAbout()

        aboutMvi.effects.trySend(AboutUiEffect.ShowPasswordDialog(PASSWORD, action))
        shell.idle()
        assertPasswordDialog(IDR.string.dashboard_password_lock_title_default, actionKey = action.key)

        enterSettingsPassword("9999")
        shell.idle()
        verify(exactly = 0) { aboutViewModel.onAction(ofType<AboutUiAction.PasswordUnlocked>()) }

        enterSettingsPassword(PASSWORD)
        shell.idle()
        verify(exactly = 1) { aboutViewModel.onAction(ofType<AboutUiAction.PasswordUnlocked>()) }
        verify(exactly = 1) { aboutViewModel.onAction(AboutUiAction.PasswordUnlocked(action)) }
        verify(exactly = 0) { settingsViewModel.onAction(ofType<SettingsUiAction.PasswordUnlocked>()) }
    }

    private fun assertPasswordDialog(
        titleRes: Int,
        actionKey: String?,
    ) {
        val dialog = checkNotNull(shell.fragment.childFragmentManager.findFragmentByTag(SettingsPasswordDialogFragment.TAG))
        assertThat(dialog.requireArguments().getInt("titleRes")).isEqualTo(titleRes)
        assertThat(dialog.requireArguments().getString("toMatch")).isEqualTo(PASSWORD)
        assertThat(dialog.requireArguments().getString("action")).isEqualTo(actionKey)
        onView(withText(titleRes)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    private fun verifyCardLoads(times: Int) {
        verify(exactly = times) { projectDetailsViewModel.onAction(ProjectDetailsUiAction.Load) }
        verify(exactly = times) { dailyActivityViewModel.onAction(DailyActivityUiAction.Load) }
    }

    private companion object {
        const val PASSWORD = "1234"
        val SETTINGS = SettingsUiState(isFingerprintSettingsVisible = true, languageCode = "en", languageOptions = listOf("en", "fr"))
    }
}
