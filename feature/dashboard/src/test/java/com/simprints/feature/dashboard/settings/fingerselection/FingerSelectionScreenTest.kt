package com.simprints.feature.dashboard.settings.fingerselection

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
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.ManualLifecycleOwner
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.assertCollectors
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.feature.dashboard.screenshots.compose.EXPANDED
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import com.simprints.infra.resources.R as IDR

/**
 * Finger selection content and route (handoff sections 4.9, 5.7, 11, 13.1): toolbar and up (CP-F1), the fixed header row and the
 * sections in order with localised names and counts (CP-F1, CP-F2), the header row alone while nothing is loaded or nothing is
 * configured (CP-F3), `Load` on each entry into composition (CP-F4), insets, the landscape and expanded layouts (section 11.3) and the
 * route's collection while STARTED. Up's pop is the host's (DashboardNavHostTest, CP-F5).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class FingerSelectionScreenTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = mockk<FingerSelectionViewModel>(relaxed = true)
    private lateinit var mvi: MviStubs<FingerSelectionUiState, FingerSelectionUiEffect>

    private var upClicks = 0
    private var state by mutableStateOf(FingerSelectionUiState())

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(FingerSelectionUiState())
    }

    // CP-F1

    @Test
    fun `toolbar shows the title with up, which calls the up lambda`() {
        setContent(TWO_SDKS)

        composeTestRule
            .onNode(hasText(string(IDR.string.dashboard_select_fingers_title)) and hasAnyAncestor(hasTestTag(FingerSelectionTags.TOOLBAR)))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.UP_BUTTON).assertHasClickAction().performClick()

        assertThat(upClicks).isEqualTo(1)
    }

    @Test
    fun `header row splits the width 70 30 above the divider and the list starts 8dp below it`() {
        setContent(TWO_SDKS)

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(FingerSelectionTags.TOOLBAR)
        val finger = bounds(FingerSelectionTags.FINGER_HEADER)
        val quantity = bounds(FingerSelectionTags.QUANTITY_HEADER)
        composeTestRule
            .onNodeWithTag(FingerSelectionTags.FINGER_HEADER)
            .assertTextEquals(string(IDR.string.dashboard_select_fingers_finger_label))
        composeTestRule
            .onNodeWithTag(FingerSelectionTags.QUANTITY_HEADER)
            .assertTextEquals(string(IDR.string.dashboard_select_fingers_quantity_label))
        assertDp(finger.top, toolbar.bottom)
        assertDp(finger.left, root.left)
        assertDp(finger.right, (root.right - root.left) * 0.7f)
        assertDp(quantity.left, (root.right - root.left) * 0.7f)
        assertDp(quantity.right, root.right)
        // 1dp divider, then the RecyclerView's 8dp top margin
        assertDp(bounds(FingerSelectionTags.CONTENT).top, finger.bottom + 1.dp + 8.dp)
    }

    // CP-F2

    @Test
    fun `sections are listed in order with the sdk names and the localised fingers and counts`() {
        setContent(TWO_SDKS)

        val rows = listOf(
            FingerSelectionTags.sdkHeader(SIM_MATCHER) to listOf(SIM_MATCHER),
            FingerSelectionTags.fingerItem(SIM_MATCHER, TemplateIdentifier.LEFT_THUMB) to
                listOf(string(IDR.string.fingerprint_capture_finger_l_1), "1"),
            FingerSelectionTags.fingerItem(SIM_MATCHER, TemplateIdentifier.RIGHT_THUMB) to
                listOf(string(IDR.string.fingerprint_capture_finger_r_1), "2"),
            FingerSelectionTags.sdkHeader(NEC) to listOf(NEC),
            FingerSelectionTags.fingerItem(NEC, TemplateIdentifier.LEFT_INDEX_FINGER) to
                listOf(string(IDR.string.fingerprint_capture_finger_l_2), "3"),
        )
        rows.forEach { (tag, texts) -> composeTestRule.onNodeWithTag(tag).assertTextEquals(*texts.toTypedArray()) }
        val tops = rows.map { (tag, _) -> bounds(tag).top.value }
        assertThat(tops).isInStrictOrder()
        // A finger row spans the full width (the legacy match_parent item)
        val row = bounds(FingerSelectionTags.fingerItem(SIM_MATCHER, TemplateIdentifier.LEFT_THUMB))
        assertDp(row.left, 0.dp)
        assertDp(row.right, composeTestRule.onRoot().getUnclippedBoundsInRoot().right)
    }

    @Test
    fun `every localised finger name is shown`() {
        val fingers = TemplateIdentifier.entries.filter { it != TemplateIdentifier.NONE }
        setContent(FingerSelectionUiState(listOf(FingerSelectionSection(SIM_MATCHER, fingers.map { FingerSelectionItem(it, 1) }))))

        fingers.forEach { finger ->
            composeTestRule
                .onNodeWithTag(FingerSelectionTags.CONTENT)
                .performScrollToNode(hasTestTag(FingerSelectionTags.fingerItem(SIM_MATCHER, finger)))
            composeTestRule
                .onNodeWithTag(FingerSelectionTags.fingerItem(SIM_MATCHER, finger))
                .assertTextEquals(string(finger.nameRes()), "1")
        }
    }

    // Section 11.4: a finger row is one node (name, count)
    @Test
    fun `finger rows are single accessible nodes`() {
        setContent(TWO_SDKS)

        composeTestRule
            .onNode(hasText(string(IDR.string.fingerprint_capture_finger_l_1)))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag))
            .assertTextEquals(string(IDR.string.fingerprint_capture_finger_l_1), "1")
    }

    // CP-F3

    @Test
    fun `nothing loaded and nothing configured show the header row only`() {
        listOf(FingerSelectionUiState(), FingerSelectionUiState(sections = emptyList())).forEach { initial ->
            state = initial
            if (initial.sections == null) setContent(initial) else composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(FingerSelectionTags.FINGER_HEADER).assertIsDisplayed()
            composeTestRule.onNodeWithTag(FingerSelectionTags.QUANTITY_HEADER).assertIsDisplayed()
            assertThat(listChildren()).isEqualTo(0)
        }
    }

    @Test
    fun `a section without fingers keeps its sdk name`() {
        setContent(FingerSelectionUiState(listOf(FingerSelectionSection(SIM_MATCHER, emptyList()), TWO_SDKS.sections!![1])))

        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader(SIM_MATCHER)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader(NEC)).assertIsDisplayed()
        assertThat(listChildren()).isEqualTo(3)
    }

    // Insets (section 11.2)

    @Test
    fun `header sits below the toolbar and the last row scrolls above the navigation bar`() {
        setContent(LONG)
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(FingerSelectionTags.TOOLBAR)
        assertDp(toolbar.top, root.top)
        assertDp(toolbar.bottom, root.top + TEST_STATUS_BAR_HEIGHT + 56.dp)
        assertDp(bounds(FingerSelectionTags.FINGER_HEADER).top, toolbar.bottom)
        // The list scrolls behind the navigation bar; its last row ends above it
        assertDp(bounds(FingerSelectionTags.CONTENT).bottom, root.bottom)
        val last = FingerSelectionTags.fingerItem(
            NEC,
            LONG.sections!!
                .last()
                .items
                .last()
                .finger,
        )
        composeTestRule.onNodeWithTag(FingerSelectionTags.CONTENT).performScrollToNode(hasTestTag(last))
        assertDp(bounds(last).bottom, root.bottom - TEST_NAVIGATION_BAR_HEIGHT)
    }

    // Section 11.3

    @Test
    fun `phone landscape keeps the legacy full width and every row is reachable`() {
        setContent(LONG, size = DpSize(891.dp, 411.dp))

        assertDp(bounds(FingerSelectionTags.FINGER_HEADER).left, 0.dp)
        assertDp(bounds(FingerSelectionTags.QUANTITY_HEADER).right, 891.dp)
        LONG.sections!!.forEach { section ->
            val tags = listOf(FingerSelectionTags.sdkHeader(section.sdkName)) +
                section.items.map { FingerSelectionTags.fingerItem(section.sdkName, it.finger) }
            tags.forEach { tag ->
                composeTestRule.onNodeWithTag(FingerSelectionTags.CONTENT).performScrollToNode(hasTestTag(tag))
                composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
            }
        }
        composeTestRule.onNodeWithTag(FingerSelectionTags.UP_BUTTON).assertIsDisplayed().performClick()
        assertThat(upClicks).isEqualTo(1)
    }

    @Test
    fun `expanded layout centres the header and the rows at most 500dp wide`() {
        setContent(TWO_SDKS, size = DpSize(1280.dp, 800.dp), layout = ContentWidthLayout.Constrained)

        val row = bounds(FingerSelectionTags.fingerItem(SIM_MATCHER, TemplateIdentifier.LEFT_THUMB))
        assertDp(row.left, 390.dp)
        assertDp(row.right, 890.dp)
        assertDp(bounds(FingerSelectionTags.FINGER_HEADER).left, 390.dp)
        assertDp(bounds(FingerSelectionTags.QUANTITY_HEADER).right, 890.dp)
        // The whole width still scrolls (the list is not constrained)
        val content = bounds(FingerSelectionTags.CONTENT)
        assertDp(content.right - content.left, 1280.dp)
    }

    // Route (section 5.7)

    @Test
    fun `route renders the view model state and up calls only the up lambda`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))
        assertThat(listChildren()).isEqualTo(0)

        mvi.state.value = TWO_SDKS
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader(NEC)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FingerSelectionTags.UP_BUTTON).performClick()

        assertThat(upClicks).isEqualTo(1)
        verify(exactly = 1) { viewModel.onAction(any()) }
    }

    // CP-F4: Load once per entry into composition (legacy: every onViewCreated), not on a state change, a stop/start or a resume
    @Test
    fun `route sends load each time it enters composition`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner) { isComposed }
        verifyLoad(times = 1)

        mvi.state.value = TWO_SDKS
        composeTestRule.waitForIdle()
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        verifyLoad(times = 1)

        isComposed = false
        composeTestRule.waitForIdle()
        isComposed = true
        composeTestRule.waitForIdle()
        verifyLoad(times = 2)
    }

    @Test
    fun `route collects state and effects only while started and composed`() {
        val effects = MutableSharedFlow<FingerSelectionUiEffect>()
        every { viewModel.uiEffect } returns effects
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner) { isComposed }
        assertCollectors(0, mvi.state, effects)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        assertCollectors(1, mvi.state, effects)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        assertCollectors(0, mvi.state, effects)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        assertCollectors(1, mvi.state, effects)

        isComposed = false
        composeTestRule.waitForIdle()
        assertCollectors(0, mvi.state, effects)
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `route constrains the content on an expanded window`() {
        mvi.state.value = TWO_SDKS
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val middle = (root.left + root.right) / 2
        val row = bounds(FingerSelectionTags.fingerItem(SIM_MATCHER, TemplateIdentifier.LEFT_THUMB))
        assertDp(row.left, middle - 250.dp)
        assertDp(row.right, middle + 250.dp)
    }

    // With the real ViewModel: the configuration's fingers per SDK, counted (PC-70, PC-72)
    @Test
    fun `with the real view model the configured fingers are shown per sdk with their counts`() {
        val viewModels = TestFingerSelectionViewModels()
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED), viewModels.create())

        assertThat(viewModels.loads).isEqualTo(1)
        composeTestRule
            .onNodeWithTag(FingerSelectionTags.fingerItem(SIM_MATCHER, TemplateIdentifier.LEFT_THUMB))
            .assertTextEquals(string(IDR.string.fingerprint_capture_finger_l_1), "2")
        composeTestRule.onNodeWithTag(FingerSelectionTags.CONTENT).performScrollToNode(hasTestTag(FingerSelectionTags.sdkHeader(NEC)))
        composeTestRule.onNodeWithTag(FingerSelectionTags.sdkHeader(NEC)).assertIsDisplayed()
    }

    private fun setContent(
        initial: FingerSelectionUiState,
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
            FingerSelectionScreenContent(state = state, layout = layout, onNavigateUp = { upClicks++ })
        }
    }

    private fun setRoute(
        lifecycleOwner: ManualLifecycleOwner,
        viewModel: FingerSelectionViewModel = this.viewModel,
        isComposed: () -> Boolean = { true },
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                SimComposeRoot {
                    if (isComposed()) {
                        FingerSelectionScreen(onNavigateUp = { upClicks++ }, viewModel = viewModel)
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun verifyLoad(times: Int) {
        verify(exactly = times) { viewModel.onAction(FingerSelectionUiAction.Load) }
    }

    // Composed items of the list (headers and rows)
    private fun listChildren(): Int = composeTestRule
        .onAllNodesWithTag(FingerSelectionTags.CONTENT)
        .fetchSemanticsNodes()
        .single()
        .children.size

    private companion object {
        const val SIM_MATCHER = "SimMatcher"
        const val NEC = "NEC"

        val TWO_SDKS = FingerSelectionUiState(
            sections = listOf(
                FingerSelectionSection(
                    SIM_MATCHER,
                    listOf(
                        FingerSelectionItem(TemplateIdentifier.LEFT_THUMB, 1),
                        FingerSelectionItem(TemplateIdentifier.RIGHT_THUMB, 2),
                    ),
                ),
                FingerSelectionSection(NEC, listOf(FingerSelectionItem(TemplateIdentifier.LEFT_INDEX_FINGER, 3))),
            ),
        )

        // Every finger in both SDKs: longer than a phone screen
        val LONG = FingerSelectionUiState(
            sections = listOf(SIM_MATCHER, NEC).map { sdk ->
                FingerSelectionSection(
                    sdk,
                    TemplateIdentifier.entries.filter { it != TemplateIdentifier.NONE }.map { FingerSelectionItem(it, 1) },
                )
            },
        )
    }
}
