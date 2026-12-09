package com.simprints.feature.dashboard.logout.syncdecline

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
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
 * Logout sync decline content and route (handoff sections 4.11, 5.9, 11, 13.1): the legacy layout of
 * `fragment_logout_sync_decline.xml` (CP-X1), the buttons and the state-driven logout confirmation dialog (CP-X2, a
 * `MaterialAlertDialogBuilder` dialog: 88dp buttons), the route's password effect and password unlocks (CP-X3), insets (CP-X4),
 * the landscape and expanded layouts (section 11.3), and the route's collection while STARTED.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class LogoutSyncDeclineScreenTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = mockk<LogoutSyncDeclineViewModel>(relaxed = true)
    private lateinit var mvi: MviStubs<LogoutSyncDeclineUiState, LogoutSyncDeclineUiEffect>

    private val actions = mutableListOf<LogoutSyncDeclineUiAction>()
    private var upClicks = 0
    private var cancelClicks = 0
    private var backNavigations = 0
    private val passwordDialogs = mutableListOf<String>()
    private var state by mutableStateOf(LogoutSyncDeclineUiState())

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(LogoutSyncDeclineUiState())
    }

    // CP-X1

    @Test
    fun `toolbar shows the logout title with up, which calls only the up lambda`() {
        setContent()

        composeTestRule
            .onNode(hasText(string(IDR.string.dashboard_logout_title)) and hasAnyAncestor(hasTestTag(LogoutSyncDeclineTags.TOOLBAR)))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.UP_BUTTON).assertHasClickAction().performClick()

        assertThat(upClicks).isEqualTo(1)
        assertThat(cancelClicks).isEqualTo(0)
        assertThat(actions).isEmpty()
    }

    @Test
    fun `warning title, body and buttons in the legacy layout`() {
        setContent()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(LogoutSyncDeclineTags.TOOLBAR)
        val icon = bounds(LogoutSyncDeclineTags.WARNING_ICON)
        val title = bounds(LogoutSyncDeclineTags.WARNING_TITLE)
        val body = bounds(LogoutSyncDeclineTags.WARNING_BODY)
        val cancel = bounds(LogoutSyncDeclineTags.CANCEL_BUTTON)
        val confirm = bounds(LogoutSyncDeclineTags.CONFIRM_BUTTON)
        val middle = (root.left + root.right) / 2
        // Title: 8dp below the toolbar, the 32dp icon 16dp before the text, both centred in a row that is centred as a whole
        assertDp(icon.right - icon.left, 32.dp)
        assertDp(icon.bottom - icon.top, 32.dp)
        assertDp(minOf(icon.top, title.top), toolbar.bottom + 8.dp)
        assertDp(title.left, icon.right + 16.dp)
        assertDp((icon.top + icon.bottom) / 2, (title.top + title.bottom) / 2)
        assertDp((icon.left + title.right) / 2, middle)
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.WARNING_TITLE)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_sync_decline_warning_title))
        // Body: 8dp + 8dp below the title row, 16dp from the sides (the long text takes the full width)
        assertDp(body.top, maxOf(icon.bottom, title.bottom) + 16.dp)
        assertDp(body.left, root.left + 16.dp)
        assertDp(body.right, root.right - 16.dp)
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.WARNING_BODY)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_sync_decline_warning_body))
        // Buttons: side by side, each between a side and the middle with 16dp margins, 16dp + 8dp below the body, 56dp footprint
        assertDp(cancel.left, root.left + 16.dp)
        assertDp(cancel.right, middle - 16.dp)
        assertDp(confirm.left, middle + 16.dp)
        assertDp(confirm.right, root.right - 16.dp)
        assertDp(cancel.top, body.bottom + 8.dp + 16.dp)
        assertDp(confirm.top, cancel.top)
        assertDp(cancel.bottom - cancel.top, 56.dp)
        assertDp(confirm.bottom - confirm.top, 56.dp)
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_cancel_button).uppercase())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_log_out_button).uppercase())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    // `Text.Headline5.White.Bold` and `Text.Body1.White`: 24sp bold and 16sp regular
    @Test
    fun `title is bold Headline5 and the body Body1`() {
        setContent()

        val title = textLayout(LogoutSyncDeclineTags.WARNING_TITLE).layoutInput.style
        val body = textLayout(LogoutSyncDeclineTags.WARNING_BODY).layoutInput.style
        assertThat(title.fontSize.value).isEqualTo(24f)
        assertThat(title.fontWeight).isEqualTo(FontWeight.SemiBold)
        assertThat(body.fontSize.value).isEqualTo(16f)
        assertThat(body.fontWeight).isEqualTo(FontWeight.Normal)
        assertThat(title.color).isEqualTo(body.color)
    }

    // The `ic_warning` compound drawable is not tinted: its own pure white, not the 87% white of the text
    @Test
    fun `warning icon is drawn in its own white`() {
        setContent()

        val icon = composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.WARNING_ICON).captureToImage().toPixelMap()
        val pixels = (0 until icon.width).flatMap { x -> (0 until icon.height).map { y -> icon[x, y] } }
        assertThat(pixels).contains(Color.White)
    }

    // Both buttons are constrained to the body above and the parent below: a shorter button is centred next to a taller one. In
    // French at 360dp with a 1.3 font scale only the `DÉCONNEXION` label wraps, so the log out button is the taller one.
    @Test
    fun `a shorter button is centred next to a taller one`() {
        setContent(size = DpSize(360.dp, 740.dp), locale = "fr", fontScale = 1.3f)

        val cancel = bounds(LogoutSyncDeclineTags.CANCEL_BUTTON)
        val confirm = bounds(LogoutSyncDeclineTags.CONFIRM_BUTTON)
        assertThat((confirm.bottom - confirm.top).value).isGreaterThan((cancel.bottom - cancel.top).value)
        assertDp((cancel.top + cancel.bottom) / 2, (confirm.top + confirm.bottom) / 2)
    }

    // `Text.Body1.White` with the default gravity: every line starts at the start edge (a short last line is not centred)
    @Test
    fun `body lines start at the start edge`() {
        setContent()

        val body = textLayout(LogoutSyncDeclineTags.WARNING_BODY)
        assertThat(body.lineCount).isGreaterThan(1)
        (0 until body.lineCount).forEach { line -> assertThat(body.getLineLeft(line)).isEqualTo(0f) }
    }

    // Section 11.4: the warning icon is decorative
    @Test
    fun `warning icon has no content description`() {
        setContent()

        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.WARNING_ICON)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `cancel calls only the cancel lambda and confirm sends confirm clicked`() {
        setContent()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        assertThat(cancelClicks).isEqualTo(1)
        assertThat(actions).isEmpty()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON).performClick()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON).performClick()
        assertThat(actions).containsExactly(LogoutSyncDeclineUiAction.ConfirmClicked, LogoutSyncDeclineUiAction.ConfirmClicked)
        assertThat(cancelClicks).isEqualTo(1)
        assertThat(upClicks).isEqualTo(0)
    }

    // CP-X2

    @Test
    fun `no confirmation dialog while the state hides it`() {
        setContent()

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `confirmation dialog shows the legacy title, message and buttons`() {
        setContent(CONFIRMATION)

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(IDR.string.dashboard_logout_confirmation_message)).assertIsDisplayed()
        composeTestRule
            .onNode(
                hasText(string(IDR.string.dashboard_logout_confirmation_title)) and
                    hasAnyAncestor(hasTestTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG)),
            ).assertIsDisplayed()
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_log_out_button).uppercase())
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.DIALOG_CANCEL_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_cancel_button).uppercase())
        // The dialog pane is announced by its title, as the legacy `AlertController.setTitle` (window title)
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, string(IDR.string.dashboard_logout_confirmation_title)))
        // Negative button before the positive one, as MaterialAlertDialogBuilder lays them out
        assertThat(bounds(LogoutSyncDeclineTags.DIALOG_CANCEL_BUTTON).right)
            .isAtMost(bounds(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON).left)
        assertThat(actions).isEmpty()
    }

    // Carry-over 5: a MaterialAlertDialogBuilder dialog, whose buttons are `Widget.Simprints.Button.TextButton` (88dp minimum
    // width)
    @Test
    fun `confirmation dialog buttons have the Material dialog button width`() {
        setContent(CONFIRMATION)

        listOf(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON, LogoutSyncDeclineTags.DIALOG_CANCEL_BUTTON).forEach { tag ->
            val button = bounds(tag)
            assertThat((button.right - button.left).value).isWithin(0.5f).of(88f)
        }
    }

    @Test
    fun `confirmation dialog exposes its test tags as resource IDs for Appium`() {
        setContent(CONFIRMATION)

        composeTestRule
            .onNode(hasTestTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG) and exposesTagsAsResourceIds())
            .assertExists()
        composeTestRule.onNode(hasTestTag(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON) and hasClickAction()).assertExists()
        composeTestRule.onNode(hasTestTag(LogoutSyncDeclineTags.DIALOG_CANCEL_BUTTON) and hasClickAction()).assertExists()
        assertThat(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG).isEqualTo("logout_sync_decline_lbl_logout_confirmation_dialog")
        assertThat(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON).isEqualTo("logout_sync_decline_btn_dialog_log_out")
        assertThat(LogoutSyncDeclineTags.DIALOG_CANCEL_BUTTON).isEqualTo("logout_sync_decline_btn_dialog_cancel")
        assertThat(LogoutSyncDeclineTags.CANCEL_BUTTON).isEqualTo("logout_sync_decline_btn_cancel")
        assertThat(LogoutSyncDeclineTags.CONFIRM_BUTTON).isEqualTo("logout_sync_decline_btn_confirm")
    }

    @Test
    fun `dialog log out sends logout confirmed and nothing else`() {
        setContent(CONFIRMATION)

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON).performClick()

        assertThat(actions).containsExactly(LogoutSyncDeclineUiAction.LogoutConfirmed)
    }

    @Test
    fun `dialog cancel reports the dismissal and does not log out`() {
        setContent(CONFIRMATION)

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.DIALOG_CANCEL_BUTTON).performClick()

        assertThat(actions).containsExactly(LogoutSyncDeclineUiAction.LogoutConfirmationDismissed)
        assertThat(cancelClicks).isEqualTo(0)
    }

    @Test
    fun `back reports the dismissal of the dialog`() {
        setContent(CONFIRMATION)

        Espresso.pressBack()
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(LogoutSyncDeclineUiAction.LogoutConfirmationDismissed)
    }

    @Test
    fun `a touch outside the dialog reports the dismissal and a touch inside does not`() {
        setContent(CONFIRMATION)
        composeTestRule.onNodeWithText(string(IDR.string.dashboard_logout_confirmation_message)).performClick()
        composeTestRule.waitForIdle()
        assertThat(actions).isEmpty()

        touchOutsideDialog()
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(LogoutSyncDeclineUiAction.LogoutConfirmationDismissed)
    }

    // StateDrivenDialog: hidden by the state (after logout confirmed), not by the user, so nothing is reported
    @Test
    fun `dialog follows the state and a state hide reports nothing`() {
        setContent()

        state = CONFIRMATION
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG).assertIsDisplayed()

        state = LogoutSyncDeclineUiState()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        assertThat(actions).isEmpty()
    }

    // CP-X4 (P2-D13): the Compose screen applies the system bar insets the legacy one did not (O-3)

    @Test
    fun `content stays inside the system bars`() {
        setContent()
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(LogoutSyncDeclineTags.TOOLBAR)
        val content = bounds(LogoutSyncDeclineTags.CONTENT)
        assertDp(toolbar.top, root.top)
        assertDp(toolbar.bottom, root.top + TEST_STATUS_BAR_HEIGHT + 56.dp)
        assertDp(content.top, toolbar.bottom)
        assertDp(content.bottom, root.bottom - TEST_NAVIGATION_BAR_HEIGHT)
    }

    // Section 11.3

    @Test
    fun `phone landscape keeps the legacy full width and the buttons are reachable`() {
        setContent(size = DpSize(891.dp, 411.dp))

        val cancel = bounds(LogoutSyncDeclineTags.CANCEL_BUTTON)
        assertDp(cancel.left, 16.dp)
        assertDp(cancel.right, 891.dp / 2 - 16.dp)
        assertDp(bounds(LogoutSyncDeclineTags.CONFIRM_BUTTON).right, 891.dp - 16.dp)
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON)
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON)
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertThat(actions).containsExactly(LogoutSyncDeclineUiAction.ConfirmClicked)
        assertThat(cancelClicks).isEqualTo(1)
    }

    // The legacy ScrollView: content taller than a small window scrolls, and the buttons below the fold can be reached
    @Test
    fun `content taller than the window scrolls to the buttons`() {
        setContent(size = DpSize(360.dp, 320.dp))

        assertThat(scrollRange()).isGreaterThan(0f)
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON)
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertThat(actions).containsExactly(LogoutSyncDeclineUiAction.ConfirmClicked)
    }

    @Test
    fun `expanded layout centres the content at most 500dp wide`() {
        setContent(size = DpSize(1280.dp, 800.dp), layout = ContentWidthLayout.Constrained)

        val body = bounds(LogoutSyncDeclineTags.WARNING_BODY)
        val cancel = bounds(LogoutSyncDeclineTags.CANCEL_BUTTON)
        val confirm = bounds(LogoutSyncDeclineTags.CONFIRM_BUTTON)
        assertDp(body.left, 390.dp + 16.dp)
        assertDp(body.right, 890.dp - 16.dp)
        assertDp(cancel.left, 390.dp + 16.dp)
        assertDp(cancel.right, 640.dp - 16.dp)
        assertDp(confirm.left, 640.dp + 16.dp)
        assertDp(confirm.right, 890.dp - 16.dp)
        // The whole width still scrolls (the scroll container is not constrained)
        assertDp(bounds(LogoutSyncDeclineTags.CONTENT).right - bounds(LogoutSyncDeclineTags.CONTENT).left, 1280.dp)
    }

    // Route (section 5.9)

    @Test
    fun `route renders the view model state and sends the clicks`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))
        composeTestRule.onNode(isDialog()).assertDoesNotExist()

        mvi.state.value = CONFIRMATION
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON).performClick()
        verify(exactly = 1) { viewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }

        mvi.state.value = LogoutSyncDeclineUiState()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON).performClick()
        verify(exactly = 1) { viewModel.onAction(LogoutSyncDeclineUiAction.ConfirmClicked) }
    }

    @Test
    fun `route cancel and up both navigate back`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.UP_BUTTON).performClick()

        assertThat(backNavigations).isEqualTo(2)
        verify(exactly = 0) { viewModel.onAction(any()) }
    }

    // CP-X3: the password effect reaches the shell with the password, once
    @Test
    fun `password effect asks the shell for the password dialog once`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        mvi.effects.trySend(LogoutSyncDeclineUiEffect.ShowPasswordDialog(PASSWORD))
        composeTestRule.waitForIdle()

        assertThat(passwordDialogs).containsExactly(PASSWORD)
    }

    // CP-X3, PC-84: any password unlock confirms the logout
    @Test
    fun `password unlock confirms the logout once`() {
        val unlocks = Channel<Unit>(Channel.BUFFERED)
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED), passwordUnlocks = unlocks.receiveAsFlow())

        unlocks.trySend(Unit)
        composeTestRule.waitForIdle()

        verify(exactly = 1) { viewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }
        verify(exactly = 0) { viewModel.onAction(LogoutSyncDeclineUiAction.ConfirmClicked) }
    }

    // BR-7: an unlock that arrives while the entry is stopped waits in the bridge's buffer and is delivered once it starts
    @Test
    fun `password unlock sent while stopped confirms the logout once started`() {
        val unlocks = Channel<Unit>(Channel.BUFFERED)
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        setRoute(lifecycleOwner, passwordUnlocks = unlocks.receiveAsFlow())

        unlocks.trySend(Unit)
        composeTestRule.waitForIdle()
        verify(exactly = 0) { viewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        verify(exactly = 1) { viewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }
    }

    @Test
    fun `route collects state, effects and unlocks only while started and composed`() {
        val effects = MutableSharedFlow<LogoutSyncDeclineUiEffect>()
        val unlocks = MutableSharedFlow<Unit>()
        every { viewModel.uiEffect } returns effects
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner, passwordUnlocks = unlocks) { isComposed }
        assertCollectors(0, mvi.state, effects, unlocks)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        assertCollectors(1, mvi.state, effects, unlocks)
        mvi.state.value = CONFIRMATION
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG).assertIsDisplayed()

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
    fun `route lays the content out for the window`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        assertDp(bounds(LogoutSyncDeclineTags.CANCEL_BUTTON).left, root.left + 16.dp)
        assertDp(bounds(LogoutSyncDeclineTags.CONFIRM_BUTTON).right, root.right - 16.dp)
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `route constrains the content on an expanded window`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val middle = (root.left + root.right) / 2
        assertDp(bounds(LogoutSyncDeclineTags.CANCEL_BUTTON).left, middle - 250.dp + 16.dp)
        assertDp(bounds(LogoutSyncDeclineTags.CONFIRM_BUTTON).right, middle + 250.dp - 16.dp)
    }

    private fun setContent(
        initial: LogoutSyncDeclineUiState = LogoutSyncDeclineUiState(),
        size: DpSize? = null,
        layout: ContentWidthLayout = ContentWidthLayout.FullWidth,
        locale: String? = null,
        fontScale: Float? = null,
    ) {
        state = initial
        composeTestRule.setContent {
            val screen = @Composable {
                SimComposeRoot {
                    LogoutSyncDeclineScreenContent(
                        state = state,
                        layout = layout,
                        onNavigateUp = { upClicks++ },
                        onCancel = { cancelClicks++ },
                        onAction = { actions += it },
                    )
                }
            }
            val sized = @Composable {
                if (size == null) {
                    screen()
                } else {
                    DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { screen() }
                }
            }
            val localised = @Composable {
                if (locale == null) {
                    sized()
                } else {
                    DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(locale))) { sized() }
                }
            }
            if (fontScale == null) {
                localised()
            } else {
                DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) { localised() }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun setRoute(
        lifecycleOwner: ManualLifecycleOwner,
        passwordUnlocks: Flow<Unit> = Channel<Unit>().receiveAsFlow(),
        isComposed: () -> Boolean = { true },
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                SimComposeRoot {
                    if (isComposed()) {
                        LogoutSyncDeclineScreen(
                            onNavigateBack = { backNavigations++ },
                            actions = LogoutSyncDeclineShellActions(
                                onShowPasswordDialog = { passwordDialogs += it },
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

    private fun scrollRange(): Float = composeTestRule
        .onNodeWithTag(LogoutSyncDeclineTags.CONTENT)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .maxValue()

    private fun textLayout(tag: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private companion object {
        const val PASSWORD = "1234"
        val CONFIRMATION = LogoutSyncDeclineUiState(isLogoutConfirmationVisible = true)
    }
}
