package com.simprints.feature.dashboard.settings.about

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.ManualLifecycleOwner
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.assertCollectors
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.compose.exposesTagsAsResourceIds
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.feature.dashboard.compose.touchOutsideDialog
import com.simprints.feature.dashboard.screenshots.compose.EXPANDED
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/**
 * About content and route (handoff sections 4.8, 5.6, 11, 13.1; expedited PR-9 profile): the preference list of
 * `preference_about.xml` with its XML defaults (CP-A1), the summaries (O-14), the clicks (CP-A2, CP-A3), the state-driven logout
 * confirmation dialog (CP-A4, a `MaterialAlertDialogBuilder` dialog), the route's effects and password unlocks (CP-A5), insets, the
 * landscape and expanded layouts (section 11.3) and the route's collection while STARTED. The preference row metrics are the
 * foundation's (F13, `SimPreferenceMetricsTest`); here the screen-specific layout: rows in order below the toolbar, texts after the
 * reserved icon frame. The last tests run the route with a real [AboutViewModel] (troubleshooting counter, logout flows).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class AboutScreenTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = mockk<AboutViewModel>(relaxed = true)
    private lateinit var mvi: MviStubs<AboutUiState, AboutUiEffect>

    private val actions = mutableListOf<AboutUiAction>()
    private val shellCalls = mutableListOf<String>()
    private var upClicks = 0
    private var state by mutableStateOf(AboutUiState())

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(AboutUiState())
    }

    // CP-A1

    @Test
    fun `toolbar shows the about title with up, which calls only the up lambda`() {
        setContent(FINGERPRINT)

        composeTestRule
            .onNode(hasText(string(IDR.string.dashboard_settings_about_title)) and hasAnyAncestor(hasTestTag(AboutTags.TOOLBAR)))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(AboutTags.UP_BUTTON).assertHasClickAction().performClick()

        assertThat(upClicks).isEqualTo(1)
        assertThat(actions).isEmpty()
        assertThat(shellCalls).isEmpty()
    }

    @Test
    fun `preferences are listed in the legacy order with their titles and summaries`() {
        setContent(FINGERPRINT)

        val rows = listOf(
            AboutTags.APP_VERSION_BUTTON to listOf(string(IDR.string.dashboard_preference_app_version_title), VERSION),
            AboutTags.DEVICE_ID_BUTTON to listOf(string(IDR.string.dashboard_preference_device_id_title), DEVICE_ID),
            AboutTags.SCANNER_VERSION_BUTTON to listOf(string(IDR.string.dashboard_preference_scanner_version_title), SCANNER_VERSION),
            AboutTags.SYNC_AND_SEARCH_BUTTON to listOf(
                string(IDR.string.dashboard_preference_sync_and_search_title),
                "Project Sync - Module Search",
            ),
            AboutTags.LOGOUT_BUTTON to listOf(string(IDR.string.dashboard_preference_logout_title)),
        )
        rows.forEach { (tag, texts) -> composeTestRule.onNodeWithTag(tag).assertTextEquals(*texts.toTypedArray()) }
        // One below the other, from the toolbar, without gaps (no categories on this screen)
        assertDp(bounds(AboutTags.APP_VERSION_BUTTON).top, bounds(AboutTags.TOOLBAR).bottom)
        rows.map { (tag, _) -> bounds(tag) }.zipWithNext().forEach { (above, below) -> assertDp(below.top, above.bottom) }
        // The legacy rows reserve the 56dp icon frame on this screen (sw393dp): every title and summary starts 72dp in
        listOf(string(IDR.string.dashboard_preference_app_version_title), VERSION, string(IDR.string.dashboard_preference_logout_title))
            .forEach { text -> assertDp(textLeft(text), 72.dp) }
    }

    // D-3: before the first value the rows keep their XML defaults (scanner version hidden, no sync and search summary)
    @Test
    fun `nothing loaded yet keeps every preference at its xml default`() {
        setContent(AboutUiState())

        composeTestRule.onNodeWithTag(AboutTags.APP_VERSION_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_app_version_title),
            VERSION,
        )
        composeTestRule.onNodeWithTag(AboutTags.DEVICE_ID_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_device_id_title),
            DEVICE_ID,
        )
        composeTestRule.onNodeWithTag(AboutTags.SCANNER_VERSION_BUTTON).assertDoesNotExist()
        composeTestRule
            .onNodeWithTag(AboutTags.SYNC_AND_SEARCH_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_preference_sync_and_search_title))
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `scanner version follows the fingerprint modality and shows the last scanner version when known`() {
        setContent(FINGERPRINT.copy(isScannerVersionVisible = false))
        composeTestRule.onNodeWithTag(AboutTags.SCANNER_VERSION_BUTTON).assertDoesNotExist()

        state = FINGERPRINT.copy(lastScannerVersion = null)
        composeTestRule.waitForIdle()
        composeTestRule
            .onNodeWithTag(AboutTags.SCANNER_VERSION_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_preference_scanner_version_title))
    }

    // O-14: the untranslated template, each name lower-cased and capitalised ("CommCare" → "Commcare")
    @Test
    fun `sync and search summary is the legacy english template`() {
        setContent(FINGERPRINT.copy(syncAndSearchConfig = SyncAndSearchConfig(sync = "CommCare", search = "USER")))

        composeTestRule.onNodeWithTag(AboutTags.SYNC_AND_SEARCH_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_sync_and_search_title),
            "Commcare Sync - User Search",
        )
    }

    // CP-A2, CP-A3; O-15: App Version and Scanner Version are selectable rows without a listener
    @Test
    fun `clicks send the troubleshooting and logout actions and device id calls the copy`() {
        setContent(FINGERPRINT)

        composeTestRule.onNodeWithTag(AboutTags.APP_VERSION_BUTTON).assertHasClickAction().performClick()
        composeTestRule.onNodeWithTag(AboutTags.DEVICE_ID_BUTTON).performClick()
        composeTestRule.onNodeWithTag(AboutTags.SCANNER_VERSION_BUTTON).assertHasClickAction().performClick()
        composeTestRule.onNodeWithTag(AboutTags.SYNC_AND_SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performClick()

        assertThat(actions).containsExactly(AboutUiAction.TroubleshootingClicked, AboutUiAction.LogoutClicked).inOrder()
        assertThat(shellCalls).containsExactly("copyDeviceId")
        assertThat(upClicks).isEqualTo(0)
    }

    // CP-A4

    @Test
    fun `no confirmation dialog while the state hides it`() {
        setContent(FINGERPRINT)

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `confirmation dialog shows the legacy title, message and buttons with the title as its pane title`() {
        setContent(CONFIRMATION)

        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_CONFIRMATION_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(IDR.string.dashboard_logout_confirmation_message)).assertIsDisplayed()
        composeTestRule
            .onNode(
                hasText(string(IDR.string.dashboard_logout_confirmation_title)) and
                    hasAnyAncestor(hasTestTag(AboutTags.LOGOUT_CONFIRMATION_DIALOG)),
            ).assertIsDisplayed()
        composeTestRule
            .onNodeWithTag(AboutTags.DIALOG_LOG_OUT_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_log_out_button).uppercase())
        composeTestRule
            .onNodeWithTag(AboutTags.DIALOG_CANCEL_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_cancel_button).uppercase())
        // The dialog pane is announced by its title, as the legacy `AlertController.setTitle` (window title)
        composeTestRule
            .onNodeWithTag(AboutTags.LOGOUT_CONFIRMATION_DIALOG)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, string(IDR.string.dashboard_logout_confirmation_title)))
        // Negative button before the positive one, as MaterialAlertDialogBuilder lays them out; 88dp Material dialog buttons
        assertThat(bounds(AboutTags.DIALOG_CANCEL_BUTTON).right).isAtMost(bounds(AboutTags.DIALOG_LOG_OUT_BUTTON).left)
        listOf(AboutTags.DIALOG_LOG_OUT_BUTTON, AboutTags.DIALOG_CANCEL_BUTTON).forEach { tag ->
            assertThat((bounds(tag).right - bounds(tag).left).value).isWithin(0.5f).of(88f)
        }
        assertThat(actions).isEmpty()
    }

    @Test
    fun `tags are exposed as resource IDs for Appium, also in the dialog window`() {
        setContent(CONFIRMATION)

        composeTestRule
            .onNode(hasTestTag(AboutTags.LOGOUT_CONFIRMATION_DIALOG) and exposesTagsAsResourceIds())
            .assertExists()
        composeTestRule.onNode(hasTestTag(AboutTags.DIALOG_LOG_OUT_BUTTON) and hasClickAction()).assertExists()
        composeTestRule.onNode(hasTestTag(AboutTags.DIALOG_CANCEL_BUTTON) and hasClickAction()).assertExists()
        assertThat(
            listOf(
                AboutTags.TOOLBAR,
                AboutTags.UP_BUTTON,
                AboutTags.CONTENT,
                AboutTags.APP_VERSION_BUTTON,
                AboutTags.DEVICE_ID_BUTTON,
                AboutTags.SCANNER_VERSION_BUTTON,
                AboutTags.SYNC_AND_SEARCH_BUTTON,
                AboutTags.LOGOUT_BUTTON,
                AboutTags.LOGOUT_CONFIRMATION_DIALOG,
                AboutTags.DIALOG_LOG_OUT_BUTTON,
                AboutTags.DIALOG_CANCEL_BUTTON,
            ),
        ).containsExactly(
            "about_lbl_toolbar",
            "about_btn_up",
            "about_lbl_content",
            "about_btn_app_version",
            "about_btn_device_id",
            "about_btn_scanner_version",
            "about_btn_sync_and_search",
            "about_btn_logout",
            "about_lbl_logout_confirmation_dialog",
            "about_btn_dialog_log_out",
            "about_btn_dialog_cancel",
        ).inOrder()
    }

    @Test
    fun `dialog log out sends logout confirmed and nothing else`() {
        setContent(CONFIRMATION)

        composeTestRule.onNodeWithTag(AboutTags.DIALOG_LOG_OUT_BUTTON).performClick()

        assertThat(actions).containsExactly(AboutUiAction.LogoutConfirmed)
    }

    @Test
    fun `dialog cancel, back and a touch outside report the dismissal and a touch inside does not`() {
        setContent(CONFIRMATION)
        composeTestRule.onNodeWithTag(AboutTags.DIALOG_CANCEL_BUTTON).performClick()
        assertThat(actions).containsExactly(AboutUiAction.LogoutConfirmationDismissed)

        Espresso.pressBack()
        composeTestRule.waitForIdle()
        assertThat(actions).hasSize(2)

        composeTestRule.onNodeWithText(string(IDR.string.dashboard_logout_confirmation_message)).performClick()
        composeTestRule.waitForIdle()
        assertThat(actions).hasSize(2)
        touchOutsideDialog()
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(
            AboutUiAction.LogoutConfirmationDismissed,
            AboutUiAction.LogoutConfirmationDismissed,
            AboutUiAction.LogoutConfirmationDismissed,
        )
    }

    // StateDrivenDialog: hidden by the state (after logout confirmed), not by the user, so nothing is reported
    @Test
    fun `dialog follows the state and a state hide reports nothing`() {
        setContent(FINGERPRINT)

        state = CONFIRMATION
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_CONFIRMATION_DIALOG).assertIsDisplayed()

        state = FINGERPRINT
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        assertThat(actions).isEmpty()
    }

    // Insets (section 11.2)

    @Test
    fun `content stays inside the system bars`() {
        setContent(FINGERPRINT)
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(AboutTags.TOOLBAR)
        val content = bounds(AboutTags.CONTENT)
        assertDp(toolbar.top, root.top)
        assertDp(toolbar.bottom, root.top + TEST_STATUS_BAR_HEIGHT + 56.dp)
        assertDp(content.top, toolbar.bottom)
        assertDp(content.bottom, root.bottom - TEST_NAVIGATION_BAR_HEIGHT)
    }

    // Section 11.3

    @Test
    fun `phone landscape keeps the legacy full width and every row is reachable`() {
        setContent(FINGERPRINT, size = DpSize(891.dp, 300.dp))

        assertDp(bounds(AboutTags.APP_VERSION_BUTTON).left, 0.dp)
        assertDp(bounds(AboutTags.APP_VERSION_BUTTON).right, 891.dp)
        listOf(
            AboutTags.APP_VERSION_BUTTON,
            AboutTags.DEVICE_ID_BUTTON,
            AboutTags.SCANNER_VERSION_BUTTON,
            AboutTags.SYNC_AND_SEARCH_BUTTON,
            AboutTags.LOGOUT_BUTTON,
        ).forEach { tag -> composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed() }
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performClick()
        assertThat(actions).containsExactly(AboutUiAction.LogoutClicked)
    }

    @Test
    fun `expanded layout centres the list at most 500dp wide`() {
        setContent(FINGERPRINT, size = DpSize(1280.dp, 800.dp), layout = ContentWidthLayout.Constrained)

        val appVersion = bounds(AboutTags.APP_VERSION_BUTTON)
        assertDp(appVersion.left, 390.dp)
        assertDp(appVersion.right, 890.dp)
        assertDp(bounds(AboutTags.LOGOUT_BUTTON).left, 390.dp)
        // The whole width still scrolls (the scroll container is not constrained)
        assertDp(bounds(AboutTags.CONTENT).right - bounds(AboutTags.CONTENT).left, 1280.dp)
    }

    // Route (section 5.6)

    @Test
    fun `route renders the view model state and sends the clicks`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))
        composeTestRule.onNodeWithTag(AboutTags.SCANNER_VERSION_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(AboutTags.APP_VERSION_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_app_version_title),
            VERSION,
        )
        composeTestRule.onNodeWithTag(AboutTags.DEVICE_ID_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_device_id_title),
            DEVICE_ID,
        )

        mvi.state.value = CONFIRMATION
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(AboutTags.DIALOG_LOG_OUT_BUTTON).performClick()
        verify(exactly = 1) { viewModel.onAction(AboutUiAction.LogoutConfirmed) }

        mvi.state.value = FINGERPRINT
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(AboutTags.SCANNER_VERSION_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(AboutTags.SYNC_AND_SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(AboutTags.DEVICE_ID_BUTTON).performClick()
        verify(exactly = 1) { viewModel.onAction(AboutUiAction.TroubleshootingClicked) }
        verify(exactly = 1) { viewModel.onAction(AboutUiAction.LogoutClicked) }
        assertThat(shellCalls).containsExactly("copyDeviceId")
    }

    // The ViewModel loads from its init (the legacy Fragment sent nothing on start or resume): the route sends nothing by itself
    @Test
    fun `route up calls only the navigate up lambda and the route sends no load`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED)
        setRoute(lifecycleOwner)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)

        composeTestRule.onNodeWithTag(AboutTags.UP_BUTTON).performClick()

        assertThat(upClicks).isEqualTo(1)
        assertThat(shellCalls).isEmpty()
        verify(exactly = 0) { viewModel.onAction(any()) }
    }

    // CP-A5: the effects reach the shell, each once
    @Test
    fun `route passes the effects to the shell`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        mvi.effects.trySend(AboutUiEffect.ShowPasswordDialog(PASSWORD, AboutGatedAction.LOGOUT))
        mvi.effects.trySend(AboutUiEffect.ShowPasswordDialog(PASSWORD, AboutGatedAction.TROUBLESHOOTING))
        mvi.effects.trySend(AboutUiEffect.NavigateToLogoutSync)
        mvi.effects.trySend(AboutUiEffect.NavigateToTroubleshooting)
        composeTestRule.waitForIdle()

        assertThat(shellCalls)
            .containsExactly("password:$PASSWORD:logout", "password:$PASSWORD:troubleshooting", "logoutSync", "troubleshooting")
            .inOrder()
    }

    // P2-D4: each unlock from the shell's bridge is PasswordUnlocked with its action, once
    @Test
    fun `password unlocks reach the view model once each`() {
        val unlocks = Channel<AboutGatedAction>(Channel.BUFFERED)
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED), passwordUnlocks = unlocks.receiveAsFlow())

        unlocks.trySend(AboutGatedAction.LOGOUT)
        unlocks.trySend(AboutGatedAction.TROUBLESHOOTING)
        composeTestRule.waitForIdle()

        verify(exactly = 1) { viewModel.onAction(AboutUiAction.PasswordUnlocked(AboutGatedAction.LOGOUT)) }
        verify(exactly = 1) { viewModel.onAction(AboutUiAction.PasswordUnlocked(AboutGatedAction.TROUBLESHOOTING)) }
    }

    // BR-7: an unlock that arrives while the entry is stopped waits in the bridge's buffer and is delivered once it starts
    @Test
    fun `password unlock sent while stopped reaches the view model once started`() {
        val unlocks = Channel<AboutGatedAction>(Channel.BUFFERED)
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        setRoute(lifecycleOwner, passwordUnlocks = unlocks.receiveAsFlow())

        unlocks.trySend(AboutGatedAction.LOGOUT)
        composeTestRule.waitForIdle()
        verify(exactly = 0) { viewModel.onAction(ofType<AboutUiAction.PasswordUnlocked>()) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        verify(exactly = 1) { viewModel.onAction(AboutUiAction.PasswordUnlocked(AboutGatedAction.LOGOUT)) }
    }

    @Test
    fun `route collects state, effects and unlocks only while started and composed`() {
        val effects = MutableSharedFlow<AboutUiEffect>()
        val unlocks = MutableSharedFlow<AboutGatedAction>()
        every { viewModel.uiEffect } returns effects
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner, passwordUnlocks = unlocks) { isComposed }
        assertCollectors(0, mvi.state, effects, unlocks)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        assertCollectors(1, mvi.state, effects, unlocks)
        mvi.state.value = FINGERPRINT
        composeTestRule.onNodeWithTag(AboutTags.SCANNER_VERSION_BUTTON).assertIsDisplayed()

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        assertCollectors(0, mvi.state, effects, unlocks)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        assertCollectors(1, mvi.state, effects, unlocks)

        isComposed = false
        composeTestRule.waitForIdle()
        assertCollectors(0, mvi.state, effects, unlocks)
    }

    // Section 11.3: the route reads the window size class (Pixel 5 portrait: full width)
    @Test
    fun `route lays the list out for the window`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        assertDp(bounds(AboutTags.APP_VERSION_BUTTON).left, root.left)
        assertDp(bounds(AboutTags.APP_VERSION_BUTTON).right, root.right)
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `route constrains the list on an expanded window`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val middle = (root.left + root.right) / 2
        assertDp(bounds(AboutTags.APP_VERSION_BUTTON).left, middle - 250.dp)
        assertDp(bounds(AboutTags.APP_VERSION_BUTTON).right, middle + 250.dp)
    }

    // Real AboutViewModel (fake collaborators)

    @Test
    fun `with the real view model the loaded state is shown and five sync and search clicks open troubleshooting`() {
        val viewModels = TestAboutViewModels()
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED), viewModel = viewModels.create())
        composeTestRule.onNodeWithTag(AboutTags.SCANNER_VERSION_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_scanner_version_title),
            TestAboutViewModels.SCANNER_VERSION,
        )
        composeTestRule.onNodeWithTag(AboutTags.SYNC_AND_SEARCH_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_sync_and_search_title),
            TestAboutViewModels.SYNC_AND_SEARCH_SUMMARY,
        )

        repeat(4) { composeTestRule.onNodeWithTag(AboutTags.SYNC_AND_SEARCH_BUTTON).performClick() }
        composeTestRule.waitForIdle()
        assertThat(shellCalls).isEmpty()
        composeTestRule.onNodeWithTag(AboutTags.SYNC_AND_SEARCH_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertThat(shellCalls).containsExactly("troubleshooting")
    }

    @Test
    fun `with the real view model a confirmed logout with pending data opens the logout sync`() {
        val viewModels = TestAboutViewModels()
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED), viewModel = viewModels.create())

        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(AboutTags.DIALOG_LOG_OUT_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        assertThat(shellCalls).containsExactly("logoutSync")
        assertThat(viewModels.logouts).isEqualTo(0)
    }

    @Test
    fun `with the real view model logout asks for the password first and the unlock logs out without pending data`() {
        val viewModels = TestAboutViewModels().apply {
            settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
            hasPendingEvents = false
        }
        val unlocks = Channel<AboutGatedAction>(Channel.BUFFERED)
        setRoute(
            ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED),
            passwordUnlocks = unlocks.receiveAsFlow(),
            viewModel = viewModels.create(),
        )

        composeTestRule.onNodeWithTag(AboutTags.LOGOUT_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertThat(shellCalls).containsExactly("password:$PASSWORD:logout")
        composeTestRule.onNode(isDialog()).assertDoesNotExist()

        unlocks.trySend(AboutGatedAction.LOGOUT)
        composeTestRule.waitForIdle()
        assertThat(viewModels.logouts).isEqualTo(1)
        assertThat(shellCalls).containsExactly("password:$PASSWORD:logout")
    }

    private fun setContent(
        initial: AboutUiState,
        size: DpSize? = null,
        layout: ContentWidthLayout = ContentWidthLayout.FullWidth,
    ) {
        state = initial
        composeTestRule.setContent {
            if (size == null) {
                Screen(layout)
            } else {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { Screen(layout) }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun Screen(layout: ContentWidthLayout) {
        SimComposeRoot {
            AboutScreenContent(
                state = state,
                packageVersionName = VERSION,
                deviceId = DEVICE_ID,
                layout = layout,
                onNavigateUp = { upClicks++ },
                onCopyDeviceId = { shellCalls += "copyDeviceId" },
                onAction = { actions += it },
            )
        }
    }

    private fun setRoute(
        lifecycleOwner: ManualLifecycleOwner,
        passwordUnlocks: Flow<AboutGatedAction> = Channel<AboutGatedAction>().receiveAsFlow(),
        viewModel: AboutViewModel = this.viewModel,
        isComposed: () -> Boolean = { true },
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                SimComposeRoot {
                    if (isComposed()) {
                        AboutScreen(
                            onNavigateUp = { upClicks++ },
                            onNavigateToLogoutSync = { shellCalls += "logoutSync" },
                            actions = AboutShellActions(
                                packageVersionName = VERSION,
                                deviceId = DEVICE_ID,
                                onShowPasswordDialog = { password, key -> shellCalls += "password:$password:$key" },
                                onNavigateToTroubleshooting = { shellCalls += "troubleshooting" },
                                onCopyDeviceId = { shellCalls += "copyDeviceId" },
                                passwordUnlocks = passwordUnlocks,
                            ),
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun textLeft(text: String): Dp = composeTestRule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().left

    private companion object {
        const val PASSWORD = "1234"
        const val VERSION = "2026.4.0"
        const val DEVICE_ID = "0123456789abcdef"
        const val SCANNER_VERSION = "SP424242"

        val FINGERPRINT = AboutUiState(
            syncAndSearchConfig = SyncAndSearchConfig(sync = "PROJECT", search = "MODULE"),
            isScannerVersionVisible = true,
            lastScannerVersion = SCANNER_VERSION,
        )
        val CONFIRMATION = FINGERPRINT.copy(isLogoutConfirmationVisible = true)
    }
}
