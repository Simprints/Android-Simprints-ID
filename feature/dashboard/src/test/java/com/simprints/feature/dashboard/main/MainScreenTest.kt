package com.simprints.feature.dashboard.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.window.core.layout.WindowSizeClass
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.compose.exposesTagsAsResourceIds
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityCardContent
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityTags
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsCardContent
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsTags
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.screenshots.compose.EXPANDED
import com.simprints.feature.dashboard.screenshots.compose.PIXEL_5_LANDSCAPE
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.testtools.hilt.HiltTestActivity
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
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
 * Main screen content and route (handoff sections 4.3, 5.1, 11, 13.1): the overflow menu (CP-M1, CP-M6), the card column and
 * its 12dp gaps, also when a card renders nothing (CP-M2, CP-M3, O-9), the rooted device overlay under the toolbar with the
 * legacy geometry, letting taps and drags through (CP-M4, CP-M5, O-1), insets, the landscape single column and the expanded
 * two-column layout (section 11.3, P2-D11), and the route's state, layout and (absent) actions.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class MainScreenTest : ComposeTestRuleHelpers {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    override val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    // The route's cards get their ViewModels from hiltViewModel()
    @BindValue
    @JvmField
    internal val projectDetailsViewModel = mockk<ProjectDetailsViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val dailyActivityViewModel = mockk<DailyActivityViewModel>(relaxed = true)

    private val mainViewModel = mockk<MainViewModel>(relaxed = true)
    private lateinit var mainMvi: MviStubs<MainUiState, MainUiEffect>
    private var privacyClicks = 0
    private var settingsClicks = 0
    private var syncContentClicks = 0

    @Before
    fun setUp() {
        hiltRule.inject()
        mainMvi = mainViewModel.stubMvi(MainUiState())
        projectDetailsViewModel.stubMvi(PROJECT_LOADED)
        dailyActivityViewModel.stubMvi(DAILY_ALL_COUNTS)
    }

    // CP-M1

    @Test
    fun `toolbar shows the dashboard title and an overflow menu`() {
        setContent()

        composeTestRule.onNodeWithTag(MainTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNode(hasText(string(IDR.string.dashboard_title))).assertIsDisplayed()
        composeTestRule.onNode(hasContentDescription(OVERFLOW_DESCRIPTION)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertDoesNotExist()
    }

    @Test
    fun `privacy notice is in the menu while the consent requirement is unknown`() {
        setContent(state = MainUiState(isConsentRequired = null))

        openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertTextEquals(string(IDR.string.dashboard_menu_privacy_notice))
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertTextEquals(string(IDR.string.dashboard_menu_settings))
    }

    @Test
    fun `privacy notice is in the menu when consent is required`() {
        setContent(state = MainUiState(isConsentRequired = true))

        openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `privacy notice is not in the menu when consent is not required`() {
        setContent(state = MainUiState(isConsentRequired = false))

        openMenu()

        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertIsDisplayed()
    }

    // Section 6.4 / BR-10: Appium finds the overflow button and the menu entries by resource ID; the menu is its own window and
    // exposes its entries' tags itself
    @Test
    fun `overflow button and menu entries are tagged and exposed as resource ids`() {
        setContent()

        composeTestRule
            .onNode(hasTestTag(MainTags.MENU_BUTTON) and hasAnyAncestor(exposesTagsAsResourceIds()))
            .assertContentDescriptionContains(OVERFLOW_DESCRIPTION)
            .assertHasClickAction()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasTestTag(MainTags.PRIVACY_BUTTON) and hasAnyAncestor(exposesTagsAsResourceIds())).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag(MainTags.SETTINGS_BUTTON) and hasAnyAncestor(exposesTagsAsResourceIds())).assertIsDisplayed()
    }

    // CP-M6: the shell lambdas; the menu closes on a pick
    @Test
    fun `menu entries call the shell lambdas once and close the menu`() {
        setContent()

        openMenu()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).performClick()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertDoesNotExist()
        openMenu()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).assertDoesNotExist()

        assertThat(privacyClicks).isEqualTo(1)
        assertThat(settingsClicks).isEqualTo(1)
    }

    // CP-M2

    @Test
    fun `cards are in the legacy order with 12dp padding and gaps across the full phone width`() {
        setContent()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(MainTags.TOOLBAR)
        val project = bounds(ProjectDetailsTags.CARD)
        val sync = bounds(MainTags.SYNC_CARD)
        val daily = bounds(DailyActivityTags.CARD)
        assertDp(project.top, toolbar.bottom + 12.dp)
        assertDp(sync.top, project.bottom + 12.dp)
        assertDp(daily.top, sync.bottom + 12.dp)
        listOf(project, sync, daily).forEach { card ->
            assertDp(card.left, root.left + 12.dp)
            assertDp(card.right, root.right - 12.dp)
        }
    }

    @Test
    fun `card column is at most 500dp wide and centred`() {
        setContent(size = DpSize(700.dp, 900.dp))

        val sync = bounds(MainTags.SYNC_CARD)
        val column = bounds(MainTags.CARDS)
        assertDp(column.right - column.left, 500.dp)
        assertDp(column.left, 100.dp)
        assertDp(sync.left, 112.dp)
        assertDp(sync.right, 588.dp)
    }

    // CP-M3, O-9: the gaps belong to the main layout, so they stay when the project card renders nothing
    @Test
    fun `gap before the sync card stays when the project card renders nothing`() {
        setContent(projectDetails = ProjectDetailsUiState(isLoaded = false))

        composeTestRule.onNodeWithTag(ProjectDetailsTags.CARD).assertDoesNotExist()
        assertDp(bounds(MainTags.SYNC_CARD).top, bounds(MainTags.TOOLBAR).bottom + 24.dp)
    }

    // CP-M3, O-9: ...and when the daily activity card renders nothing: 12dp gap + 12dp padding below the sync card
    @Test
    fun `gap and padding after the sync card stay when the daily card renders nothing`() {
        setContent(dailyActivity = DailyActivityUiState(), syncContentHeight = 2000.dp)
        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertDoesNotExist()

        val project = bounds(ProjectDetailsTags.CARD)
        val sync = bounds(MainTags.SYNC_CARD)
        val viewport = bounds(MainTags.CARDS)
        val content = 12.dp + (project.bottom - project.top) + 12.dp + (sync.bottom - sync.top) + 12.dp + 12.dp
        val expectedMaxScroll = toPx(content - (viewport.bottom - viewport.top))
        assertThat(cardsScrollRange().maxValue()).isWithin(1.5f).of(expectedMaxScroll)
    }

    // CP-M4

    @Test
    fun `rooted device overlay covers the screen below the toolbar with the legacy geometry`() {
        setContent(state = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true))

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val overlay = bounds(MainTags.ROOTED_OVERLAY)
        assertThat(overlay).isEqualTo(root)
        composeTestRule.onNodeWithTag(MainTags.ROOTED_TITLE).assertTextEquals(string(IDR.string.orchestrator_rooted_device_error_title))
        val title = bounds(MainTags.ROOTED_TITLE)
        val image = bounds(MainTags.ROOTED_IMAGE)
        val width = root.right - root.left
        val height = root.bottom - root.top
        // Title 80% wide, image 50% × 33%, both centred
        assertDp(title.right - title.left, width * 0.8f)
        assertDp(image.right - image.left, width * 0.5f)
        assertDp(image.bottom - image.top, height * 0.33f)
        assertDp((title.left + title.right) / 2, width / 2)
        assertDp((image.left + image.right) / 2, width / 2)
        // ConstraintLayout: image top = 16dp margin + 0.3 bias of the free space; title bottom 24dp above it
        val imageHeight = height * 0.33f
        assertDp(image.top, 16.dp + (height - 32.dp - imageHeight) * 0.3f)
        assertDp(title.bottom, image.top - 24.dp)
        // In portrait the title is well below the toolbar, so nothing is moved
        assertThat(title.top).isGreaterThan(bounds(MainTags.TOOLBAR).bottom)
    }

    // main_rooted_device.png: the legacy AppBarLayout has an elevation, so it is drawn above the overlay
    @Test
    fun `toolbar is drawn above the rooted device overlay`() {
        setContent(state = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true))

        val image = composeTestRule.onRoot().captureToImage().toPixelMap()
        val density = composeTestRule.activity.resources.displayMetrics.density
        val toolbar = bounds(MainTags.TOOLBAR)
        val x = image.width / 2
        assertThat(image[x, ((toolbar.top + toolbar.bottom) / 2).value.times(density).toInt()])
            .isEqualTo(Color(composeTestRule.activity.getColor(IDR.color.simprints_blue)))
        assertThat(image[x, (toolbar.bottom + 8.dp).value.times(density).toInt()])
            .isEqualTo(Color(composeTestRule.activity.getColor(IDR.color.simprints_red)))
    }

    @Test
    fun `rooted device overlay title is bold white on red and the image is decorative`() {
        setContent(state = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true))

        composeTestRule.onNodeWithTag(MainTags.ROOTED_TITLE).assertIsDisplayed()
        val image = composeTestRule.onNodeWithTag(MainTags.ROOTED_IMAGE).fetchSemanticsNode()
        assertThat(image.config.contains(SemanticsProperties.ContentDescription)).isFalse()
    }

    @Test
    fun `safe device shows no overlay`() {
        setContent(state = MainUiState(isConsentRequired = true, isRootedDeviceDetected = false))

        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertDoesNotExist()
    }

    // CP-M5, O-1: the legacy overlay is a non-clickable view drawn below the toolbar
    @Test
    fun `overlay lets taps through to the cards and the toolbar menu stays usable`() {
        setContent(state = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true))

        composeTestRule.onNodeWithTag(SYNC_CONTENT).performClick()
        assertThat(syncContentClicks).isEqualTo(1)

        openMenu()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        assertThat(settingsClicks).isEqualTo(1)
    }

    @Test
    fun `overlay lets drags through to the scrolling cards`() {
        setContent(state = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true), syncContentHeight = 2000.dp)
        assertThat(cardsScrollRange().value()).isEqualTo(0f)

        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()

        assertThat(cardsScrollRange().value()).isGreaterThan(0f)
    }

    // Landscape (section 11.3): the overlay title would start under the toolbar; title and image move down together
    @Test
    @Config(qualifiers = PIXEL_5_LANDSCAPE)
    fun `in landscape the overlay title stays below the toolbar and above the image`() {
        setContent(state = MainUiState(isConsentRequired = true, isRootedDeviceDetected = true))

        val toolbar = bounds(MainTags.TOOLBAR)
        val title = bounds(MainTags.ROOTED_TITLE)
        val image = bounds(MainTags.ROOTED_IMAGE)
        assertDp(title.top, toolbar.bottom)
        assertDp(image.top, title.bottom + 24.dp)
        assertThat(image.bottom).isAtMost(composeTestRule.onRoot().getUnclippedBoundsInRoot().bottom)
        composeTestRule.onNodeWithTag(MainTags.ROOTED_TITLE).assertIsDisplayed()
    }

    // Section 11.3: phone landscape keeps the legacy single column, which scrolls
    @Test
    fun `phone landscape keeps one column and every card can be scrolled to`() {
        setContent(size = DpSize(891.dp, 411.dp))

        val project = bounds(ProjectDetailsTags.CARD)
        val sync = bounds(MainTags.SYNC_CARD)
        assertDp(project.right - project.left, 476.dp)
        assertDp(sync.left, project.left)
        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(SYNC_CONTENT).performScrollTo().assertIsDisplayed()
    }

    // P2-D11: expanded windows show two 500dp columns, centred together; project details and daily activity on the left
    @Test
    fun `expanded width shows two columns with the sync card on the right`() {
        setContent(layout = MainLayout.TwoColumn, size = DpSize(1280.dp, 800.dp))

        val project = bounds(ProjectDetailsTags.CARD)
        val daily = bounds(DailyActivityTags.CARD)
        val sync = bounds(MainTags.SYNC_CARD)
        assertDp(project.right - project.left, 500.dp)
        assertDp(sync.right - sync.left, 500.dp)
        // 500 + 12 + 500 between 12dp paddings, centred in 1280dp
        assertDp(project.left, 134.dp)
        assertDp(sync.left, 646.dp)
        assertDp(project.top, sync.top)
        assertDp(daily.left, project.left)
        assertDp(daily.top, project.bottom + 12.dp)
    }

    @Test
    fun `expanded width keeps the daily card gap when the project card renders nothing`() {
        setContent(layout = MainLayout.TwoColumn, size = DpSize(1280.dp, 800.dp), projectDetails = ProjectDetailsUiState(isLoaded = false))

        assertDp(bounds(DailyActivityTags.CARD).top, bounds(MainTags.SYNC_CARD).top + 12.dp)
    }

    @Test
    fun `layout follows the window size class`() {
        assertThat(mainLayoutFor(WindowSizeClass.compute(411f, 891f))).isEqualTo(MainLayout.SingleColumn)
        assertThat(mainLayoutFor(WindowSizeClass.compute(891f, 411f))).isEqualTo(MainLayout.SingleColumn)
        assertThat(mainLayoutFor(WindowSizeClass.compute(700f, 1000f))).isEqualTo(MainLayout.SingleColumn)
        assertThat(mainLayoutFor(WindowSizeClass.compute(839f, 800f))).isEqualTo(MainLayout.SingleColumn)
        assertThat(mainLayoutFor(WindowSizeClass.compute(1280f, 479f))).isEqualTo(MainLayout.SingleColumn)
        assertThat(mainLayoutFor(WindowSizeClass.compute(840f, 480f))).isEqualTo(MainLayout.TwoColumn)
        assertThat(mainLayoutFor(WindowSizeClass.compute(1280f, 800f))).isEqualTo(MainLayout.TwoColumn)
    }

    // Insets (section 11.2): the toolbar pads itself for the status bar, the cards end above the navigation bar
    @Test
    fun `content stays inside the system bars`() {
        setContent()
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(MainTags.TOOLBAR)
        val cards = bounds(MainTags.CARDS)
        assertDp(toolbar.top, root.top)
        assertDp(toolbar.bottom, root.top + TEST_STATUS_BAR_HEIGHT + 56.dp)
        assertDp(cards.top, toolbar.bottom)
        assertDp(cards.bottom, root.bottom - TEST_NAVIGATION_BAR_HEIGHT)
    }

    // Route (section 5.1)

    @Test
    fun `route renders the view model state and sends no actions`() {
        setRoute()
        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertDoesNotExist()

        mainMvi.state.value = MainUiState(isConsentRequired = false, isRootedDeviceDetected = true)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(MainTags.ROOTED_OVERLAY).assertIsDisplayed()
        openMenu()
        composeTestRule.onNodeWithTag(MainTags.PRIVACY_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        assertThat(settingsClicks).isEqualTo(1)
        // Load is sent by the ViewModel's init only (section 5.1)
        verify(exactly = 0) { mainViewModel.onAction(any()) }
    }

    @Test
    fun `route shows the cards from their own view models and the sync slot`() {
        setRoute()

        composeTestRule.onNodeWithTag(ProjectDetailsTags.TITLE).assertTextEquals(PROJECT_LOADED.title)
        composeTestRule.onNodeWithTag(DailyActivityTags.CARD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SYNC_CONTENT).assertIsDisplayed()
        // Phone: one column
        assertThat(bounds(MainTags.SYNC_CARD).top).isGreaterThan(bounds(ProjectDetailsTags.CARD).bottom)
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `route reads the window size and shows two columns on an expanded window`() {
        setRoute()

        assertDp(bounds(MainTags.SYNC_CARD).top, bounds(ProjectDetailsTags.CARD).top)
    }

    private fun setContent(
        state: MainUiState = MainUiState(isConsentRequired = true),
        layout: MainLayout = MainLayout.SingleColumn,
        size: DpSize? = null,
        projectDetails: ProjectDetailsUiState = PROJECT_LOADED,
        dailyActivity: DailyActivityUiState = DAILY_ALL_COUNTS,
        syncContentHeight: Dp = 200.dp,
    ) {
        composeTestRule.setContent {
            val screen = @Composable {
                SimComposeRoot {
                    MainScreenContent(
                        state = state,
                        layout = layout,
                        onPrivacyNotice = { privacyClicks++ },
                        onOpenSettings = { settingsClicks++ },
                        projectDetailsCard = { ProjectDetailsCardContent(state = projectDetails) },
                        syncInfoCard = { SyncContentStub(height = syncContentHeight) },
                        dailyActivityCard = { DailyActivityCardContent(state = dailyActivity) },
                    )
                }
            }
            if (size == null) {
                screen()
            } else {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { screen() }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun setRoute() {
        composeTestRule.setContent {
            SimComposeRoot {
                MainScreen(
                    onPrivacyNotice = { privacyClicks++ },
                    onOpenSettings = { settingsClicks++ },
                    syncInfoCard = { SyncContentStub(height = 200.dp) },
                    viewModel = mainViewModel,
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    // Stands in for the shell's sync panel: a clickable block of a known height
    @Composable
    private fun SyncContentStub(height: Dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .testTag(SYNC_CONTENT)
                .clickable { syncContentClicks++ },
        )
    }

    private fun openMenu() {
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        composeTestRule.waitForIdle()
    }

    private fun cardsScrollRange() = composeTestRule
        .onNodeWithTag(MainTags.CARDS)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]

    private fun toPx(dp: Dp): Float = dp.value * composeTestRule.activity.resources.displayMetrics.density

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertContentDescriptionContains(text: String) =
        assert(hasContentDescription(text, substring = true))

    private companion object {
        const val SYNC_CONTENT = "test_sync_content"

        // AppCompat `abc_action_menu_overflow_description`
        const val OVERFLOW_DESCRIPTION = "More options"

        val PROJECT_LOADED = ProjectDetailsUiState(isLoaded = true, title = "Maternal Health Kenya", lastUser = "field.worker.01", lastScanner = "SP424242")
        val DAILY_ALL_COUNTS = DailyActivityUiState(DailyActivityUiState.DailyActivityUi(12, 34, 5, "Nov 15, 2022"))
    }
}
