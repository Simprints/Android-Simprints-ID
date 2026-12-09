package com.simprints.feature.dashboard.main.projectdetails

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.ManualLifecycleOwner
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import io.mockk.mockk
import io.mockk.verify
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/**
 * The project details card (handoff section 13.1): [ProjectDetailsCardContent] renders each state as the legacy card does
 * (CP-P1…CP-P3, `fragment_dashboard_card_project_details.xml` metrics), and the [ProjectDetailsCard] route collects the state
 * only while STARTED and sends `Load` on every resume and on entering composition while resumed (CP-P4).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class ProjectDetailsCardTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = mockk<ProjectDetailsViewModel>(relaxed = true)
    private lateinit var mvi: MviStubs<ProjectDetailsUiState, ProjectDetailsUiEffect>

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(ProjectDetailsUiState.NotLoaded)
    }

    // CP-P3
    @Test
    fun `loaded state shows the title, the current user and the scanner`() {
        setContent(LOADED)

        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals(TITLE)
        composeTestRule
            .onNodeWithTag(
                ProjectDetailsTags.CURRENT_USER,
            ).assertTextEquals(string(IDR.string.dashboard_project_card_current_user, USER))
        composeTestRule
            .onNodeWithTag(
                ProjectDetailsTags.SCANNER_USED,
            ).assertTextEquals(string(IDR.string.dashboard_project_card_scanner_used, SCANNER))
        assertThat(string(IDR.string.dashboard_project_card_current_user, USER)).isEqualTo("Current user: $USER")
    }

    // CP-P3: the scanner line is GONE (not composed) without a scanner
    @Test
    fun `loaded state without a scanner has no scanner line`() {
        setContent(LOADED.copy(lastScanner = ""))

        composeTestRule.onNodeWithTag(ProjectDetailsTags.CURRENT_USER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ProjectDetailsTags.SCANNER_USED).assertDoesNotExist()
    }

    // CP-P1, D-3: the XML default before the first load is the visible card with empty title, user and scanner lines
    @Test
    fun `not loaded yet shows the card with three empty lines`() {
        setContent(ProjectDetailsUiState.NotLoaded)

        composeTestRule.onNodeWithTag(ProjectDetailsTags.CARD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals("")
        composeTestRule.onNodeWithTag(ProjectDetailsTags.CURRENT_USER).assertTextEquals("")
        composeTestRule.onNodeWithTag(ProjectDetailsTags.SCANNER_USED).assertTextEquals("")
    }

    // CP-P1: empty lines take one line each, so the card has the height of a loaded card with a scanner
    @Test
    fun `the not-loaded card is as tall as a loaded card with a scanner`() {
        composeTestRule.setContent {
            SimComposeRoot {
                Column {
                    ProjectDetailsCardContent(state = ProjectDetailsUiState.NotLoaded, modifier = Modifier.fillMaxWidth())
                    ProjectDetailsCardContent(state = LOADED, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        val cards = composeTestRule.onAllNodesWithTag(ProjectDetailsTags.CARD).assertCountEquals(2)
        val notLoaded = cards[0].getUnclippedBoundsInRoot()
        val loaded = cards[1].getUnclippedBoundsInRoot()
        assertDp(notLoaded.bottom - notLoaded.top, loaded.bottom - loaded.top, tolerance = DP_TOLERANCE)
    }

    // CP-P2, O-13: legacy hides the card's content (a zero-height card remains); Compose renders nothing
    @Test
    fun `not available shows no card`() {
        setContent(ProjectDetailsUiState.Hidden)

        composeTestRule.onNodeWithTag(ProjectDetailsTags.CARD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertDoesNotExist()
        assertDp(composeTestRule.onRoot().getUnclippedBoundsInRoot().let { it.bottom - it.top }, 0.dp, tolerance = DP_TOLERANCE)
    }

    @Test
    fun `the card follows state updates`() {
        var state by mutableStateOf<ProjectDetailsUiState>(LOADED)
        composeTestRule.setContent { SimComposeRoot { ProjectDetailsCardContent(state = state) } }

        state = LOADED.copy(lastScanner = "")
        composeTestRule.onNodeWithTag(ProjectDetailsTags.SCANNER_USED).assertDoesNotExist()

        state = LOADED.copy(title = "Other project", lastScanner = "SP1")
        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals("Other project")
        composeTestRule
            .onNodeWithTag(
                ProjectDetailsTags.SCANNER_USED,
            ).assertTextEquals(string(IDR.string.dashboard_project_card_scanner_used, "SP1"))

        state = ProjectDetailsUiState.Hidden
        composeTestRule.onNodeWithTag(ProjectDetailsTags.CARD).assertDoesNotExist()
    }

    // fragment_dashboard_card_project_details.xml: 12dp below the title; the 14dp inner margin and 6dp scanner gap are rounded
    // to the 16dp and 8dp spacing tokens
    @Test
    fun `lines are laid out with the legacy margins`() {
        setContent(LOADED)

        val card = bounds(ProjectDetailsTags.CARD)
        val title = bounds(ProjectDetailsTags.TITLE)
        val user = bounds(ProjectDetailsTags.CURRENT_USER)
        val scanner = bounds(ProjectDetailsTags.SCANNER_USED)
        assertDp(title.left, card.left + 16.dp, tolerance = DP_TOLERANCE)
        assertDp(title.right, card.right - 16.dp, tolerance = DP_TOLERANCE) // match_parent lines
        assertDp(title.top, card.top + 16.dp, tolerance = DP_TOLERANCE)
        assertDp(user.top, title.bottom + 12.dp, tolerance = DP_TOLERANCE)
        assertDp(user.left, card.left + 16.dp, tolerance = DP_TOLERANCE)
        assertDp(user.right, card.right - 16.dp, tolerance = DP_TOLERANCE)
        assertDp(scanner.top, user.bottom + 8.dp, tolerance = DP_TOLERANCE)
        assertDp(card.bottom, scanner.bottom + 16.dp, tolerance = DP_TOLERANCE)
    }

    @Test
    fun `without a scanner the card ends 16dp below the current user`() {
        setContent(LOADED.copy(lastScanner = ""))

        assertDp(bounds(ProjectDetailsTags.CARD).bottom, bounds(ProjectDetailsTags.CURRENT_USER).bottom + 16.dp, tolerance = DP_TOLERANCE)
    }

    // The legacy title has no maxLines: a long project name is shown in full, however many lines it takes.
    @Test
    fun `a long project name is shown in full`() {
        setContent(LOADED.copy(title = LONG_TITLE))

        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals(LONG_TITLE)
        val layout = mutableListOf<TextLayoutResult>()
        composeTestRule
            .onNodeWithTag(ProjectDetailsTags.TITLE)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action!!
            .invoke(layout)
        val title = layout.single()
        assertThat(title.lineCount).isGreaterThan(2)
        assertThat(title.isLineEllipsized(title.lineCount - 1)).isFalse()
        assertThat(title.hasVisualOverflow).isFalse()
        assertDp(bounds(ProjectDetailsTags.CURRENT_USER).top, bounds(ProjectDetailsTags.TITLE).bottom + 12.dp, tolerance = DP_TOLERANCE)
    }

    // Section 11.4: the lines stay separate accessibility nodes; nothing in the card is clickable (legacy card is not)
    @Test
    fun `lines are separate nodes and nothing is clickable`() {
        setContent(LOADED)

        composeTestRule.onNodeWithTag(ProjectDetailsTags.CARD).assertTextEquals() // no merged text on the card
        listOf(ProjectDetailsTags.TITLE, ProjectDetailsTags.CURRENT_USER, ProjectDetailsTags.SCANNER_USED).forEach {
            composeTestRule.onNodeWithTag(it).assertIsDisplayed()
        }
        composeTestRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).assertCountEquals(0)
    }

    // The legacy card is not clickable, so a tap on it goes to a clickable parent and a drag scrolls a scrolling parent
    // (the main screen's scroll view).
    @Test
    fun `taps on the card reach a clickable parent`() {
        var parentClicks = 0
        composeTestRule.setContent {
            SimComposeRoot {
                Box(modifier = Modifier.clickable { parentClicks++ }) {
                    ProjectDetailsCardContent(state = LOADED, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        composeTestRule.onNodeWithTag(ProjectDetailsTags.CURRENT_USER, useUnmergedTree = true).performClick()

        assertThat(parentClicks).isEqualTo(1)
    }

    @Test
    fun `a drag on the card scrolls the parent`() {
        val scrollState = ScrollState(0)
        composeTestRule.setContent {
            SimComposeRoot {
                Column(modifier = Modifier.height(300.dp).verticalScroll(scrollState)) {
                    ProjectDetailsCardContent(state = LOADED, modifier = Modifier.fillMaxWidth().padding(top = 100.dp))
                    Spacer(modifier = Modifier.height(1000.dp))
                }
            }
        }

        composeTestRule.onNodeWithTag(ProjectDetailsTags.CARD).performTouchInput { swipeUp() }

        composeTestRule.waitForIdle()
        assertThat(scrollState.value).isGreaterThan(0)
    }

    // Section 11.3: the card has no size-specific layout; it fills the width it is given at every size.
    @Test
    fun `at phone landscape the card fills the width and shows every line`() {
        setContent(LOADED, size = DpSize(891.dp, 411.dp))

        val card = bounds(ProjectDetailsTags.CARD)
        assertThat((card.right - card.left).value).isWithin(1f).of(891f)
        listOf(ProjectDetailsTags.TITLE, ProjectDetailsTags.CURRENT_USER, ProjectDetailsTags.SCANNER_USED).forEach {
            composeTestRule.onNodeWithTag(it).assertIsDisplayed()
        }
    }

    // CP-P4: legacy sends Load in onResume, so on every resume of the host and whenever the card's view is created again while
    // the host is resumed. The route is the only load trigger: each resume sends exactly one Load.
    @Test
    fun `route sends Load on every resume and when it enters composition while resumed`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner) { isComposed }
        verify(exactly = 0) { viewModel.onAction(ProjectDetailsUiAction.Load) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        verify(exactly = 0) { viewModel.onAction(ProjectDetailsUiAction.Load) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        verify(exactly = 1) { viewModel.onAction(ProjectDetailsUiAction.Load) }

        // The loaded state arriving while resumed recomposes the route but does not load again
        mvi.state.value = LOADED
        composeTestRule.waitForIdle()
        verify(exactly = 1) { viewModel.onAction(ProjectDetailsUiAction.Load) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        verify(exactly = 2) { viewModel.onAction(ProjectDetailsUiAction.Load) }

        isComposed = false
        composeTestRule.waitForIdle()
        verify(exactly = 2) { viewModel.onAction(ProjectDetailsUiAction.Load) }

        isComposed = true
        composeTestRule.waitForIdle()
        verify(exactly = 3) { viewModel.onAction(ProjectDetailsUiAction.Load) }
    }

    // Legacy collects with repeatOnLifecycle(STARTED) on the view lifecycle
    @Test
    fun `route renders the view model state and collects it only while started and composed`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner) { isComposed }
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)
        mvi.state.value = LOADED
        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals(TITLE)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)

        isComposed = false
        composeTestRule.waitForIdle()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)
    }

    private fun setContent(
        state: ProjectDetailsUiState,
        size: DpSize? = null,
    ) {
        composeTestRule.setContent {
            val card = @Composable { SimComposeRoot { ProjectDetailsCardContent(state = state, modifier = Modifier.fillMaxWidth()) } }
            if (size == null) {
                card()
            } else {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { card() }
            }
        }
    }

    private fun setRoute(
        lifecycleOwner: ManualLifecycleOwner,
        isComposed: () -> Boolean,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                SimComposeRoot { if (isComposed()) ProjectDetailsCard(viewModel = viewModel) }
            }
        }
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val TITLE = "Maternal Health Kenya"
        const val USER = "field.worker.01"
        const val SCANNER = "SP424242"
        const val LONG_TITLE = "Maternal and Child Health Programme, Kisumu County, Community Health Volunteers, Phase Two Pilot"

        val LOADED = ProjectDetailsUiState.Loaded(title = TITLE, lastUser = USER, lastScanner = SCANNER)
    }
}

// The tolerance of this file's dp assertions (pixel rounding)
private const val DP_TOLERANCE = 0.5f
