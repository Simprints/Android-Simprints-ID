package com.simprints.feature.dashboard.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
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
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import com.simprints.testtools.hilt.HiltTestActivity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import io.mockk.mockk
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Main Navigation 3 host (handoff sections 7.2, 7.5, 13.1): the start entry is the main screen wired to the shell's actions
 * and sync card slot, with its ViewModels from `hiltViewModel()` in the entry (BR-6); back at the start entry is not handled by
 * the host (CP-M7); the menu's Settings pushes the Settings entry (PR-7, CP-M6), whose up and back pop it, with its own
 * `SettingsViewModel` cleared when it is popped (section 7.4); pushes, pops and the Settings entry's XML exits act only while their
 * own entry is on top; the Settings entry's effects reach the shell and the shell's unlocks reach the entry (CP-T5, P2-D4); the back
 * stack and the entries' saved state are restored (StateRestorationTester). Since PR-8 Settings' "View default fingers" pushes the
 * Finger selection entry (CP-T8), whose up and back pop it back to Settings (CP-F5), with its own `FingerSelectionViewModel`
 * (loaded once per entry, CP-F4; cleared when it is popped). Since PR-9 Settings' "About" pushes the About entry (CP-T8), whose up
 * and back pop it back to Settings (CP-A6), with its own `AboutViewModel` (cleared when it is popped); its effects reach the shell
 * and the shell's `logout` / `troubleshooting` unlocks reach it (CP-A5, P2-D4). XML round trips, rotation and process death are in
 * MainNavRoundTripTest.
 *
 * The Settings, Finger selection and About ViewModels are real, one per entry (TestSettingsViewModelModule,
 * TestFingerSelectionViewModelModule, TestAboutViewModelModule), so the test sees which instance each entry gets; a `@BindValue`
 * would hand every ViewModel store the same instance and hide a scope change (PR-5 test rule).
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class MainNavHostTest {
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

    private val settingsViewModels = TestSettingsViewModels()
    private val fingerSelectionViewModels = TestFingerSelectionViewModels()
    private val aboutViewModels = TestAboutViewModels()
    private val shellCalls = mutableListOf<String>()
    private val settingsUnlocks = Channel<SettingsGatedAction>(Channel.BUFFERED)
    private val aboutUnlocks = Channel<AboutGatedAction>(Channel.BUFFERED)
    private val actions = MainShellActions(
        onPrivacyNotice = { shellCalls += "privacy" },
        settings = SettingsShellActions(
            onOpenSyncInfo = { shellCalls += "syncInfo" },
            onShowPasswordDialog = { password, key -> shellCalls += "password:$password:$key" },
            onConfigUpdated = { shellCalls += "configUpdated" },
            onRelaunchApp = { shellCalls += "relaunch" },
        ),
        settingsUnlocks = settingsUnlocks.receiveAsFlow(),
        about = AboutShellActions(
            packageVersionName = VERSION,
            deviceId = DEVICE_ID,
            onShowPasswordDialog = { password, key -> shellCalls += "password:$password:$key" },
            onNavigateToLogoutSync = { shellCalls += "logoutSync" },
            onNavigateToTroubleshooting = { shellCalls += "troubleshooting" },
            onCopyDeviceId = { shellCalls += "copyDeviceId" },
        ),
        aboutUnlocks = aboutUnlocks.receiveAsFlow(),
    )

    init {
        current = this
    }

    @Before
    fun setUp() {
        hiltRule.inject()
        mainViewModel.stubMvi(MainUiState(isConsentRequired = true))
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState(isLoaded = true, title = "Project", lastUser = "user"))
        dailyActivityViewModel.stubMvi(DailyActivityUiState(DailyActivityUiState.DailyActivityUi(1, 2, 3, "Today")))
    }

    @Test
    fun `start entry is the main screen with the shell's sync card`() {
        setHost()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag(SYNC_SLOT) and hasAnyAncestor(hasTestTag(MainTags.SYNC_CARD))).assertIsDisplayed()
        assertThat(settingsViewModels.created).isEmpty()
    }

    @Test
    fun `privacy notice in the menu calls the shell's navigation`() {
        setHost()

        openMenu()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).performClick()

        assertThat(shellCalls).containsExactly("privacy")
    }

    // CP-M6 (PR-7): Settings is the host's entry, not the shell's XML navigation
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

    // Section 7.5: only the start entry, so back falls through to the Fragment / Activity
    @Test
    fun `back at the start entry is not handled by the host`() {
        setHost()

        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertThat(composeTestRule.activity.isFinishing).isTrue()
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

    // A second tap on the leaving Settings screen pops nothing more (the start entry stays: an empty back stack would crash)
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

    // CP-T8: sync information leaves the host through the shell (XML destination)
    @Test
    fun `settings row for sync information calls the shell's navigation`() {
        setHost()
        openSettings()

        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performClick()

        assertThat(shellCalls).containsExactly("syncInfo")
    }

    // A tap on a row of the leaving Settings screen navigates nowhere (no shell call, no Finger selection or About pushed onto Main),
    // as the legacy navigateSafely from a destination that is no longer current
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

    // Finger selection entry (PR-8)

    // CP-T8: Settings' "View default fingers" is the host's entry, not the shell's XML navigation; CP-F4: it loads once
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

    // CP-F5: up and back pop back to Settings (the legacy `popBackStack()` and back), and popping clears the entry's ViewModel;
    // a new visit gets a new one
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

    // As the legacy navigateSafely: a second tap before the screen changed pushes nothing more, and a second up pops only Finger
    // selection (Settings stays)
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

    // H2 for the Finger selection entry (host level; rotation in MainNavRoundTripTest): the pushed entry and its list position are
    // part of the saved state. A small window, so the list scrolls.
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `finger selection on top and its list position are restored, and back still returns to settings`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openSettings()
        openFingerSelection()
        composeTestRule
            .onNodeWithTag(FingerSelectionTags.CONTENT)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        composeTestRule.waitForIdle()
        val scrolled = scroll(FingerSelectionTags.CONTENT)
        assertThat(scrolled).isGreaterThan(0f)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(FingerSelectionTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnSettings()
    }

    // About entry (PR-9)

    // CP-T8: Settings' "About" is the host's entry, not the shell's XML navigation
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

    // CP-A6: up and back pop back to Settings (the legacy `popBackStack()` and back), and popping clears the entry's ViewModel; a
    // new visit gets a new one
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

    // As the legacy navigateSafely: a second tap before the screen changed pushes nothing more, and a second up pops only About
    // (Settings stays)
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

    // CP-A5: the About ViewModel's effects reach the shell (password dialog with the action's key, troubleshooting after five
    // sync and search taps), and the shell's unlocks reach the About entry (P2-D4: the logout unlock opens the logout sync)
    @Test
    fun `about effects reach the shell and a logout unlock from the shell reaches the about entry`() {
        aboutViewModels.settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openSettings()
        openAbout()

        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertThat(shellCalls).containsExactly("password:$PASSWORD:${AboutGatedAction.LOGOUT.key}")

        aboutUnlocks.trySend(AboutGatedAction.LOGOUT)
        composeTestRule.waitForIdle()
        assertThat(shellCalls).containsExactly("password:$PASSWORD:${AboutGatedAction.LOGOUT.key}", "logoutSync").inOrder()
    }

    // About's navigation out of the host acts only while About is on top: an unlock that arrives after About was popped (the
    // entry leaving during the transition) navigates nowhere, as the legacy navigateSafely from a destination that is no longer
    // current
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

    // A gated About action tapped on the leaving About screen opens no password dialog: its unlock would wait in the shell's bridge
    // and the next About visit would act on it (PR-9 review). Legacy: the dialog died with AboutFragment.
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

    // H2 for the About entry (host level; rotation in MainNavRoundTripTest): the pushed entry and its scroll position are part of
    // the saved state. A small window, so the list scrolls.
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `about on top and its scroll position are restored, and back still returns to settings`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openSettings()
        openAbout()
        composeTestRule
            .onNodeWithTag(AboutTags.CONTENT)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        composeTestRule.waitForIdle()
        val scrolled = scroll(AboutTags.CONTENT)
        assertThat(scrolled).isGreaterThan(0f)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(AboutTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnSettings()
    }

    @Test
    fun `back stack and the main entry's saved state are restored`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        composeTestRule
            .onNodeWithTag(MainTags.CARDS)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        composeTestRule.waitForIdle()
        val scrolled = scroll(MainTags.CARDS)
        assertThat(scrolled).isGreaterThan(0f)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(MainTags.CARDS)).isEqualTo(scrolled)
    }

    // H2 (host level; rotation and process death in MainNavRoundTripTest): the pushed entry is part of the saved back stack.
    // A small window, so the Settings list scrolls.
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `settings on top and its saved state are restored, and back still returns to main`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openSettings()
        composeTestRule
            .onNodeWithTag(SettingsTags.CONTENT)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        composeTestRule.waitForIdle()
        val scrolled = scroll(SettingsTags.CONTENT)
        assertThat(scrolled).isGreaterThan(0f)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(SettingsTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnMain()
    }

    private fun setHost() {
        composeTestRule.setContent { HostContent() }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun HostContent() {
        SimComposeRoot {
            MainNavHost(
                actions = actions,
                // Taller than the screen, so the main column scrolls
                syncInfoCard = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1200.dp)
                            .testTag(SYNC_SLOT),
                    )
                },
            )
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

    private fun assertOnSettings() {
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertDoesNotExist()
    }

    private fun assertOnMain() {
        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertDoesNotExist()
        // Only the start entry is left: back is not handled by the host any more
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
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

    private fun scroll(tag: String): Float = composeTestRule
        .onNodeWithTag(tag)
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

    private companion object {
        const val SYNC_SLOT = "test_sync_slot"
        const val PASSWORD = "1234"
        const val VERSION = "2026.4.0"
        const val DEVICE_ID = "0123456789abcdef"

        lateinit var current: MainNavHostTest
    }
}
