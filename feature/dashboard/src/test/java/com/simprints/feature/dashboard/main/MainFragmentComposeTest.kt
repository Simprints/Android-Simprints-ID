package com.simprints.feature.dashboard.main

import android.app.Application
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.compose.installViewTreeOwnersOnNewActivities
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
import com.simprints.feature.dashboard.tools.di.FakeCoreModule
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
import org.robolectric.shadows.ShadowToast
import com.simprints.feature.consent.R as PrivacyR
import com.simprints.feature.login.R as LoginR
import com.simprints.feature.module.selector.R as ModuleSelectorR
import com.simprints.feature.troubleshooting.R as TroubleshootingR
import com.simprints.infra.resources.R as IDR

/**
 * Compose wiring of the [MainFragment] shell (handoff section 13.2, flag on): the Navigation 3 host with the `MainKey` entry,
 * the shell-owned sync info of the main card (`HostAttached` before collection, results on `mainFragment`, navigation, intents
 * and the login effect; moved here from SyncInfoFragmentComposeTest, which covered the nested panel of PR-2), the overflow menu
 * navigation, the rooted device overlay, the card `Load`s driven by the entry's lifecycle, and back not consumed at Main. Since
 * PR-7 the `SettingsKey` entry: pushed by the menu (the XML destination stays `mainFragment`), its navigation to the XML
 * destinations, its password dialog on the shell's child FragmentManager and the shell's unlock bridge (CP-T5, BR-7), the toast,
 * the relaunch, and back popping Settings when it is on top. Since PR-8 Settings' finger selection opens the `FingerSelectionKey`
 * entry (the XML destination stays `mainFragment`). Since PR-9 Settings' about opens the `AboutKey` entry (the XML destination
 * stays `mainFragment`) with the shell's injected version and device ID; its logout sync and troubleshooting effects navigate
 * to `logout_navigation` / `graph_troubleshooting` by destination ID, the device ID copy shows the legacy toast and fills the
 * clipboard, and its password dialog's `logout` / `troubleshooting` unlocks reach the About entry through the shell's bridge.
 * Mirrors MainFragmentTest, which covers the legacy layout with the flag off.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class MainFragmentComposeTest {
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

    // No scope or lifetime is asserted here (MainNavHostTest and MainNavRoundTripTest use real ViewModels per store)
    @BindValue
    @JvmField
    internal val settingsViewModel = mockk<SettingsViewModel>(relaxed = true)

    // As the Settings mock: no scope or lifetime is asserted here
    @BindValue
    @JvmField
    internal val fingerSelectionViewModel = mockk<FingerSelectionViewModel>(relaxed = true)

    // As the Settings mock: no scope or lifetime is asserted here
    @BindValue
    @JvmField
    internal val aboutViewModel = mockk<AboutViewModel>(relaxed = true)

    private lateinit var mainMvi: MviStubs<MainUiState, MainUiEffect>
    private lateinit var projectDetailsMvi: MviStubs<ProjectDetailsUiState, *>
    private lateinit var dailyActivityMvi: MviStubs<DailyActivityUiState, *>
    private lateinit var syncMvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>
    private lateinit var settingsMvi: MviStubs<SettingsUiState, SettingsUiEffect>
    private lateinit var aboutMvi: MviStubs<AboutUiState, AboutUiEffect>
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<HiltTestActivity>? = null
    private var viewTreeOwners: AutoCloseable? = null
    private lateinit var hostActivity: FragmentActivity
    private lateinit var fragment: MainFragment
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
        mainMvi = mainViewModel.stubMvi(MainUiState())
        projectDetailsMvi = projectDetailsViewModel.stubMvi(ProjectDetailsUiState())
        dailyActivityMvi = dailyActivityViewModel.stubMvi(DailyActivityUiState())
        syncMvi = syncInfoViewModel.stubMvi(SyncInfoUiState())
        settingsMvi = settingsViewModel.stubMvi(SETTINGS)
        fingerSelectionViewModel.stubMvi(FingerSelectionUiState())
        aboutMvi = aboutViewModel.stubMvi(AboutUiState())
        every { syncInfoViewModel.onAction(any<SyncInfoUiAction.HostAttached>()) } answers {
            collectorsAtHostAttached += syncMvi.state.subscriptionCount.value
        }
        navController = testNavController(R.navigation.graph_dashboard, R.id.mainFragment)
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        viewTreeOwners?.close()
    }

    // Shell (sections 7.2, 8)

    @Test
    fun `shell hosts the Compose main screen with the cards and no nested Fragments`() {
        projectDetailsMvi.state.value = ProjectDetailsUiState(isLoaded = true, title = "Project", lastUser = "user")
        dailyActivityMvi.state.value = DailyActivityUiState(DailyActivityUiState.DailyActivityUi(1, 0, 0, "Today"))

        launch()

        assertThat(fragment.requireView()).isInstanceOf(ComposeView::class.java)
        assertThat(fragment.childFragmentManager.fragments).isEmpty()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals("Project")
        composeTestRule.onNodeWithTag(MainTags.SYNC_CARD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertIsDisplayed()
    }

    @Test
    fun `main card shows the sync panel with the main card config`() {
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.STATUS_HEADER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.DETAILS_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.SECTION_FOOTER).assertExists()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.RECORDS_HEADER).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.COMBO_IMAGES_TO_UPLOAD).assertDoesNotExist()
    }

    @Test
    fun `shell attaches the main card sync info before any collection`() {
        launch()

        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        verify(exactly = 0) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = true)) }
        assertThat(collectorsAtHostAttached).containsExactly(0)
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    @Test
    fun `re-created view attaches again before collecting and keeps the main entry without reloading`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true)
        launch()
        val firstView = fragment.requireView()

        recreateView()

        assertThat(fragment.requireView()).isNotSameInstanceAs(firstView)
        assertThat(collectorsAtHostAttached).containsExactly(0, 0).inOrder()
        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertIsDisplayed()
        // The only load is the ViewModel's init one: neither the shell nor the screen reloads, also not for a new view
        verify(exactly = 0) { mainViewModel.onAction(any()) }
    }

    // Section 5: the route collects the main state while the entry is STARTED, as the legacy repeatOnLifecycle(STARTED)
    @Test
    fun `main state is collected only while the screen is started`() {
        launch()
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)

        checkNotNull(scenario).moveToState(Lifecycle.State.CREATED)
        idle()
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(0)

        checkNotNull(scenario).moveToState(Lifecycle.State.RESUMED)
        idle()
        assertThat(mainMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // Overflow menu (CP-M1, CP-M6)

    @Test
    fun `privacy notice is not in the menu when consent is not required`() {
        mainMvi.state.value = MainUiState(isConsentRequired = false)
        launch()

        openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `privacy notice is in the menu when consent is required`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true)
        launch()

        openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `no consent state yet keeps the privacy notice in the menu`() {
        launch()

        openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertIsDisplayed()
    }

    // Twin of MainFragmentTest's settings navigation: with the flag on Settings is the host's Navigation 3 entry (PR-7, CP-M6), so
    // the XML destination does not change
    @Test
    fun `settings in the menu opens the settings screen`() {
        launch()

        openSettings()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
        assertThat(fragment.childFragmentManager.fragments).isEmpty()
    }

    // Settings (PR-7): navigation out of the host (CP-T8, section 7.3), effects (CP-T5) and the password bridge (P2-D4, BR-7)

    @Test
    fun `settings sync information opens the standalone sync info screen`() {
        launch()
        openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performClick()
        idle()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.syncInfoFragment)
    }

    // PR-8 (CP-T8): Finger selection is the host's Navigation 3 entry, so the XML destination does not change; no nested Fragment
    @Test
    fun `settings finger selection opens the finger selection screen`() {
        launch()
        openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).performClick()
        idle()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(fragment.childFragmentManager.fragments).isEmpty()
        verify(exactly = 1) { fingerSelectionViewModel.onAction(FingerSelectionUiAction.Load) }
    }

    // PR-9 (CP-T8): About is the host's Navigation 3 entry, so the XML destination does not change; no nested Fragment. Its version
    // and device ID are the shell's injected values (FakeCoreModule), as the legacy AboutFragment's
    @Test
    fun `settings about opens the about screen with the injected version and device id`() {
        launch()

        openAbout()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.mainFragment)
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        assertThat(fragment.childFragmentManager.fragments).isEmpty()
        composeTestRule
            .onNodeWithTag(AboutTags.APP_VERSION_BUTTON)
            .assertTextEquals(context.getString(IDR.string.dashboard_preference_app_version_title), FakeCoreModule.PACKAGE_VERSION_NAME)
        composeTestRule
            .onNodeWithTag(AboutTags.DEVICE_ID_BUTTON)
            .assertTextEquals(context.getString(IDR.string.dashboard_preference_device_id_title), FakeCoreModule.DEVICE_ID)
    }

    // About (PR-9): navigation out of the host (CP-A5, section 7.3), the device ID copy (CP-A2) and the password bridge (P2-D4, BR-7)

    // The legacy `action_aboutFragment_to_logout_navigation`: the logout graph's start destination
    @Test
    fun `about logout sync effect opens the logout sync destination`() {
        launch()
        openAbout()

        aboutMvi.effects.trySend(AboutUiEffect.NavigateToLogoutSync)
        idle()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.logOutSyncFragment)
        assertThat(navController.currentDestination?.parent?.id).isEqualTo(R.id.logout_navigation)
    }

    // The legacy `action_aboutFragment_to_troubleshooting`: the troubleshooting graph's start destination
    @Test
    fun `about troubleshooting effect opens the troubleshooting destination`() {
        launch()
        openAbout()

        aboutMvi.effects.trySend(AboutUiEffect.NavigateToTroubleshooting)
        idle()

        assertThat(navController.currentDestination?.id).isEqualTo(TroubleshootingR.id.troubleshootingFragment)
        assertThat(navController.currentDestination?.parent?.id).isEqualTo(TroubleshootingR.id.graph_troubleshooting)
    }

    // CP-A2: the legacy short "Copied to clipboard" toast and the injected device ID on the clipboard; nothing sent to the ViewModel
    @Test
    fun `about device id copies the device id with the legacy toast`() {
        launch()
        openAbout()

        composeTestRule.onNodeWithTag(AboutTags.DEVICE_ID_BUTTON).performClick()
        idle()

        assertThat(ShadowToast.shownToastCount()).isEqualTo(1)
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo(context.getString(IDR.string.dashboard_preference_copied_to_clipboard))
        assertThat(ShadowToast.getLatestToast().duration).isEqualTo(Toast.LENGTH_SHORT)
        val clip = checkNotNull((context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip)
        assertThat(clip.getItemAt(0).text.toString()).isEqualTo(FakeCoreModule.DEVICE_ID)
        assertThat(clip.description.label.toString()).isEqualTo(FakeCoreModule.DEVICE_ID)
        verify(exactly = 0) { aboutViewModel.onAction(any()) }
        assertThat(navController.currentDestination?.id).isEqualTo(R.id.mainFragment)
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

    // Section 7.5: back pops Settings first (Navigation 3), then falls through at the start entry
    @Test
    fun `system back with settings on top pops only the settings entry`() {
        launch()
        openSettings()

        assertThat(hostActivity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
        hostActivity.onBackPressedDispatcher.onBackPressed()
        idle()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(hostActivity.isFinishing).isFalse()
        assertThat(navController.currentDestination?.id).isEqualTo(R.id.mainFragment)
        assertThat(hostActivity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    // CP-T5: the Settings entry's password effect shows the settings password dialog on the shell's child FragmentManager, with the
    // default title and the gated action's key, as the legacy SettingsFragment
    @Test
    fun `settings password effect shows the password dialog with the language key`() {
        launch()
        openSettings()

        settingsMvi.effects.trySend(SettingsUiEffect.ShowPasswordDialog(PASSWORD, SettingsGatedAction.LANGUAGE))
        idle()

        val dialog = checkNotNull(fragment.childFragmentManager.findFragmentByTag(SettingsPasswordDialogFragment.TAG))
        assertThat(dialog.requireArguments().getInt("titleRes")).isEqualTo(IDR.string.dashboard_password_lock_title_default)
        assertThat(dialog.requireArguments().getString("toMatch")).isEqualTo(PASSWORD)
        assertThat(dialog.requireArguments().getString("action")).isEqualTo(SettingsGatedAction.LANGUAGE.key)
        onView(withText(IDR.string.dashboard_password_lock_title_default)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    // P2-D4, BR-7 (PR-4 obligation): the shell's bridge registration. The real dialog on the shell's child FragmentManager reaches the
    // Settings entry, which unlocks the language once; a wrong password unlocks nothing.
    @Test
    fun `the correct password in the settings password dialog unlocks the language`() {
        launch()
        openSettings()
        settingsMvi.effects.trySend(SettingsUiEffect.ShowPasswordDialog(PASSWORD, SettingsGatedAction.LANGUAGE))
        idle()

        enterSettingsPassword("9999")
        idle()
        verify(exactly = 0) { settingsViewModel.onAction(ofType<SettingsUiAction.PasswordUnlocked>()) }

        enterSettingsPassword(PASSWORD)
        idle()
        verify(exactly = 1) { settingsViewModel.onAction(SettingsUiAction.PasswordUnlocked(SettingsGatedAction.LANGUAGE)) }
    }

    // The registration follows the view: after the shell's view is re-created (an XML round trip) the unlock still arrives once
    @Test
    fun `the settings password dialog still unlocks the language after the view is re-created`() {
        launch()
        openSettings()
        recreateView()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        settingsMvi.effects.trySend(SettingsUiEffect.ShowPasswordDialog(PASSWORD, SettingsGatedAction.LANGUAGE))
        idle()

        enterSettingsPassword(PASSWORD)
        idle()

        verify(exactly = 1) { settingsViewModel.onAction(SettingsUiAction.PasswordUnlocked(SettingsGatedAction.LANGUAGE)) }
    }

    // P2-D7: a platform toast, as the legacy SettingsFragment
    @Test
    fun `settings configuration updated effect shows the toast`() {
        launch()
        openSettings()

        settingsMvi.effects.trySend(SettingsUiEffect.ConfigUpdated)
        idle()

        assertThat(ShadowToast.shownToastCount()).isEqualTo(1)
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo(context.getString(IDR.string.dashboard_preference_update_config_finished))
        assertThat(ShadowToast.getLatestToast().duration).isEqualTo(Toast.LENGTH_SHORT)
    }

    // PC-51/52: the relaunch finishes the task and starts the dashboard again, as the legacy SettingsFragment
    @Test
    fun `settings relaunch effect finishes the activity and starts the dashboard`() {
        launch()
        openSettings()
        assertThat(hostActivity.isFinishing).isFalse()

        settingsMvi.effects.trySend(SettingsUiEffect.RelaunchApp)
        idle()

        assertThat(hostActivity.isFinishing).isTrue()
        assertThat(shadowOf(hostActivity).nextStartedActivity.component?.className).isEqualTo(DashboardActivity::class.java.name)
    }

    @Test
    fun `privacy notice in the menu opens the privacy notice`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true)
        launch()

        openMenu()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).performClick()
        idle()

        assertThat(navController.currentDestination?.id).isEqualTo(PrivacyR.id.privacyNoticeFragment)
    }

    // Rooted device overlay (CP-M4)

    @Test
    fun `rooted device shows the overlay below the toolbar`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true)

        launch()

        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
    }

    @Test
    fun `rooted device state arriving after the screen is shown displays the overlay`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true)
        launch()
        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertDoesNotExist()

        mainMvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true)
        idle()

        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertIsDisplayed()
    }

    @Test
    fun `safe device keeps the overlay hidden`() {
        mainMvi.state.value = MainUiState(isConsentRequired = true, isRootedDeviceDetected = false)

        launch()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertDoesNotExist()
    }

    // Cards inside the host (CP-P4, CP-D5): Load follows the MainKey entry's lifecycle, which follows the shell's view

    @Test
    fun `cards load when the entry resumes and again on every return to the screen`() {
        launch()
        verifyCardLoads(times = 1)

        // Paused only (for example a dialog over the screen): no load
        checkNotNull(scenario).moveToState(Lifecycle.State.STARTED)
        idle()
        verifyCardLoads(times = 1)
        checkNotNull(scenario).moveToState(Lifecycle.State.RESUMED)
        idle()
        verifyCardLoads(times = 2)

        // Stopped (app in the background) and back
        checkNotNull(scenario).moveToState(Lifecycle.State.CREATED)
        idle()
        checkNotNull(scenario).moveToState(Lifecycle.State.RESUMED)
        idle()
        verifyCardLoads(times = 3)

        // Back from another destination: a new view and a new composition of the entry
        recreateView()
        verifyCardLoads(times = 4)
    }

    @Test
    fun `card state changes do not reload`() {
        launch()
        verifyCardLoads(times = 1)

        projectDetailsMvi.state.value = ProjectDetailsUiState(isLoaded = true, title = "Project", lastUser = "user")
        dailyActivityMvi.state.value = DailyActivityUiState(DailyActivityUiState.DailyActivityUi(1, 2, 3, "Today"))
        idle()

        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals("Project")
        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertIsDisplayed()
        verifyCardLoads(times = 1)
    }

    // Main card sync info: collection (CP-S18), results (CP-S16), navigation and intents (CP-S3, CP-S6, CP-S13, CP-S19)

    @Test
    fun `main card collects only while the main screen is started and its view exists`() {
        launch()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)

        checkNotNull(scenario).moveToState(Lifecycle.State.CREATED)
        idle()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(0)

        checkNotNull(scenario).moveToState(Lifecycle.State.RESUMED)
        idle()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)

        fragment.parentFragmentManager.commitNow { detach(fragment) }
        idle()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(0)
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        idle()
        assertThat(syncMvi.state.subscriptionCount.value).isEqualTo(1)
    }

    @Test
    fun `module selection and login results on the main screen entry reach the shell's sync info after attaching`() {
        navController.seedNavigationResult(R.id.mainFragment, ModuleSelectorContract.DESTINATION, ModuleSelectorResult(isConfirmed = true))
        navController.seedNavigationResult(R.id.mainFragment, LoginContract.DESTINATION, LoginResult(isSuccess = true))

        launch()

        verifyOrder {
            syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false))
            syncInfoViewModel.onAction(SyncInfoUiAction.ModuleSelectionResultReceived(ModuleSelectorResult(isConfirmed = true)))
        }
        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.LoginResultReceived(LoginResult(isSuccess = true))) }
    }

    @Test
    fun `details link opens the standalone sync info screen`() {
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.DETAILS_BUTTON).performClick()
        idle()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.syncInfoFragment)
    }

    @Test
    fun `select modules button opens module selection`() {
        syncMvi.state.value =
            SyncInfoUiState(syncInfo = SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true)))
        launch()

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

    @Test
    fun `login effect navigates to login once with the login params`() {
        launch()

        sendLoginRequest()

        assertLoginNavigations(count = 1)
    }

    @Test
    fun `login effect sent while the main screen is stopped navigates once it starts again`() {
        launch()
        checkNotNull(scenario).moveToState(Lifecycle.State.CREATED)
        idle()
        sendLoginRequest()
        assertLoginNavigations(count = 0)

        checkNotNull(scenario).moveToState(Lifecycle.State.RESUMED)
        idle()

        assertLoginNavigations(count = 1)
    }

    // Back (CP-M7, section 7.5)

    @Test
    fun `system back at main is not consumed by the screen`() {
        launch()

        assertThat(hostActivity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        hostActivity.onBackPressedDispatcher.onBackPressed()
        idle()

        assertThat(hostActivity.isFinishing).isTrue()
    }

    // Like launchFragmentInHiltContainer, but keeps the scenario so the activity can be paused and stopped with the view kept.
    private fun launch() {
        val intent = Intent.makeMainActivity(ComponentName(context, HiltTestActivity::class.java))
        scenario = ActivityScenario.launch<HiltTestActivity>(intent).onActivity { activity ->
            val mainFragment = MainFragment()
            mainFragment.viewLifecycleOwnerLiveData.observeForever { owner ->
                if (owner != null) Navigation.setViewNavController(mainFragment.requireView(), navController)
            }
            activity.supportFragmentManager.commitNow { add(android.R.id.content, mainFragment) }
            hostActivity = activity
            fragment = mainFragment
        }
        idle()
    }

    // Destroys and re-creates the view while the Fragment (and its ViewModels) stays, as when going to another destination and
    // coming back (with time in between for the old collectors to finish).
    private fun recreateView() {
        fragment.parentFragmentManager.commitNow { detach(fragment) }
        idle()
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        idle()
    }

    private fun openMenu() {
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        idle()
    }

    private fun openSettings() {
        openMenu()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
    }

    private fun openAbout() {
        openSettings()
        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performScrollTo().performClick()
        idle()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
    }

    private fun assertAboutPasswordUnlock(action: AboutGatedAction) {
        launch()
        openAbout()

        aboutMvi.effects.trySend(AboutUiEffect.ShowPasswordDialog(PASSWORD, action))
        idle()
        val dialog = checkNotNull(fragment.childFragmentManager.findFragmentByTag(SettingsPasswordDialogFragment.TAG))
        assertThat(dialog.requireArguments().getInt("titleRes")).isEqualTo(IDR.string.dashboard_password_lock_title_default)
        assertThat(dialog.requireArguments().getString("toMatch")).isEqualTo(PASSWORD)
        assertThat(dialog.requireArguments().getString("action")).isEqualTo(action.key)
        onView(withText(IDR.string.dashboard_password_lock_title_default)).inRoot(isDialog()).check(matches(isDisplayed()))

        enterSettingsPassword("9999")
        idle()
        verify(exactly = 0) { aboutViewModel.onAction(ofType<AboutUiAction.PasswordUnlocked>()) }

        enterSettingsPassword(PASSWORD)
        idle()
        verify(exactly = 1) { aboutViewModel.onAction(ofType<AboutUiAction.PasswordUnlocked>()) }
        verify(exactly = 1) { aboutViewModel.onAction(AboutUiAction.PasswordUnlocked(action)) }
        verify(exactly = 0) { settingsViewModel.onAction(ofType<SettingsUiAction.PasswordUnlocked>()) }
    }

    private fun verifyCardLoads(times: Int) {
        verify(exactly = times) { projectDetailsViewModel.onAction(ProjectDetailsUiAction.Load) }
        verify(exactly = times) { dailyActivityViewModel.onAction(DailyActivityUiAction.Load) }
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
        val SETTINGS = SettingsUiState(isFingerprintSettingsVisible = true, languageCode = "en", languageOptions = listOf("en", "fr"))
        val LOGIN_PARAMS = LoginParams(projectId = "projectId", userId = TokenizableString.Raw("userId"))
    }
}
