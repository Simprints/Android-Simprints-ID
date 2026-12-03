package com.simprints.feature.dashboard.settings.syncinfo

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.core.tools.utils.TimeUtils
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.feature.dashboard.settings.syncinfo.modulecount.ModuleCount
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.feature.login.LoginParams
import com.simprints.infra.composecommon.SimComposeRoot
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.update
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import androidx.appcompat.R as AppCompatR
import com.simprints.infra.resources.R as IDR

/**
 * The sync info routes (handoff section 13.1): [SyncInfoScreen] and [SyncInfoPanel] collect the shell-owned ViewModel's state and
 * effects only while STARTED and composed (CP-S18), map the login effect to the shell lambda once per effect (CP-S4), send the
 * clicks as actions, keep the info popup across restoration (P2-D6), and the standalone screen adapts to the window (section
 * 11.2, 11.3).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SyncInfoScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = mockk<SyncInfoViewModel>(relaxed = true)
    private lateinit var mvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>
    private val shellCalls = mutableListOf<String>()
    private val logins = mutableListOf<LoginParams>()

    private val actions = SyncInfoActions(
        onNavigateUp = { shellCalls += "up" },
        onNavigateToLogin = { logins += it },
        onOpenStandaloneSyncInfo = { shellCalls += "standalone" },
        onSelectModules = { shellCalls += "modules" },
        onOpenAppDetailsSettings = { shellCalls += "appDetails" },
        onOpenWirelessSettings = { shellCalls += "wireless" },
    )

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = SYNC_INFO_IDLE))
    }

    @Test
    fun `standalone route shows the toolbar and the state and follows state updates`() {
        composeTestRule.setContent { SimComposeRoot { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) } }

        composeTestRule.onNodeWithText(composeTestRule.activity.getString(IDR.string.sync_info_title)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.RECORDS_HEADER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOTAL_RECORDS).assertTextEquals(
            composeTestRule.activity.getString(IDR.string.sync_info_records_on_device),
            "1250",
        )

        mvi.state.update { it.copy(syncInfo = it.syncInfo.copy(isLoginPromptSectionVisible = true)) }

        composeTestRule.onNodeWithTag(SyncInfoTags.LOGIN_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `toolbar up calls the up lambda`() {
        composeTestRule.setContent { SimComposeRoot { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) } }

        composeTestRule
            .onNodeWithTag(SyncInfoTags.UP_BUTTON)
            .assertContentDescriptionEquals(composeTestRule.activity.getString(AppCompatR.string.abc_action_bar_up_description))
            .performClick()

        assertThat(shellCalls).containsExactly("up")
        assertThat(SyncInfoTags.UP_BUTTON).isEqualTo("sync_info_btn_up")
    }

    @Test
    fun `clicks are sent to the view model as actions`() {
        mvi.state.update { it.copy(syncInfo = it.syncInfo.copy(isLoginPromptSectionVisible = true)) }
        composeTestRule.setContent { SimComposeRoot { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) } }

        composeTestRule.onNodeWithTag(SyncInfoTags.LOGIN_BUTTON).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(SyncInfoTags.SYNC_RECORDS_BUTTON).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(SyncInfoTags.SYNC_IMAGES_BUTTON).performScrollTo().performClick()

        verify(exactly = 1) { viewModel.onAction(SyncInfoUiAction.RequestLogin) }
        verify(exactly = 1) { viewModel.onAction(SyncInfoUiAction.SyncRecordsClicked) }
        verify(exactly = 1) { viewModel.onAction(SyncInfoUiAction.SyncImagesClicked) }
    }

    @Test
    fun `each login effect navigates to login once with its params`() {
        composeTestRule.setContent { SimComposeRoot { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) } }

        mvi.effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        composeTestRule.waitForIdle()
        mvi.state.update { it.copy(syncInfo = it.syncInfo.copy(isLoginPromptSectionVisible = true)) } // an update does not navigate
        composeTestRule.waitForIdle()
        assertThat(logins).containsExactly(LOGIN_PARAMS)

        mvi.effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        composeTestRule.waitForIdle()

        assertThat(logins).containsExactly(LOGIN_PARAMS, LOGIN_PARAMS)
    }

    // ObserveEffects keeps effects buffered while the view is stopped (compose-ui.md §4), on both routes.
    @Test
    fun `standalone route - a login effect sent while stopped navigates once started again`() {
        assertEffectWhileStopped { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) }
    }

    @Test
    fun `panel route - a login effect sent while stopped navigates once started again`() {
        assertEffectWhileStopped { SyncInfoPanel(viewModel = viewModel, config = SyncInfoHostConfigs.MainCard, actions = actions) }
    }

    // CP-S18: same subscription points as the legacy repeatOnLifecycle(STARTED) collection, so the ViewModel's 5 s stop timeout
    // and its initial-sync re-check run on the same returns (O-11).
    @Test
    fun `standalone route collects the state only while started and composed`() {
        assertCollection { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) }
    }

    @Test
    fun `panel route collects the state only while started and composed`() {
        assertCollection { SyncInfoPanel(viewModel = viewModel, config = SyncInfoHostConfigs.MainCard, actions = actions) }
    }

    @Test
    fun `panel route renders its host config, maps the login effect and sends clicks`() {
        mvi.state.update { it.copy(syncInfo = SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE)) }
        composeTestRule.setContent {
            SimComposeRoot { SyncInfoPanel(viewModel = viewModel, config = SyncInfoHostConfigs.MainCard, actions = actions) }
        }

        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SyncInfoTags.DETAILS_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SyncInfoTags.SYNC_RECORDS_BUTTON).performClick()
        mvi.effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        composeTestRule.waitForIdle()

        assertThat(shellCalls).containsExactly("standalone")
        assertThat(logins).containsExactly(LOGIN_PARAMS)
        verify(exactly = 1) { viewModel.onAction(SyncInfoUiAction.SyncRecordsClicked) }
    }

    // P2-D6: legacy popups were lost on any re-creation (and the screen could not rotate); the Compose popup is saved.
    @Test
    fun `an open info popup survives state restoration`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { SimComposeRoot { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) } }
        composeTestRule
            .onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.ON_STANDBY))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(SyncInfoTags.INFO_DIALOG).assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(SyncInfoTags.INFO_DIALOG).assertIsDisplayed()
        composeTestRule
            .onNodeWithText(composeTestRule.activity.getString(IDR.string.sync_info_details_event_sync_default))
            .assertIsDisplayed()
    }

    @Test
    fun `an open error popup survives state restoration with the error it was opened for`() {
        val error = SyncInfoError(isBackendMaintenance = true, backendMaintenanceEstimatedOutage = 600)
        mvi.state.update {
            it.copy(
                syncInfo = SyncInfo(
                    syncInfoSectionRecords = SyncInfoSectionRecords(
                        recordSyncVisibleState = RecordSyncVisibleState.ERROR,
                        instructionPopupErrorInfo = error,
                    ),
                ),
            )
        }
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            SimComposeRoot { SyncInfoPanel(viewModel = viewModel, config = SyncInfoHostConfigs.LogoutPanel, actions = actions) }
        }
        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.ERROR)).performClick()

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(SyncInfoTags.ERROR_DIALOG).assertIsDisplayed()
        composeTestRule
            .onNodeWithText(
                composeTestRule.activity.getString(
                    IDR.string.error_backend_maintenance_with_time_message,
                    TimeUtils.getFormattedEstimatedOutage(600),
                ),
            ).assertIsDisplayed()
    }

    // Section 11.3: phone landscape
    @Test
    fun `standalone at phone landscape scrolls to every button`() {
        mvi.state.update { it.copy(syncInfo = it.syncInfo.copy(isLoginPromptSectionVisible = true)) }
        setScreen(DpSize(891.dp, 411.dp))

        listOf(
            SyncInfoTags.LOGIN_BUTTON,
            SyncInfoTags.SYNC_RECORDS_BUTTON,
            SyncInfoTags.SYNC_IMAGES_BUTTON,
            SyncInfoTags.MODULE_LIST,
            SyncInfoTags.SELECT_MODULES_BUTTON,
        ).forEach { composeTestRule.onNodeWithTag(it).performScrollTo().assertIsDisplayed() }
        composeTestRule.onNodeWithTag(SyncInfoTags.MODULE_LIST).performScrollTo()
        composeTestRule.onNodeWithTag(SyncInfoTags.moduleItem(1)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON).performClick()
        assertThat(shellCalls).containsExactly("modules")
    }

    // Section 11.3: expanded width keeps the legacy 500dp column, centred
    @Test
    fun `standalone at expanded width keeps the column at most 500dp wide and centred`() {
        setScreen(DpSize(1280.dp, 800.dp))

        listOf(SyncInfoTags.IMAGE_SECTION, SyncInfoTags.MODULE_SECTION).forEach { tag ->
            val section = composeTestRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            // The tag sits inside the section's 8dp padding: 500dp column - 2 x 8dp. ForcedSize lays the content out at a
            // scaled density, so sizes can be off by a fraction of a dp.
            assertThat((section.right - section.left).value).isWithin(1f).of(500f - 16f)
            assertDp((section.left + section.right) / 2, 1280.dp / 2, tolerance = DP_TOLERANCE)
        }
    }

    // Section 11.2: the toolbar pads itself for the status bar; the scrolling column stays above the navigation bar.
    @Test
    fun `standalone content scrolls between the status bar and the navigation bar`() {
        composeTestRule.setContent { SimComposeRoot { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) } }
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).getUnclippedBoundsInRoot()
        val config = composeTestRule.onNodeWithTag(SyncInfoTags.CONFIG_PROGRESS).getUnclippedBoundsInRoot()
        val lastButton = composeTestRule
            .onNodeWithTag(SyncInfoTags.SELECT_MODULES_BUTTON)
            .performScrollTo()
            .getUnclippedBoundsInRoot()

        assertThat(toolbar.top.value).isWithin(1f).of(root.top.value)
        assertDp(config.top, toolbar.bottom, tolerance = DP_TOLERANCE)
        assertThat(toolbar.bottom.value).isGreaterThan((root.top + TEST_STATUS_BAR_HEIGHT).value)
        assertThat(lastButton.bottom.value).isAtMost((root.bottom - TEST_NAVIGATION_BAR_HEIGHT).value + 1f)
    }

    private fun setScreen(size: DpSize) {
        composeTestRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                SimComposeRoot { SyncInfoScreen(viewModel = viewModel, config = SyncInfoHostConfigs.Standalone, actions = actions) }
            }
        }
    }

    private fun assertEffectWhileStopped(route: @Composable () -> Unit) {
        val lifecycleOwner = testLifecycleOwner(Lifecycle.State.RESUMED)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                SimComposeRoot { route() }
            }
        }
        lifecycleOwner.moveTo(Lifecycle.State.CREATED)

        mvi.effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        composeTestRule.waitForIdle()
        assertThat(logins).isEmpty()

        lifecycleOwner.moveTo(Lifecycle.State.STARTED)

        assertThat(logins).containsExactly(LOGIN_PARAMS)
    }

    private fun assertCollection(route: @Composable () -> Unit) {
        val lifecycleOwner = testLifecycleOwner(Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                SimComposeRoot { if (isComposed) route() }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)

        lifecycleOwner.moveTo(Lifecycle.State.STARTED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)

        lifecycleOwner.moveTo(Lifecycle.State.CREATED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)

        lifecycleOwner.moveTo(Lifecycle.State.RESUMED)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)

        isComposed = false
        composeTestRule.waitForIdle()
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(0)
    }

    private fun testLifecycleOwner(state: Lifecycle.State): TestLifecycleOwner {
        lateinit var owner: TestLifecycleOwner
        composeTestRule.runOnUiThread { owner = TestLifecycleOwner().also { it.registry.currentState = state } }
        return owner
    }

    private fun TestLifecycleOwner.moveTo(state: Lifecycle.State) {
        composeTestRule.runOnUiThread { registry.currentState = state }
        composeTestRule.waitForIdle()
    }

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle = registry
    }

    private companion object {
        val LOGIN_PARAMS = LoginParams(projectId = "projectId", userId = TokenizableString.Raw("userId"))

        val SYNC_RECORDS_IDLE = SyncInfoSectionRecords(
            counterTotalRecords = "1250",
            counterRecordsToUpload = "3",
            counterRecordsToDownload = "12",
            recordSyncVisibleState = RecordSyncVisibleState.ON_STANDBY,
            isSyncButtonVisible = true,
            isSyncButtonEnabled = true,
            isFooterSyncInProgressVisible = false,
            isFooterLastSyncTimeVisible = true,
            footerLastSyncMinutesAgo = "5 minutes ago",
        )

        val SYNC_INFO_IDLE = SyncInfo(
            isImageSyncSectionVisible = true,
            syncInfoSectionRecords = SYNC_RECORDS_IDLE,
            syncInfoSectionImages = SyncInfoSectionImages(
                counterImagesToUpload = "0",
                isInstructionDefaultVisible = true,
                isSyncButtonEnabled = true,
                isFooterLastSyncTimeVisible = true,
                footerLastSyncMinutesAgo = "5 minutes ago",
            ),
            syncInfoSectionModules = SyncInfoSectionModules(
                isSectionAvailable = true,
                moduleCounts = listOf(ModuleCount("", 1250), ModuleCount("North", 640)),
            ),
        )
    }
}

// The tolerance of this file's dp assertions (pixel rounding)
private const val DP_TOLERANCE = 1f
