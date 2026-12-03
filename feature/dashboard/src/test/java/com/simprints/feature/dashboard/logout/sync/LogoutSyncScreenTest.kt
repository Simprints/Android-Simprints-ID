package com.simprints.feature.dashboard.logout.sync

import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.ManualLifecycleOwner
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.assertCollectors
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/**
 * Logout sync screen content and route (handoff sections 4.10, 5.8, 11, 13.1): the legacy layout of `fragment_logout_sync.xml`
 * (CP-L1), the info text and the "log out without sync" button for `null` / `true` / `false` with `INVISIBLE` semantics: the
 * space is kept and the hidden button draws, announces, focuses and swallows nothing (CP-L2), the shell lambdas (CP-L3 before
 * PR-6, up), insets, the landscape and expanded layouts (section 11.3), and the route's collection while STARTED.
 */
@OptIn(ExperimentalTestApi::class) // performKeyInput
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class LogoutSyncScreenTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = mockk<LogoutSyncViewModel>(relaxed = true)
    private lateinit var mvi: MviStubs<LogoutSyncUiState, LogoutSyncUiEffect>

    private var upClicks = 0
    private var declineClicks = 0
    private var parentClicks = 0
    private var state by mutableStateOf(LogoutSyncUiState())
    private lateinit var focusManager: FocusManager
    private lateinit var inputModeManager: InputModeManager

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(LogoutSyncUiState())
    }

    // CP-L1

    @Test
    fun `toolbar shows the logout title with up, which calls the shell`() {
        setContent(VISIBLE)

        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule
            .onNode(hasText(string(IDR.string.dashboard_logout_title)) and hasAnyAncestor(hasTestTag(LogoutSyncTags.TOOLBAR)))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.UP_BUTTON).assertHasClickAction().performClick()

        assertThat(upClicks).isEqualTo(1)
        assertThat(declineClicks).isEqualTo(0)
    }

    @Test
    fun `info text, sync card and the decline button in the legacy layout`() {
        setContent(VISIBLE)

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(LogoutSyncTags.TOOLBAR)
        val content = bounds(LogoutSyncTags.CONTENT)
        val info = bounds(LogoutSyncTags.INFO)
        val card = bounds(LogoutSyncTags.SYNC_CARD)
        val decline = bounds(LogoutSyncTags.DECLINE_BUTTON)
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertTextEquals(string(IDR.string.dashboard_logout_confirmation_sync_info))
        // Info: Body2 text with 16dp/8dp padding, centred, directly below the toolbar
        assertDp(info.top, toolbar.bottom)
        assertDp(info.left, root.left)
        assertDp(info.right, root.right)
        // Card: 8dp below the info text, 12dp from the sides; its content is the shell's slot
        assertDp(card.top, info.bottom + 8.dp)
        assertDp(card.left, root.left + 12.dp)
        assertDp(card.right, root.right - 12.dp)
        composeTestRule.onNode(hasTestTag(PANEL) and hasAnyAncestor(hasTestTag(LogoutSyncTags.SYNC_CARD))).assertIsDisplayed()
        // Decline: 56dp footprint, centred, 16dp from the bottom; the scrolling column ends at its top
        assertDp(decline.bottom - decline.top, 56.dp)
        assertDp(decline.bottom, root.bottom - 16.dp)
        assertDp((decline.left + decline.right) / 2, (root.left + root.right) / 2)
        assertDp(content.top, toolbar.bottom)
        assertDp(content.bottom, decline.top)
        composeTestRule
            .onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_logout_confirmation_sync_decline_button).uppercase())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun `info text is padded 16dp at the sides and 8dp above and below`() {
        setContent(VISIBLE, size = DpSize(400.dp, 900.dp))

        val info = bounds(LogoutSyncTags.INFO)
        val text = textLayout(LogoutSyncTags.INFO)
        // The forced size scales the density; convert with the text's own
        val density = text.layoutInput.density
        val wrapWidth = with(density) {
            text.layoutInput.constraints.maxWidth
                .toDp()
        }
        val textHeight = with(density) { text.size.height.toDp() }
        // The long text takes the full width and wraps at it minus the 16dp padding on each side, as the wrap_content TextView
        assertDp(info.right - info.left, 400.dp)
        assertDp(wrapWidth, 400.dp - 32.dp)
        assertDp(info.bottom - info.top, textHeight + 16.dp)
        assertThat(text.lineCount).isGreaterThan(1)
    }

    // A short text is centred, as the wrap_content TextView constrained to both sides
    @Test
    fun `info text is centred in the column`() {
        setContent(VISIBLE, size = DpSize(1280.dp, 800.dp))

        val content = bounds(LogoutSyncTags.CONTENT)
        val info = bounds(LogoutSyncTags.INFO)
        assertDp((info.left + info.right) / 2, (content.left + content.right) / 2)
    }

    @Test
    fun `decline button calls the shell once`() {
        setContent(VISIBLE)

        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertHasClickAction().performClick()

        assertThat(declineClicks).isEqualTo(1)
        assertThat(upClicks).isEqualTo(0)
    }

    // The decline button's footprint is a direct target (F1): a tap 1dp into its top inset declines, the scroll area above is not
    // clickable and takes nothing.
    @Test
    fun `a tap in the decline button's top inset declines`() {
        setContent(VISIBLE)
        val decline = bounds(LogoutSyncTags.DECLINE_BUTTON)

        tapAt(x = (decline.left + decline.right) / 2, y = decline.top + 1.dp)

        assertThat(declineClicks).isEqualTo(1)
        assertThat(parentClicks).isEqualTo(0)
    }

    // CP-L2

    @Test
    fun `before the first value the button keeps its visible and the info text its invisible xml default`() {
        setContent(LogoutSyncUiState(isLogoutWithoutSyncVisible = null))

        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed().assertHasClickAction()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
        val cardTop = bounds(LogoutSyncTags.SYNC_CARD).top

        // INVISIBLE, not GONE: the card already stands where it does below the shown info text
        state = VISIBLE
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()
        assertDp(bounds(LogoutSyncTags.SYNC_CARD).top, cardTop)
        assertThat(cardTop).isGreaterThan(bounds(LogoutSyncTags.TOOLBAR).bottom + 8.dp)
    }

    @Test
    fun `visible shows the info text and the button`() {
        setContent(VISIBLE)

        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `hidden keeps the space of the info text and the button but shows neither`() {
        setContent(VISIBLE)
        val cardTop = bounds(LogoutSyncTags.SYNC_CARD).top
        val contentBottom = bounds(LogoutSyncTags.CONTENT).bottom

        state = HIDDEN
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertDoesNotExist()
        composeTestRule
            .onNode(hasText(string(IDR.string.dashboard_logout_confirmation_sync_decline_button), ignoreCase = true))
            .assertDoesNotExist()
        assertDp(bounds(LogoutSyncTags.SYNC_CARD).top, cardTop)
        assertDp(bounds(LogoutSyncTags.CONTENT).bottom, contentBottom)
    }

    @Test
    fun `visibility is re-rendered on every value including visible to hidden and back`() {
        setContent(VISIBLE)

        state = HIDDEN
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()

        state = VISIBLE
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()
    }

    // The hidden button swallows nothing: taps where it was (centre and top inset) reach the clickable parent, not the button.
    @Test
    fun `a hidden decline button takes no taps and lets them through`() {
        setContent(VISIBLE)
        val decline = bounds(LogoutSyncTags.DECLINE_BUTTON)

        state = HIDDEN
        composeTestRule.waitForIdle()
        tapAt(x = (decline.left + decline.right) / 2, y = (decline.top + decline.bottom) / 2)
        tapAt(x = (decline.left + decline.right) / 2, y = decline.top + 1.dp)

        assertThat(declineClicks).isEqualTo(0)
        assertThat(parentClicks).isEqualTo(2)
    }

    @Test
    fun `a visible decline button takes the same taps itself`() {
        setContent(VISIBLE)
        val decline = bounds(LogoutSyncTags.DECLINE_BUTTON)

        tapAt(x = (decline.left + decline.right) / 2, y = (decline.top + decline.bottom) / 2)

        assertThat(declineClicks).isEqualTo(1)
        assertThat(parentClicks).isEqualTo(0)
    }

    @Test
    fun `keyboard focus never reaches a hidden decline button and Enter does not decline`() {
        setContent(HIDDEN, keyboard = true)

        repeat(FOCUS_STEPS) { moveFocusAndPressEnter() }

        assertThat(declineClicks).isEqualTo(0)
    }

    @Test
    fun `keyboard focus reaches a visible decline button and Enter declines`() {
        setContent(VISIBLE, keyboard = true)

        repeat(FOCUS_STEPS) { moveFocusAndPressEnter() }

        assertThat(declineClicks).isAtLeast(1)
    }

    // Section 11.2

    @Test
    fun `content stays inside the system bars`() {
        setContent(VISIBLE)
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(LogoutSyncTags.TOOLBAR)
        assertDp(toolbar.top, root.top)
        assertDp(toolbar.bottom, root.top + TEST_STATUS_BAR_HEIGHT + 56.dp)
        assertDp(bounds(LogoutSyncTags.CONTENT).top, toolbar.bottom)
        assertDp(bounds(LogoutSyncTags.DECLINE_BUTTON).bottom, root.bottom - TEST_NAVIGATION_BAR_HEIGHT - 16.dp)
    }

    // Section 11.3

    @Test
    fun `phone landscape keeps the decline button visible and the card can be scrolled to`() {
        setContent(VISIBLE, size = DpSize(891.dp, 411.dp), panelHeight = 600.dp)

        val content = bounds(LogoutSyncTags.CONTENT)
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed()
        assertDp(bounds(LogoutSyncTags.DECLINE_BUTTON).bottom, 411.dp - 16.dp)
        assertDp(content.bottom, bounds(LogoutSyncTags.DECLINE_BUTTON).top)
        assertDp(content.right - content.left, 500.dp)
        assertDp(content.left, (891.dp - 500.dp) / 2)
        composeTestRule.onNodeWithTag(PANEL_END).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed().performClick()
        assertThat(declineClicks).isEqualTo(1)
    }

    @Test
    fun `expanded width keeps the 500dp centred column and the bottom button`() {
        setContent(VISIBLE, size = DpSize(1280.dp, 800.dp))

        val content = bounds(LogoutSyncTags.CONTENT)
        val card = bounds(LogoutSyncTags.SYNC_CARD)
        val decline = bounds(LogoutSyncTags.DECLINE_BUTTON)
        assertDp(content.right - content.left, 500.dp)
        assertDp(content.left, 390.dp)
        assertDp(card.left, 402.dp)
        assertDp(card.right, 878.dp)
        assertDp((decline.left + decline.right) / 2, 640.dp)
        assertDp(decline.bottom, 800.dp - 16.dp)
    }

    // Route (section 5.8)

    @Test
    fun `route renders the view model state and sends no actions`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertIsDisplayed()

        mvi.state.value = VISIBLE
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).performClick()
        composeTestRule.onNodeWithTag(LogoutSyncTags.UP_BUTTON).performClick()

        mvi.state.value = HIDDEN
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertDoesNotExist()

        assertThat(declineClicks).isEqualTo(1)
        assertThat(upClicks).isEqualTo(1)
        // Nothing to send: LogoutSyncUiAction has no subtypes, so the clicks only reach the shell lambdas
    }

    // Collected while the entry is STARTED, as the legacy repeatOnLifecycle(STARTED); the ViewModel's 5 s stop timeout follows
    @Test
    fun `route collects state and effects only while started and composed`() {
        val effects = MutableSharedFlow<LogoutSyncUiEffect>()
        every { viewModel.uiEffect } returns effects
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner) { isComposed }
        assertCollectors(0, mvi.state, effects)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        assertCollectors(1, mvi.state, effects)
        mvi.state.value = VISIBLE
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        assertCollectors(0, mvi.state, effects)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        assertCollectors(1, mvi.state, effects)

        isComposed = false
        composeTestRule.waitForIdle()
        assertCollectors(0, mvi.state, effects)
    }

    private fun setContent(
        initial: LogoutSyncUiState,
        size: DpSize? = null,
        panelHeight: Dp = 300.dp,
        keyboard: Boolean = false,
    ) {
        state = initial
        composeTestRule.setContent {
            if (keyboard) {
                focusManager = LocalFocusManager.current
                inputModeManager = LocalInputModeManager.current
            }
            val screen = @Composable {
                SimComposeRoot {
                    // A parent that counts the taps no child consumed (no semantics merging, unlike a clickable): shows which taps
                    // the screen lets through
                    Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { parentClicks++ } }) {
                        LogoutSyncScreenContent(
                            state = state,
                            onNavigateUp = { upClicks++ },
                            onDecline = { declineClicks++ },
                            syncInfoPanel = { PanelStub(height = panelHeight) },
                        )
                    }
                }
            }
            if (size == null) {
                screen()
            } else {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { screen() }
            }
        }
        if (keyboard) composeTestRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeTestRule.waitForIdle()
    }

    private fun setRoute(
        lifecycleOwner: ManualLifecycleOwner,
        isComposed: () -> Boolean = { true },
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                SimComposeRoot {
                    if (isComposed()) {
                        LogoutSyncScreen(
                            onNavigateUp = { upClicks++ },
                            onDecline = { declineClicks++ },
                            syncInfoPanel = { PanelStub(height = 300.dp) },
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    // Stands in for the shell's sync panel: a block of a known height with a marker at its end
    @Composable
    private fun PanelStub(height: Dp) {
        Box(modifier = Modifier.fillMaxWidth().height(height).testTag(PANEL)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .testTag(PANEL_END)
                    .align(Alignment.BottomCenter),
            )
        }
    }

    private fun moveFocusAndPressEnter() {
        composeTestRule.runOnIdle { focusManager.moveFocus(FocusDirection.Next) }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().performKeyInput { pressKey(Key.Enter) }
        composeTestRule.waitForIdle()
    }

    private fun tapAt(
        x: Dp,
        y: Dp,
    ) {
        val density = composeTestRule.density
        composeTestRule.onRoot().performTouchInput {
            click(with(density) { Offset(x.toPx(), y.toPx()) })
        }
        composeTestRule.waitForIdle()
    }

    private fun textLayout(tag: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private companion object {
        const val PANEL = "test_panel"
        const val PANEL_END = "test_panel_end"

        // Up, then the decline button (the panel stub has nothing focusable); a few extra steps wrap around
        const val FOCUS_STEPS = 4

        val VISIBLE = LogoutSyncUiState(isLogoutWithoutSyncVisible = true)
        val HIDDEN = LogoutSyncUiState(isLogoutWithoutSyncVisible = false)
    }
}
