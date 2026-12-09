package com.simprints.feature.dashboard.settings.syncinfo

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertAny
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.core.tools.utils.TimeUtils
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.compose.exposesTagsAsResourceIds
import com.simprints.feature.dashboard.compose.touchOutsideDialog
import com.simprints.feature.dashboard.settings.syncinfo.modulecount.ModuleCount
import com.simprints.infra.composecommon.SimComposeRoot
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/**
 * [SyncInfoContent] against fragment_sync_info.xml for the three host configurations (handoff CP-S1…CP-S15, section 4.6): what
 * each host shows, counters and spinners, instructions and their clicks, INVISIBLE (present without semantics, space kept) versus
 * GONE (absent), buttons, footers, the image and module sections, popups, and the default render. Mirrors the legacy
 * SyncInfoFragmentTest.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // captureToImage
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SyncInfoContentTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private var syncInfo by mutableStateOf(SyncInfo())
    private var popup by mutableStateOf<SyncInfoPopup?>(null)
    private val uiActions = mutableListOf<SyncInfoUiAction>()
    private val shellCalls = mutableListOf<String>()
    private val popupChanges = mutableListOf<SyncInfoPopup?>()

    private val actions = SyncInfoShellActions(
        onNavigateToLogin = { shellCalls += "login" },
        onSelectModules = { shellCalls += "modules" },
        onOpenAppDetailsSettings = { shellCalls += "appDetails" },
        onOpenWirelessSettings = { shellCalls += "wireless" },
        results = emptyFlow(),
    )

    // Host configuration (CP-S1, CP-S3, CP-S14, section 4.6)

    @Test
    fun `standalone shows section headers, dividers, the image section and the module list, and no status header`() {
        setContent(SyncInfoHostConfigs.Standalone, FULLY_VISIBLE)

        listOf(
            SyncInfoTags.RECORDS_HEADER to IDR.string.sync_info_section_record_sync,
            SyncInfoTags.IMAGES_HEADER to IDR.string.sync_info_section_image_sync,
            SyncInfoTags.MODULES_HEADER to IDR.string.sync_info_section_module_selection,
        ).forEach { (tag, text) -> node(tag).assertTextEquals(string(text).uppercase()) }
        assertHeight(SyncInfoTags.RECORDS_DIVIDER, 4.dp)
        assertHeight(SyncInfoTags.IMAGES_DIVIDER, 4.dp)
        node(SyncInfoTags.IMAGE_SECTION).assertExists()
        node(SyncInfoTags.MODULE_LIST).assertExists()
        listOf(
            SyncInfoTags.STATUS_HEADER,
            SyncInfoTags.SECTION_FOOTER,
            SyncInfoTags.COMBO_IMAGES_TO_UPLOAD,
        ).forEach { node(it).assertDoesNotExist() }
    }

    @Test
    fun `main card shows the status header with details and the footer, and hides headers, dividers, images and the list`() {
        setContent(SyncInfoHostConfigs.MainCard, FULLY_VISIBLE)

        node(SyncInfoTags.STATUS_HEADER).assertExists()
        node(SyncInfoTags.DETAILS_BUTTON).assertIsDisplayed()
        assertHeight(SyncInfoTags.SECTION_FOOTER, 4.dp)
        listOf(
            SyncInfoTags.RECORDS_HEADER,
            SyncInfoTags.RECORDS_DIVIDER,
            SyncInfoTags.IMAGES_DIVIDER,
            SyncInfoTags.IMAGE_SECTION,
            SyncInfoTags.COMBO_IMAGES_TO_UPLOAD,
            SyncInfoTags.MODULE_LIST,
        ).forEach { node(it).assertDoesNotExist() }
        // FULLY_VISIBLE has no module selected, so the section shows (without the list) for selecting some
        node(SyncInfoTags.MODULE_SECTION).assertExists()
    }

    @Test
    fun `logout panel shows the status header without details, the combined image counter and the footer`() {
        setContent(SyncInfoHostConfigs.LogoutPanel, FULLY_VISIBLE)

        node(SyncInfoTags.STATUS_HEADER).assertExists()
        node(SyncInfoTags.COMBO_IMAGES_TO_UPLOAD).assertExists()
        node(SyncInfoTags.SECTION_FOOTER).assertExists()
        listOf(
            SyncInfoTags.DETAILS_BUTTON,
            SyncInfoTags.RECORDS_HEADER,
            SyncInfoTags.IMAGE_SECTION,
            SyncInfoTags.MODULE_LIST,
        ).forEach { node(it).assertDoesNotExist() }
    }

    // CP-S2: INVISIBLE, the white strip keeps its height
    @Test
    fun `configuration progress is invisible but keeps its space, and shows while the configuration loads`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(isConfigurationLoadingProgressBarVisible = false))
        assertPresentWithoutSemantics(SyncInfoTags.CONFIG_PROGRESS)
        assertHeight(SyncInfoTags.CONFIG_PROGRESS, 4.dp)

        syncInfo = SyncInfo(isConfigurationLoadingProgressBarVisible = true)

        node(SyncInfoTags.CONFIG_PROGRESS)
            .onChildren()
            .assertAny(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
        assertHeight(SyncInfoTags.CONFIG_PROGRESS, 4.dp)
    }

    // CP-S15
    @Test
    fun `before any value the default sync info is rendered`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo())

        listOf(SyncInfoTags.TOTAL_RECORDS, SyncInfoTags.RECORDS_TO_UPLOAD, SyncInfoTags.RECORDS_TO_DOWNLOAD).forEach {
            assertSpinner(it)
        }
        RecordSyncVisibleState.entries.forEach { node(SyncInfoTags.recordsInstruction(it)).assertDoesNotExist() }
        node(SyncInfoTags.IMAGE_SECTION).assertDoesNotExist()
        node(SyncInfoTags.MODULE_SECTION).assertDoesNotExist()
        node(SyncInfoTags.RELOGIN_SECTION).assertDoesNotExist()
        assertPresentWithoutSemantics(SyncInfoTags.CONFIG_PROGRESS)
        assertPresentWithoutSemantics(SyncInfoTags.RECORDS_PROGRESS)
        // The default state's button (disabled) and the "sync in progress" footer default are not shown on the standalone host
        node(SyncInfoTags.SYNC_RECORDS_BUTTON).assertIsNotEnabled()
        node(SyncInfoTags.FOOTER_SYNC_IN_PROGRESS).assertDoesNotExist()
    }

    // CP-S5

    @Test
    fun `counters show their values and a spinner while a value is blank`() {
        setContent(SyncInfoHostConfigs.LogoutPanel, SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE))

        node(SyncInfoTags.TOTAL_RECORDS).assertTextEquals(string(IDR.string.sync_info_records_on_device), "1250")
        node(SyncInfoTags.RECORDS_TO_UPLOAD).assertTextEquals(string(IDR.string.sync_info_records_to_up_sync), "3")
        node(SyncInfoTags.RECORDS_TO_DOWNLOAD).assertTextEquals(string(IDR.string.sync_info_records_to_down_sync), "12")
        node(SyncInfoTags.COMBO_IMAGES_TO_UPLOAD).assertTextEquals(string(IDR.string.sync_info_images_to_up_sync), "24")
        node(SyncInfoTags.TOTAL_RECORDS).onChildren().assertCountEquals(0)

        syncInfo = SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(counterTotalRecords = " ", counterImagesToUpload = ""))

        node(SyncInfoTags.TOTAL_RECORDS).assertTextEquals(string(IDR.string.sync_info_records_on_device))
        assertSpinner(SyncInfoTags.TOTAL_RECORDS)
        assertSpinner(SyncInfoTags.COMBO_IMAGES_TO_UPLOAD)
        node(SyncInfoTags.RECORDS_TO_UPLOAD).assertTextEquals(string(IDR.string.sync_info_records_to_up_sync), "3")
    }

    @Test
    fun `records to download counter is gone when the state hides it`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE))
        node(SyncInfoTags.RECORDS_TO_DOWNLOAD).assertExists()

        syncInfo = SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(isCounterRecordsToDownloadVisible = false))

        node(SyncInfoTags.RECORDS_TO_DOWNLOAD).assertDoesNotExist()
    }

    // Section 11.4: one node per row, legacy icon descriptions
    @Test
    fun `counter rows are single accessibility nodes 48dp high with the legacy icon descriptions`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            FULLY_VISIBLE.copy(syncInfoSectionRecords = SYNC_RECORDS_IDLE, syncInfoSectionImages = SYNC_IMAGES_IDLE),
        )

        listOf(
            SyncInfoTags.TOTAL_RECORDS to IDR.string.sync_info_records_on_device,
            SyncInfoTags.RECORDS_TO_UPLOAD to IDR.string.sync_info_records_to_up_sync,
            SyncInfoTags.RECORDS_TO_DOWNLOAD to IDR.string.sync_info_records_to_down_sync,
            SyncInfoTags.IMAGES_TO_UPLOAD to IDR.string.sync_info_images_to_up_sync,
        ).forEach { (tag, description) ->
            node(tag)
                .assertContentDescriptionEquals(string(description))
                .assertHeightIsEqualTo(48.dp)
                .onChildren()
                .assertCountEquals(0)
        }
    }

    // CP-S3

    @Test
    fun `details link opens the standalone screen from anywhere on the header row, as the full-width legacy link view`() {
        setContent(SyncInfoHostConfigs.MainCard, SyncInfo())

        node(SyncInfoTags.DETAILS_BUTTON)
            .assertTextEquals(string(IDR.string.sync_info_header_settings_button))
            .performClick()
        // Over the "Sync status" title, at the start of the row
        node(SyncInfoTags.STATUS_HEADER).performTouchInput { click(Offset(24f, centerY)) }

        assertThat(shellCalls).containsExactly("standalone", "standalone")
        composeTestRule.onNodeWithText(string(IDR.string.sync_info_header_title)).assertIsDisplayed()
    }

    @Test
    fun `details link is an underlined span, as the styled string`() {
        setContent(SyncInfoHostConfigs.MainCard, SyncInfo())

        val spans = annotatedText(SyncInfoTags.DETAILS_BUTTON).spanStyles

        assertThat(spans.map { it.item.textDecoration }).contains(TextDecoration.Underline)
    }

    @Test
    fun `status header overlaps the next section by 8dp`() {
        setContent(SyncInfoHostConfigs.MainCard, SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE))

        val header = bounds(SyncInfoTags.STATUS_HEADER)
        val firstRow = bounds(SyncInfoTags.TOTAL_RECORDS)

        // Without the overlap the records section (8dp padding) would start at the header's bottom.
        assertDp(firstRow.top - 8.dp, header.bottom - 8.dp, tolerance = DP_TOLERANCE)
    }

    // Re-login (CP-S4)

    @Test
    fun `re-login section shows only when the state asks for it and its button requests login`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo())
        node(SyncInfoTags.RELOGIN_SECTION).assertDoesNotExist()

        syncInfo = SyncInfo(isLoginPromptSectionVisible = true)

        composeTestRule.onNodeWithText(string(IDR.string.sync_info_re_login_required)).assertIsDisplayed()
        node(SyncInfoTags.LOGIN_BUTTON)
            .assertTextEquals(string(IDR.string.login_log_in_button).uppercase())
            .performClick()
        assertThat(uiActions).containsExactly(SyncInfoUiAction.RequestLogin)
    }

    // Instructions (CP-S6)

    @Test
    fun `each records sync state shows only its own instruction`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo())
        val expected = mapOf(
            RecordSyncVisibleState.ON_STANDBY to IDR.string.sync_info_instruction_records,
            RecordSyncVisibleState.COMM_CARE_ERROR to IDR.string.sync_info_instruction_comm_care_permission,
            RecordSyncVisibleState.OFFLINE_ERROR to IDR.string.sync_info_instruction_error_offline,
            RecordSyncVisibleState.NO_MODULES_ERROR to IDR.string.sync_info_instruction_error_no_modules,
            RecordSyncVisibleState.ERROR to IDR.string.sync_info_instruction_error,
        )

        RecordSyncVisibleState.entries.forEach { state ->
            syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = state))
            composeTestRule.waitForIdle()

            RecordSyncVisibleState.entries.forEach { other ->
                val tag = SyncInfoTags.recordsInstruction(other)
                val text = expected[other]
                if (other == state && text != null) {
                    node(tag).assertIsDisplayed().assertHasClickAction().assertTextEquals(styledString(text))
                } else {
                    node(tag).assertDoesNotExist()
                }
            }
        }
    }

    @Test
    fun `instructions keep the orange underlined link span of the styled strings`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            FULLY_VISIBLE.copy(syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = RecordSyncVisibleState.ON_STANDBY)),
        )

        listOf(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.ON_STANDBY), SyncInfoTags.MODULES_INSTRUCTION).forEach { tag ->
            val link = annotatedText(tag).spanStyles.map { it.item }
            assertThat(link.map { it.textDecoration }).contains(TextDecoration.Underline)
            assertThat(link.map { it.color }).contains(Color(0xFFFF7C00))
        }
    }

    @Test
    fun `records instruction clicks open the info popup, the app details, the wireless settings and module selection`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo())

        clickRecordsInstruction(RecordSyncVisibleState.ON_STANDBY)
        assertThat(popupChanges.last()).isEqualTo(SyncInfoPopup.RecordsInfo)
        node(SyncInfoTags.INFO_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(IDR.string.sync_info_details_event_sync_default)).assertIsDisplayed()
        node(SyncInfoTags.OK_BUTTON).performClick()
        node(SyncInfoTags.INFO_DIALOG).assertDoesNotExist()

        clickRecordsInstruction(RecordSyncVisibleState.COMM_CARE_ERROR)
        clickRecordsInstruction(RecordSyncVisibleState.OFFLINE_ERROR)
        clickRecordsInstruction(RecordSyncVisibleState.NO_MODULES_ERROR)

        assertThat(shellCalls).containsExactly("appDetails", "wireless", "modules").inOrder()
        assertThat(uiActions).isEmpty()
    }

    // The progress block (INVISIBLE) is drawn over the instruction lines, as in the legacy FrameLayout.
    @Test
    fun `the hidden progress block keeps its space and lets clicks reach the instruction beneath`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = RecordSyncVisibleState.ON_STANDBY)),
        )
        assertPresentWithoutSemantics(SyncInfoTags.RECORDS_PROGRESS)
        val progress = bounds(SyncInfoTags.RECORDS_PROGRESS)
        val instruction = bounds(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.ON_STANDBY))
        assertThat(progress.bottom.value).isWithin(1f).of(instruction.bottom.value)
        assertThat((progress.bottom - progress.top).value).isGreaterThan(0f)

        node(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.ON_STANDBY)).performClick()

        assertThat(popupChanges).containsExactly(SyncInfoPopup.RecordsInfo)
    }

    // Section 11.4 (deviation recorded in the handoff): Compose's minimum touch target gives the short links a 48dp target
    // without changing the legacy layout.
    @Test
    fun `a tap just above a short instruction line still opens it`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = RecordSyncVisibleState.ERROR)),
        )
        val tag = SyncInfoTags.recordsInstruction(RecordSyncVisibleState.ERROR)
        val height = bounds(tag).let { it.bottom - it.top }
        assertThat(height.value).isLessThan(40f)

        node(tag).performTouchInput { click(Offset(centerX, -4.dp.toPx())) }

        assertThat(popupChanges).hasSize(1)
    }

    // CP-S6, CP-S7: the error popup shows the message for the error, and keeps it, as the legacy AlertDialog kept its text
    @Test
    fun `error instruction opens the error popup for the error at the time of the click`() {
        val error = SyncInfoError(isBackendMaintenance = true, backendMaintenanceEstimatedOutage = 600)
        setContent(SyncInfoHostConfigs.Standalone, errorState(error))

        clickRecordsInstruction(RecordSyncVisibleState.ERROR)
        syncInfo = errorState(SyncInfoError(isTooManyRequests = true))

        assertThat(popupChanges).containsExactly(SyncInfoPopup.Error(error))
        node(SyncInfoTags.ERROR_DIALOG).assertIsDisplayed()
        val expected = composeTestRule.activity.getString(
            IDR.string.error_backend_maintenance_with_time_message,
            TimeUtils.getFormattedEstimatedOutage(600),
        )
        composeTestRule.onNodeWithText(expected).assertIsDisplayed()
    }

    @Test
    fun `popups close with OK, back and a touch outside, and expose their tags as resource IDs`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo())
        popup = SyncInfoPopup.ModulesInfo

        composeTestRule
            .onNode(hasTestTag(SyncInfoTags.INFO_DIALOG) and exposesTagsAsResourceIds())
            .assertIsDisplayed()
        node(SyncInfoTags.OK_BUTTON).assertTextEquals(string(IDR.string.sync_info_details_ok).uppercase())
        composeTestRule.onNodeWithText(string(IDR.string.sync_info_details_module_selection)).assertIsDisplayed()

        node(SyncInfoTags.OK_BUTTON).performClick()
        assertThat(popupChanges).containsExactly(null)

        popup = SyncInfoPopup.ImagesInfo
        composeTestRule.waitForIdle()
        Espresso.pressBack()
        composeTestRule.waitForIdle()
        assertThat(popupChanges).containsExactly(null, null)

        popup = SyncInfoPopup.Error(SyncInfoError())
        composeTestRule.onNode(hasTestTag(SyncInfoTags.ERROR_DIALOG) and exposesTagsAsResourceIds()).assertIsDisplayed()
        touchOutsideDialog()
        composeTestRule.waitForIdle()
        assertThat(popupChanges).containsExactly(null, null, null)
        node(SyncInfoTags.ERROR_DIALOG).assertDoesNotExist()
    }

    // Progress, block and button (CP-S8, CP-S9, CP-S10)

    @Test
    fun `records progress shows one line per part and the bar at the percentage`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            SyncInfo(
                syncInfoSectionRecords = SyncInfoSectionRecords(
                    isProgressVisible = true,
                    progress = SyncProgressInfo(progressParts = listOf(ONGOING_PART, PENDING_PART), progressBarPercentage = 42),
                ),
            ),
        )

        val records = string(IDR.string.sync_info_item_record_or_event)
        val images = string(IDR.string.sync_info_item_image)
        composeTestRule
            .onNodeWithText(
                composeTestRule.activity.getString(IDR.string.sync_info_progress_ongoing, records, 3, 10) + "\n" +
                    composeTestRule.activity.getString(IDR.string.sync_info_progress_pending, images),
            ).assertIsDisplayed()
        node(SyncInfoTags.RECORDS_PROGRESS)
            .onChildren()
            .assertAny(hasProgressBarRangeInfo(ProgressBarRangeInfo(0.42f, 0f..1f)))
    }

    @Test
    fun `instruction or progress and the button sit at the bottom of a fixed 110dp block above a 20dp footer`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE))
        val lastCounter = bounds(SyncInfoTags.RECORDS_TO_DOWNLOAD)
        val button = bounds(SyncInfoTags.SYNC_RECORDS_BUTTON)
        val footer = bounds(SyncInfoTags.FOOTER_LAST_SYNC)
        assertDp(button.bottom - lastCounter.bottom, 110.dp, tolerance = DP_TOLERANCE)
        assertDp(footer.top, button.bottom, tolerance = DP_TOLERANCE)
        // The button node is its 56dp footprint (container drawn inside 6dp insets, as MaterialButton)
        assertDp(button.bottom - button.top, 56.dp, tolerance = DP_TOLERANCE)
    }

    // The button's top inset touches the instruction line above it; legacy MaterialButton bounds include the inset, so a tap
    // there syncs. It must not open the info popup of the instruction (whose own touch target would reach into the inset).
    @Test
    fun `a tap in the records button's top inset syncs records, not the instruction above`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE))
        val instruction = bounds(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.ON_STANDBY))
        // The footprint ends where the footer starts (fixed 110dp block); its top is 56dp above.
        val footprintTop = bounds(SyncInfoTags.FOOTER_LAST_SYNC).top - 56.dp
        assertThat((footprintTop - instruction.bottom).value).isLessThan(8f)

        tapAt(footprintTop + 1.dp)

        assertThat(uiActions).containsExactly(SyncInfoUiAction.SyncRecordsClicked)
        assertThat(popupChanges).isEmpty()
    }

    // Offline: the records button is disabled right under the offline link. The disabled button still owns its footprint, as a
    // disabled MaterialButton does, so a tap in its inset must not open the wireless settings.
    @Test
    fun `a tap in the disabled records button's top inset does nothing, not the offline link above`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            SyncInfo(
                syncInfoSectionRecords = SYNC_RECORDS_IDLE.copy(
                    recordSyncVisibleState = RecordSyncVisibleState.OFFLINE_ERROR,
                    isSyncButtonEnabled = false,
                ),
            ),
        )
        node(SyncInfoTags.SYNC_RECORDS_BUTTON).assertIsNotEnabled()
        val footprintTop = bounds(SyncInfoTags.FOOTER_LAST_SYNC).top - 56.dp

        tapAt(footprintTop + 1.dp)

        assertThat(shellCalls).isEmpty()
        assertThat(uiActions).isEmpty()
    }

    @Test
    fun `a tap in the image button's top inset syncs images, not the instruction above`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(isImageSyncSectionVisible = true, syncInfoSectionImages = SYNC_IMAGES_IDLE))
        node(SyncInfoTags.IMAGES_FOOTER_LAST_SYNC).performScrollTo()
        // The image footer follows the button's footprint directly.
        val footprintTop = bounds(SyncInfoTags.IMAGES_FOOTER_LAST_SYNC).top - 56.dp

        tapAt(footprintTop + 1.dp)

        assertThat(uiActions).containsExactly(SyncInfoUiAction.SyncImagesClicked)
        assertThat(popupChanges).isEmpty()
    }

    @Test
    fun `logout panel keeps the 110dp block when the button is hidden`() {
        setContent(SyncInfoHostConfigs.LogoutPanel, SYNC_INFO_PRE_LOGOUT_READY)

        node(SyncInfoTags.SYNC_RECORDS_BUTTON).assertDoesNotExist()
        val lastCounter = bounds(SyncInfoTags.COMBO_IMAGES_TO_UPLOAD)
        val footer = bounds(SyncInfoTags.FOOTER_LOGGING_OUT)
        assertDp(footer.top - lastCounter.bottom, 110.dp, tolerance = DP_TOLERANCE)
    }

    @Test
    fun `standalone records button stays visible when the state hides it`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = false)))

        node(SyncInfoTags.SYNC_RECORDS_BUTTON).assertExists().assertIsNotEnabled()
    }

    @Test
    fun `main card records button stays visible when the state hides it`() {
        setContent(SyncInfoHostConfigs.MainCard, SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = false)))

        node(SyncInfoTags.SYNC_RECORDS_BUTTON).assertExists()
    }

    @Test
    fun `logout panel records button follows the state visibility`() {
        setContent(SyncInfoHostConfigs.LogoutPanel, SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = false)))
        node(SyncInfoTags.SYNC_RECORDS_BUTTON).assertDoesNotExist()

        syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonVisible = true))

        node(SyncInfoTags.SYNC_RECORDS_BUTTON).assertExists()
    }

    @Test
    fun `records button text shows syncing, then try again, then sync records, and follows the enabled state`() {
        setContent(
            SyncInfoHostConfigs.MainCard,
            SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isProgressVisible = true, isSyncButtonForRetry = true)),
        )
        node(SyncInfoTags.SYNC_RECORDS_BUTTON)
            .assertTextEquals(string(IDR.string.sync_info_button_records_syncing).uppercase())
            .assertIsNotEnabled()

        syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonForRetry = true, isSyncButtonEnabled = true))
        node(SyncInfoTags.SYNC_RECORDS_BUTTON)
            .assertTextEquals(string(IDR.string.sync_info_button_try_again).uppercase())
            .assertIsEnabled()

        syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isSyncButtonEnabled = true))
        node(SyncInfoTags.SYNC_RECORDS_BUTTON)
            .assertTextEquals(string(IDR.string.sync_info_button_sync_records).uppercase())
            .performClick()
        assertThat(uiActions).containsExactly(SyncInfoUiAction.SyncRecordsClicked)
    }

    // Footers (CP-S11)

    @Test
    fun `footer shows the last sync time, the incomplete and logging out lines as the state asks`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionRecords = SYNC_RECORDS_IDLE))
        node(SyncInfoTags.FOOTER_LAST_SYNC)
            .assertTextEquals(composeTestRule.activity.getString(IDR.string.sync_info_last_sync, "5 minutes ago"))

        syncInfo = SyncInfo(
            syncInfoSectionRecords = SyncInfoSectionRecords(
                isFooterSyncInProgressVisible = false,
                isFooterSyncIncompleteVisible = true,
                isFooterReadyToLogOutVisible = true,
            ),
        )

        node(SyncInfoTags.FOOTER_LAST_SYNC).assertDoesNotExist()
        node(SyncInfoTags.FOOTER_SYNC_INCOMPLETE).assertTextEquals(string(IDR.string.sync_info_footer_sync_incomplete))
        composeTestRule.onNodeWithText(string(IDR.string.sync_info_footer_sync_complete_logging_out)).assertIsDisplayed()
        node(SyncInfoTags.FOOTER_LOGGING_OUT)
            .onChildren()
            .assertAny(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
    }

    @Test
    fun `sync in progress footer shows only on the logout panel while the state asks for it`() {
        val inProgress = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isFooterSyncInProgressVisible = true))
        setContent(SyncInfoHostConfigs.LogoutPanel, inProgress)
        node(SyncInfoTags.FOOTER_SYNC_IN_PROGRESS).assertTextEquals(string(IDR.string.sync_info_footer_sync_in_progress))

        syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isFooterSyncInProgressVisible = false))

        node(SyncInfoTags.FOOTER_SYNC_IN_PROGRESS).assertDoesNotExist()
    }

    @Test
    fun `standalone never shows the sync in progress footer but shows the ready to log out footer of the same state`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isFooterSyncInProgressVisible = true, isFooterReadyToLogOutVisible = true)),
        )

        node(SyncInfoTags.FOOTER_SYNC_IN_PROGRESS).assertDoesNotExist()
        node(SyncInfoTags.FOOTER_LOGGING_OUT).assertExists()
    }

    @Test
    fun `main card never shows the sync in progress footer`() {
        setContent(SyncInfoHostConfigs.MainCard, SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(isFooterSyncInProgressVisible = true)))

        node(SyncInfoTags.FOOTER_SYNC_IN_PROGRESS).assertDoesNotExist()
    }

    @Test
    fun `records footer box is 20dp high`() {
        setContent(SyncInfoHostConfigs.LogoutPanel, SYNC_INFO_PRE_LOGOUT_READY)

        val footer = bounds(SyncInfoTags.FOOTER_LOGGING_OUT)
        val sectionFooter = bounds(SyncInfoTags.SECTION_FOOTER)
        // footer box (20dp) + the records section's 8dp bottom padding, then the 3dp section footer
        assertDp(sectionFooter.top - footer.top, 20.dp + 8.dp, tolerance = DP_TOLERANCE)
    }

    // Image section (CP-S12)

    @Test
    fun `image section needs both the host flag and the state flag`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(isImageSyncSectionVisible = true))
        node(SyncInfoTags.IMAGE_SECTION).assertExists()

        syncInfo = SyncInfo(isImageSyncSectionVisible = false)

        node(SyncInfoTags.IMAGE_SECTION).assertDoesNotExist()
    }

    @Test
    fun `image counter, default instruction popup and offline instruction`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            SyncInfo(isImageSyncSectionVisible = true, syncInfoSectionImages = SYNC_IMAGES_IDLE.copy(counterImagesToUpload = "24")),
        )
        node(SyncInfoTags.IMAGES_TO_UPLOAD).assertTextEquals(string(IDR.string.sync_info_images_to_up_sync), "24")
        node(SyncInfoTags.IMAGES_INSTRUCTION_OFFLINE).assertDoesNotExist()
        node(SyncInfoTags.IMAGES_INSTRUCTION_DEFAULT)
            .assertTextEquals(styledString(IDR.string.sync_info_instruction_images))
            .performScrollTo()
            .performClick()
        assertThat(popupChanges).containsExactly(SyncInfoPopup.ImagesInfo)
        composeTestRule.onNodeWithText(string(IDR.string.sync_info_details_image_sync_default)).assertIsDisplayed()
        node(SyncInfoTags.OK_BUTTON).performClick()

        syncInfo = SyncInfo(
            isImageSyncSectionVisible = true,
            syncInfoSectionImages = SyncInfoSectionImages(counterImagesToUpload = "", isInstructionOfflineVisible = true),
        )

        assertSpinner(SyncInfoTags.IMAGES_TO_UPLOAD)
        node(SyncInfoTags.IMAGES_INSTRUCTION_DEFAULT).assertDoesNotExist()
        node(SyncInfoTags.IMAGES_INSTRUCTION_OFFLINE).performScrollTo().performClick()
        assertThat(shellCalls).containsExactly("wireless")
    }

    @Test
    fun `image progress block is invisible but keeps its height and shows the image progress`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(isImageSyncSectionVisible = true))
        assertPresentWithoutSemantics(SyncInfoTags.IMAGES_PROGRESS)
        val hiddenHeight = bounds(SyncInfoTags.IMAGES_PROGRESS).let { it.bottom - it.top }
        assertThat(hiddenHeight.value).isGreaterThan(0f)

        syncInfo = SyncInfo(
            isImageSyncSectionVisible = true,
            syncInfoSectionImages = SyncInfoSectionImages(
                isProgressVisible = true,
                progress = SyncProgressInfo(progressParts = listOf(ONGOING_PART), progressBarPercentage = 30),
            ),
        )

        assertHeight(SyncInfoTags.IMAGES_PROGRESS, hiddenHeight)
        val images = string(IDR.string.sync_info_item_image)
        composeTestRule
            .onNodeWithText(composeTestRule.activity.getString(IDR.string.sync_info_progress_ongoing, images, 3, 10))
            .assertExists()
        node(SyncInfoTags.IMAGES_PROGRESS)
            .onChildren()
            .assertAny(hasProgressBarRangeInfo(ProgressBarRangeInfo(0.3f, 0f..1f)))
    }

    @Test
    fun `image button switches text and colour with image progress and asks to toggle image sync`() {
        setContent(
            SyncInfoHostConfigs.Standalone,
            SyncInfo(isImageSyncSectionVisible = true, syncInfoSectionImages = SyncInfoSectionImages(isProgressVisible = true, isSyncButtonEnabled = true)),
        )
        node(SyncInfoTags.SYNC_IMAGES_BUTTON).performScrollTo()
        node(SyncInfoTags.SYNC_IMAGES_BUTTON).assertTextEquals(string(IDR.string.sync_info_button_images_sync_stop).uppercase())
        assertThat(buttonColour(SyncInfoTags.SYNC_IMAGES_BUTTON)).isEqualTo(legacyColour(IDR.color.simprints_red_dark))

        syncInfo = SyncInfo(isImageSyncSectionVisible = true, syncInfoSectionImages = SyncInfoSectionImages(isSyncButtonEnabled = true))

        node(SyncInfoTags.SYNC_IMAGES_BUTTON).assertTextEquals(string(IDR.string.sync_info_button_sync_images).uppercase())
        assertThat(buttonColour(SyncInfoTags.SYNC_IMAGES_BUTTON)).isEqualTo(legacyColour(IDR.color.simprints_orange))
        node(SyncInfoTags.SYNC_IMAGES_BUTTON).performClick()
        assertThat(uiActions).containsExactly(SyncInfoUiAction.SyncImagesClicked)

        syncInfo = SyncInfo(isImageSyncSectionVisible = true, syncInfoSectionImages = SyncInfoSectionImages(isSyncButtonEnabled = false))
        node(SyncInfoTags.SYNC_IMAGES_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun `image footer is invisible but keeps its space when the last sync time is hidden`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(isImageSyncSectionVisible = true, syncInfoSectionImages = SYNC_IMAGES_IDLE))
        node(SyncInfoTags.IMAGES_FOOTER_LAST_SYNC)
            .onChildren()
            .assertAny(hasText(composeTestRule.activity.getString(IDR.string.sync_info_last_sync, "5 minutes ago")))
        val visibleHeight = bounds(SyncInfoTags.IMAGES_FOOTER_LAST_SYNC).let { it.bottom - it.top }

        syncInfo = SyncInfo(
            isImageSyncSectionVisible = true,
            syncInfoSectionImages = SYNC_IMAGES_IDLE.copy(isFooterLastSyncTimeVisible = false),
        )

        assertPresentWithoutSemantics(SyncInfoTags.IMAGES_FOOTER_LAST_SYNC)
        assertHeight(SyncInfoTags.IMAGES_FOOTER_LAST_SYNC, visibleHeight)
    }

    // Module section (CP-S13)

    @Test
    fun `module section shows with modules on the standalone host, only without modules on the panels, never when unavailable`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionModules = SYNC_MODULES_SELECTED))
        node(SyncInfoTags.MODULE_SECTION).assertExists()

        syncInfo = SyncInfo(syncInfoSectionModules = SYNC_MODULES_SELECTED.copy(isSectionAvailable = false))
        node(SyncInfoTags.MODULE_SECTION).assertDoesNotExist()
    }

    @Test
    fun `main card shows the module section only while no module is selected`() {
        setContent(SyncInfoHostConfigs.MainCard, SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true)))
        node(SyncInfoTags.MODULE_SECTION).assertExists()
        node(SyncInfoTags.MODULE_LIST).assertDoesNotExist()

        syncInfo = SyncInfo(syncInfoSectionModules = SYNC_MODULES_SELECTED)

        node(SyncInfoTags.MODULE_SECTION).assertDoesNotExist()
    }

    @Test
    fun `module list shows the total row first, then the modules, 48dp per row`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionModules = SYNC_MODULES_SELECTED))

        assertHeight(SyncInfoTags.MODULE_LIST, 48.dp * 3)
        node(SyncInfoTags.moduleItem(0))
            .assertTextEquals(string(IDR.string.sync_info_total_records), "1250")
            .assertContentDescriptionEquals(string(IDR.string.sync_info_item_default))
            .assertHeightIsEqualTo(48.dp)
        node(SyncInfoTags.moduleItem(1))
            .assertTextEquals("North", "640")
            .assertContentDescriptionEquals(string(IDR.string.sync_info_item_default))
        node(SyncInfoTags.moduleItem(2)).assertTextEquals("South", "410")
    }

    @Test
    fun `module list is at most five rows high and scrolls to the others`() {
        val modules = (0..7).map { ModuleCount(name = "Module $it", count = it) }
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(true, modules)))

        assertHeight(SyncInfoTags.MODULE_LIST, 48.dp * 5)
        node(SyncInfoTags.moduleItem(7)).assertDoesNotExist()
        node(SyncInfoTags.MODULE_LIST).performScrollToIndex(7)
        node(SyncInfoTags.moduleItem(7)).assertTextEquals("Module 7", "7")
    }

    @Test
    fun `module list with no module has no height, and duplicate module names do not crash it`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true)))
        assertHeight(SyncInfoTags.MODULE_LIST, 0.dp)

        val duplicates = listOf(ModuleCount("", 2), ModuleCount("Same", 1), ModuleCount("Same", 1))
        syncInfo = SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true, moduleCounts = duplicates))

        node(SyncInfoTags.moduleItem(1)).assertTextEquals("Same", "1")
        node(SyncInfoTags.moduleItem(2)).assertTextEquals("Same", "1")
    }

    @Test
    fun `modules instruction opens the modules info popup and select modules opens module selection`() {
        setContent(SyncInfoHostConfigs.Standalone, SyncInfo(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true)))

        node(SyncInfoTags.MODULES_INSTRUCTION)
            .assertTextEquals(styledString(IDR.string.sync_info_instruction_modules))
            .performScrollTo()
            .performClick()
        assertThat(popupChanges).containsExactly(SyncInfoPopup.ModulesInfo)
        node(SyncInfoTags.OK_BUTTON).performClick()
        node(SyncInfoTags.SELECT_MODULES_BUTTON)
            .assertTextEquals(string(IDR.string.sync_info_button_select_modules).uppercase())
            .performScrollTo()
            .performClick()

        assertThat(shellCalls).containsExactly("modules")
    }

    // Section 11.3
    @Test
    fun `logout panel at phone landscape keeps every element reachable`() {
        setContent(
            SyncInfoHostConfigs.LogoutPanel,
            SYNC_INFO_PRE_LOGOUT_READY.copy(syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true)),
            size = DpSize(891.dp, 411.dp),
        )

        listOf(
            SyncInfoTags.TOTAL_RECORDS,
            SyncInfoTags.COMBO_IMAGES_TO_UPLOAD,
            SyncInfoTags.FOOTER_LOGGING_OUT,
            SyncInfoTags.SELECT_MODULES_BUTTON,
        ).forEach { node(it).performScrollTo().assertIsDisplayed() }
        node(SyncInfoTags.SELECT_MODULES_BUTTON).performClick()
        assertThat(shellCalls).containsExactly("modules")
    }

    private fun setContent(
        config: SyncInfoFragmentConfig,
        initial: SyncInfo,
        size: DpSize? = null,
    ) {
        syncInfo = initial
        composeTestRule.setContent {
            WithSize(size) {
                SimComposeRoot {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        SyncInfoContent(
                            state = SyncInfoUiState(isPreLogoutUpSync = config.isSyncInfoLogoutOnComplete, syncInfo = syncInfo),
                            config = config,
                            popup = popup,
                            onAction = { uiActions += it },
                            onPopupChange = {
                                popupChanges += it
                                popup = it
                            },
                            onOpenStandaloneSyncInfo = { shellCalls += "standalone" },
                            actions = actions,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun WithSize(
        size: DpSize?,
        content: @Composable () -> Unit,
    ) {
        if (size == null) content() else DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size), content)
    }

    private fun node(tag: String) = composeTestRule.onNodeWithTag(tag)

    private fun assertHeight(
        tag: String,
        expected: Dp,
    ) {
        val bounds = bounds(tag)
        assertDp(bounds.bottom - bounds.top, expected, tolerance = DP_TOLERANCE)
    }

    // Taps the screen at [y] (in root coordinates), half way across.
    private fun tapAt(y: Dp) {
        composeTestRule.onRoot().performTouchInput { click(Offset(centerX, y.toPx())) }
        composeTestRule.waitForIdle()
    }

    // INVISIBLE: the tagged node keeps its place but exposes nothing (no children, no progress, no text).
    private fun assertPresentWithoutSemantics(tag: String) {
        node(tag)
            .assertExists()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
            .onChildren()
            .assertCountEquals(0)
    }

    // A blank counter shows the spinner (its own progress node) instead of the value: the row has only its name.
    private fun assertSpinner(tag: String) {
        node(tag)
            .assert(SemanticsMatcher("only the counter name") { it.config[SemanticsProperties.Text].size == 1 })
            .onChildren()
            .assertAny(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
    }

    private fun clickRecordsInstruction(state: RecordSyncVisibleState) {
        syncInfo = syncInfo.copy(syncInfoSectionRecords = syncInfo.syncInfoSectionRecords.copy(recordSyncVisibleState = state))
        node(SyncInfoTags.recordsInstruction(state)).performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun errorState(error: SyncInfoError) = SyncInfo(
        syncInfoSectionRecords = SyncInfoSectionRecords(
            recordSyncVisibleState = RecordSyncVisibleState.ERROR,
            instructionPopupErrorInfo = error,
        ),
    )

    private fun annotatedText(tag: String) = node(tag)
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.Text)!!
        .single()

    // Samples the container colour left of the label.
    private fun buttonColour(tag: String): Color {
        val image = node(tag).captureToImage().toPixelMap()
        return image[image.width / 10, image.height / 2]
    }

    private fun legacyColour(id: Int) = Color(composeTestRule.activity.getColor(id))

    private fun styledString(
        @StringRes id: Int,
    ) = composeTestRule.activity.getText(id).toString()

    private companion object {
        val PENDING_PART = SyncProgressInfoPart(isPending = true)
        val ONGOING_PART = SyncProgressInfoPart(isPending = false, areNumbersVisible = true, currentNumber = 3, totalNumber = 10)

        val SYNC_RECORDS_IDLE = SyncInfoSectionRecords(
            counterTotalRecords = "1250",
            counterRecordsToUpload = "3",
            counterRecordsToDownload = "12",
            counterImagesToUpload = "24",
            recordSyncVisibleState = RecordSyncVisibleState.ON_STANDBY,
            isSyncButtonVisible = true,
            isSyncButtonEnabled = true,
            isFooterSyncInProgressVisible = false,
            isFooterLastSyncTimeVisible = true,
            footerLastSyncMinutesAgo = "5 minutes ago",
        )

        val SYNC_IMAGES_IDLE = SyncInfoSectionImages(
            counterImagesToUpload = "0",
            isInstructionDefaultVisible = true,
            isSyncButtonEnabled = true,
            isFooterLastSyncTimeVisible = true,
            footerLastSyncMinutesAgo = "5 minutes ago",
        )

        val SYNC_MODULES_SELECTED = SyncInfoSectionModules(
            isSectionAvailable = true,
            moduleCounts = listOf(ModuleCount("", 1250), ModuleCount("North", 640), ModuleCount("South", 410)),
        )

        // Everything the configuration may show: image section on, module section without modules
        val FULLY_VISIBLE = SyncInfo(
            isImageSyncSectionVisible = true,
            syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true, moduleCounts = emptyList()),
        )

        val SYNC_INFO_PRE_LOGOUT_READY = SyncInfo(
            syncInfoSectionRecords = SyncInfoSectionRecords(
                counterTotalRecords = "1250",
                counterRecordsToUpload = "0",
                isCounterRecordsToDownloadVisible = false,
                counterImagesToUpload = "0",
                isSyncButtonVisible = false,
                isFooterSyncInProgressVisible = false,
                isFooterReadyToLogOutVisible = true,
            ),
        )
    }
}

// Within 1dp: pixel rounding, and ForcedSize lays the content out at a scaled density.
private const val DP_TOLERANCE = 1f
