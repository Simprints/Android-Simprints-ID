package com.simprints.feature.dashboard.main.dailyactivity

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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.*
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.*
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.ManualLifecycleOwner
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState.DailyActivityUi
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import io.mockk.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/**
 * The daily activity card (handoff section 13.1): [DailyActivityCardContent] renders each state as the legacy card does
 * (CP-D1…CP-D4, `fragment_dashboard_card_daily_activity.xml` chain and metrics), and the [DailyActivityCard] route collects the
 * state only while STARTED and sends `Load` on every resume and on entering composition while resumed (CP-D5).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class DailyActivityCardTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = mockk<DailyActivityViewModel>(relaxed = true)
    private lateinit var mvi: MviStubs<DailyActivityUiState, DailyActivityUiEffect>

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(DailyActivityUiState())
    }

    // CP-D1: the XML default is `gone` until the first load
    @Test
    fun `no card before the first load`() {
        setContent(DailyActivityUiState())

        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertDoesNotExist()
        assertDp(composeTestRule.onRoot().getUnclippedBoundsInRoot().let { it.bottom - it.top }, 0.dp, tolerance = DP_TOLERANCE)
    }

    // CP-D1, PC-19
    @Test
    fun `no card without any activity today`() {
        setContent(activity(enrolments = 0, identifications = 0, verifications = 0))

        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertDoesNotExist()
    }

    // CP-D2
    @Test
    fun `all counts show the title and one column per count`() {
        setContent(ALL_COUNTS)

        composeTestRule.onNodeWithTag(DailyActivityTags.TITLE).assertTextEquals(string(IDR.string.dashboard_activity_card_activity, DATE))
        assertThat(string(IDR.string.dashboard_activity_card_activity, DATE)).isEqualTo("Activity: $DATE")
        composeTestRule.onNodeWithTag(DailyActivityTags.ENROLMENTS).assertTextEquals("12", "Enrolments")
        composeTestRule.onNodeWithTag(DailyActivityTags.IDENTIFICATIONS).assertTextEquals("34", "Identifications")
        composeTestRule.onNodeWithTag(DailyActivityTags.VERIFICATIONS).assertTextEquals("5", "Verifications")
    }

    // CP-D2, CP-D3: every combination of positive counts, columns and dividers as the state's visibility rules say
    @Test
    fun `columns and dividers follow every combination of positive counts`() {
        var state by mutableStateOf(ALL_COUNTS)
        composeTestRule.setContent { SimComposeRoot { DailyActivityCardContent(state = state) } }

        for (enrolments in listOf(0, 3)) {
            for (identifications in listOf(0, 4)) {
                for (verifications in listOf(0, 5)) {
                    if (enrolments + identifications + verifications == 0) continue
                    val activity = DailyActivityUi(enrolments, identifications, verifications, DATE)
                    state = DailyActivityUiState(activity)
                    composeTestRule.waitForIdle()

                    val combination = "E=$enrolments I=$identifications V=$verifications"
                    assertExists(DailyActivityTags.ENROLMENTS, enrolments > 0, combination)
                    assertExists(DailyActivityTags.IDENTIFICATIONS, identifications > 0, combination)
                    assertExists(DailyActivityTags.VERIFICATIONS, verifications > 0, combination)
                }
            }
        }
    }

    // CP-D4, PC-21: the same plurals as getQuantityString (one / other)
    @Test
    fun `labels use the singular for one and the plural otherwise`() {
        var state by mutableStateOf(activity(enrolments = 1, identifications = 1, verifications = 1))
        composeTestRule.setContent { SimComposeRoot { DailyActivityCardContent(state = state) } }

        composeTestRule.onNodeWithTag(DailyActivityTags.ENROLMENTS).assertTextEquals("1", "Enrolment")
        composeTestRule.onNodeWithTag(DailyActivityTags.IDENTIFICATIONS).assertTextEquals("1", "Identification")
        composeTestRule.onNodeWithTag(DailyActivityTags.VERIFICATIONS).assertTextEquals("1", "Verification")

        state = activity(enrolments = 2, identifications = 2, verifications = 2)

        composeTestRule.onNodeWithTag(DailyActivityTags.ENROLMENTS).assertTextEquals("2", "Enrolments")
        composeTestRule.onNodeWithTag(DailyActivityTags.IDENTIFICATIONS).assertTextEquals("2", "Identifications")
        composeTestRule.onNodeWithTag(DailyActivityTags.VERIFICATIONS).assertTextEquals("2", "Verifications")
        val resources = composeTestRule.activity.resources
        assertThat(resources.getQuantityString(IDR.plurals.dashboard_activity_card_enrolments, 1)).isEqualTo("Enrolment")
        assertThat(resources.getQuantityString(IDR.plurals.dashboard_activity_card_enrolments, 2)).isEqualTo("Enrolments")
    }

    // CP-D4, PC-20: shown columns disappear again, and the card goes when the activity does
    @Test
    fun `visible columns and the card disappear on re-render`() {
        var state by mutableStateOf(ALL_COUNTS)
        composeTestRule.setContent { SimComposeRoot { DailyActivityCardContent(state = state) } }

        state = activity(enrolments = 12, identifications = 0, verifications = 0)

        composeTestRule.onNodeWithTag(DailyActivityTags.ENROLMENTS).assertIsDisplayed()
        listOf(
            DailyActivityTags.IDENTIFICATIONS,
            DailyActivityTags.VERIFICATIONS,
        ).forEach { composeTestRule.onNodeWithTag(it).assertDoesNotExist() }

        state = activity(enrolments = 0, identifications = 0, verifications = 0)
        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertDoesNotExist()

        state = ALL_COUNTS
        composeTestRule.onNodeWithTag(DailyActivityTags.VERIFICATIONS).assertTextEquals("5", "Verifications")
    }

    @Test
    fun `a single count is centred`() {
        setContent(activity(enrolments = 12, identifications = 0, verifications = 0))

        val card = bounds(DailyActivityTags.CARD)
        assertSpread(listOf(bounds(DailyActivityTags.ENROLMENTS)), left = card.left + 14.dp, right = card.right - 14.dp)
    }

    // Only the labels are chained: each column is as wide as its label, and the count is centred over the label even when it is
    // wider than the label (legacy count constrained start/end to its label).
    @Test
    fun `a column is as wide as its label and the count is centred over it`() {
        setContent(activity(enrolments = 2_000_000_000, identifications = 34, verifications = 5))

        val column = bounds(DailyActivityTags.ENROLMENTS)
        val count = composeTestRule.onNode(hasText("2000000000"), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val label = composeTestRule.onNode(hasText("Enrolments"), useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertThat((count.right - count.left).value).isGreaterThan((label.right - label.left).value)
        assertDp(column.left, label.left, tolerance = DP_TOLERANCE)
        assertDp(column.right, label.right, tolerance = DP_TOLERANCE)
        assertDp((count.left + count.right) / 2, (label.left + label.right) / 2, tolerance = DP_TOLERANCE)
        assertDp(count.top, column.top, tolerance = DP_TOLERANCE)
        assertDp(label.top, count.bottom, tolerance = DP_TOLERANCE)

        val small = composeTestRule.onNode(hasText("34"), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val smallLabel = composeTestRule.onNode(hasText("Identifications"), useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertDp((small.left + small.right) / 2, (smallLabel.left + smallLabel.right) / 2, tolerance = DP_TOLERANCE)
    }

    // Section 11.4: each column is one node (count and label); nothing in the card is clickable (legacy card is not)
    @Test
    fun `each column is one accessibility node and nothing is clickable`() {
        setContent(ALL_COUNTS)

        composeTestRule.onNodeWithTag(DailyActivityTags.ENROLMENTS).assertTextEquals("12", "Enrolments")
        composeTestRule.onAllNodes(hasText("12")).assertCountEquals(1) // merged: the count is not a node of its own
        composeTestRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).assertCountEquals(0)
    }

    @Test
    fun `taps on the card reach a clickable parent`() {
        var parentClicks = 0
        composeTestRule.setContent {
            SimComposeRoot {
                Box(modifier = Modifier.clickable { parentClicks++ }) {
                    DailyActivityCardContent(state = ALL_COUNTS, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        composeTestRule.onNodeWithTag(DailyActivityTags.IDENTIFICATIONS, useUnmergedTree = true).performClick()

        assertThat(parentClicks).isEqualTo(1)
    }

    @Test
    fun `a drag on the card scrolls the parent`() {
        val scrollState = ScrollState(0)
        composeTestRule.setContent {
            SimComposeRoot {
                Column(
                    modifier = Modifier
                        .height(300.dp)
                        .verticalScroll(scrollState),
                ) {
                    DailyActivityCardContent(
                        state = ALL_COUNTS,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 100.dp),
                    )
                    Spacer(modifier = Modifier.height(1000.dp))
                }
            }
        }

        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).performTouchInput { swipeUp() }

        composeTestRule.waitForIdle()
        assertThat(scrollState.value).isGreaterThan(0)
    }

    // CP-D5: legacy sends Load in onResume, so on every resume of the host and whenever the card's view is created again while
    // the host is resumed. The route is the only load trigger: each resume sends exactly one Load.
    @Test
    fun `route sends Load on every resume and when it enters composition while resumed`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner) { isComposed }
        verify(exactly = 0) { viewModel.onAction(DailyActivityUiAction.Load) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        verify(exactly = 0) { viewModel.onAction(DailyActivityUiAction.Load) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        verify(exactly = 1) { viewModel.onAction(DailyActivityUiAction.Load) }

        // The loaded state arriving while resumed recomposes the route but does not load again
        mvi.state.value = ALL_COUNTS
        composeTestRule.waitForIdle()
        verify(exactly = 1) { viewModel.onAction(DailyActivityUiAction.Load) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        verify(exactly = 2) { viewModel.onAction(DailyActivityUiAction.Load) }

        isComposed = false
        composeTestRule.waitForIdle()
        verify(exactly = 2) { viewModel.onAction(DailyActivityUiAction.Load) }

        isComposed = true
        composeTestRule.waitForIdle()
        verify(exactly = 3) { viewModel.onAction(DailyActivityUiAction.Load) }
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
        mvi.state.value = ALL_COUNTS
        composeTestRule.onNodeWithTag(DailyActivityTags.ENROLMENTS).assertTextEquals("12", "Enrolments")

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)

        isComposed = false
        composeTestRule.waitForIdle()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)
    }

    private fun setContent(
        state: DailyActivityUiState,
        size: DpSize? = null,
    ) {
        composeTestRule.setContent {
            val card = @Composable { SimComposeRoot { DailyActivityCardContent(state = state, modifier = Modifier.fillMaxWidth()) } }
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
                SimComposeRoot { if (isComposed()) DailyActivityCard(viewModel = viewModel) }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun assertExists(
        tag: String,
        expected: Boolean,
        combination: String,
    ) {
        val count = composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().size
        assertWithMessage("$tag for $combination").that(count).isEqualTo(if (expected) 1 else 0)
    }

    // Equal free space before, between and after the chained elements.
    private fun assertSpread(
        chain: List<DpRect>,
        left: Dp,
        right: Dp,
        tolerance: Float = 0.5f,
    ) {
        val edges = listOf(left) + chain.flatMap { listOf(it.left, it.right) } + listOf(right)
        val gaps = edges.chunked(2).map { (start, end) -> (end - start).value }
        assertThat(gaps).hasSize(chain.size + 1)
        gaps.forEach { assertThat(it).isWithin(tolerance).of(gaps.first()) }
        assertThat(gaps.first()).isGreaterThan(0f)
    }

    private companion object {
        const val DATE = "Nov 15, 2022"

        fun activity(
            enrolments: Int,
            identifications: Int,
            verifications: Int,
        ) = DailyActivityUiState(DailyActivityUi(enrolments, identifications, verifications, DATE))

        val ALL_COUNTS = activity(enrolments = 12, identifications = 34, verifications = 5)
    }
}

// The tolerance of this file's dp assertions (pixel rounding)
private const val DP_TOLERANCE = 0.5f
