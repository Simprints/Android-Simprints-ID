package com.simprints.feature.dashboard.settings.syncinfo

import android.os.Parcelable
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.DashboardDimens
import com.simprints.feature.dashboard.compose.InvisibleBox
import com.simprints.feature.dashboard.compose.overlapNext
import com.simprints.feature.dashboard.settings.syncinfo.modulecount.ModuleCount
import com.simprints.feature.login.LoginParams
import com.simprints.infra.composecommon.components.SimAlertDialog
import com.simprints.infra.composecommon.components.SimButton
import com.simprints.infra.composecommon.components.SimButtonStyles
import com.simprints.infra.composecommon.components.SimCircularProgress
import com.simprints.infra.composecommon.components.SimLinearProgress
import com.simprints.infra.composecommon.components.SimLinearProgressStyles
import com.simprints.infra.composecommon.text.annotatedStringResource
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.composecommon.theme.bold
import kotlinx.parcelize.Parcelize
import kotlin.math.min
import com.simprints.infra.resources.R as IDR

/**
 * Shell lambdas of a sync info host (handoff section 5.4): static navigation, intents and the login effect. Built by
 * `Fragment.syncInfoActions()` from the functions in SyncInfoHostNavigation.kt.
 */
@Immutable
internal class SyncInfoActions(
    val onNavigateUp: () -> Unit,
    val onNavigateToLogin: (LoginParams) -> Unit,
    val onOpenStandaloneSyncInfo: () -> Unit,
    val onSelectModules: () -> Unit,
    val onOpenAppDetailsSettings: () -> Unit,
    val onOpenWirelessSettings: () -> Unit,
)

/**
 * The info or error popup on screen (transient UI state, saved across configuration changes by the route, P2-D6). The error
 * popup keeps the error of the moment it was opened, as the legacy AlertDialog kept its message.
 */
internal sealed interface SyncInfoPopup : Parcelable {
    @Parcelize
    data object RecordsInfo : SyncInfoPopup

    @Parcelize
    data object ImagesInfo : SyncInfoPopup

    @Parcelize
    data object ModulesInfo : SyncInfoPopup

    @Parcelize
    data class Error(
        val isBackendMaintenance: Boolean,
        val backendMaintenanceEstimatedOutage: Long,
        val isTooManyRequests: Boolean,
    ) : SyncInfoPopup {
        constructor(error: SyncInfoError) : this(
            isBackendMaintenance = error.isBackendMaintenance,
            backendMaintenanceEstimatedOutage = error.backendMaintenanceEstimatedOutage,
            isTooManyRequests = error.isTooManyRequests,
        )

        fun toSyncInfoError() = SyncInfoError(
            isBackendMaintenance = isBackendMaintenance,
            backendMaintenanceEstimatedOutage = backendMaintenanceEstimatedOutage,
            isTooManyRequests = isTooManyRequests,
        )
    }
}

/**
 * Sync info (fragment_sync_info.xml, item_module_count.xml) rendered from [state] for the host [config]. Shared by the standalone
 * screen and the embedded panels; it neither scrolls nor applies insets (the host does).
 *
 * Every visibility decision that combines the host configuration with the state comes from [SyncInfoRenderRules]. Elements the
 * legacy layout hides with `GONE` are left out; `INVISIBLE` ones (configuration progress bar, progress blocks, image footer) keep
 * their space through [InvisibleBox].
 */
@Composable
internal fun SyncInfoContent(
    state: SyncInfoUiState,
    config: SyncInfoFragmentConfig,
    popup: SyncInfoPopup?,
    onAction: (SyncInfoUiAction) -> Unit,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    actions: SyncInfoActions,
    modifier: Modifier = Modifier,
) {
    val syncInfo = state.syncInfo
    val areSectionHeadersVisible = config.areSyncInfoSectionHeadersVisible
    // Root LinearLayout: the off-white background shows between the white sections.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SimTheme.extendedColors.neutral),
    ) {
        ConfigurationProgress(isVisible = syncInfo.isConfigurationLoadingProgressBarVisible)
        if (config.isSyncInfoStatusHeaderVisible) {
            StatusHeader(
                isDetailsVisible = config.isSyncInfoStatusHeaderSettingsButtonVisible,
                onDetailsClick = actions.onOpenStandaloneSyncInfo,
            )
        }
        if (syncInfo.isLoginPromptSectionVisible) {
            ReLoginSection(onLoginClick = { onAction(SyncInfoUiAction.RequestLogin) })
        }
        RecordsSection(
            records = syncInfo.syncInfoSectionRecords,
            config = config,
            onSyncClick = { onAction(SyncInfoUiAction.SyncRecordsClicked) },
            onPopupChange = onPopupChange,
            actions = actions,
        )
        if (areSectionHeadersVisible) SectionDivider(tag = SyncInfoTags.RECORDS_DIVIDER)
        if (SyncInfoRenderRules.isImageSectionVisible(config, syncInfo)) {
            ImagesSection(
                images = syncInfo.syncInfoSectionImages,
                isHeaderVisible = areSectionHeadersVisible,
                onSyncClick = { onAction(SyncInfoUiAction.SyncImagesClicked) },
                onPopupChange = onPopupChange,
                onOpenWirelessSettings = actions.onOpenWirelessSettings,
            )
        }
        if (areSectionHeadersVisible) SectionDivider(tag = SyncInfoTags.IMAGES_DIVIDER)
        if (SyncInfoRenderRules.isModuleSectionVisible(config, syncInfo.syncInfoSectionModules)) {
            ModulesSection(
                modules = syncInfo.syncInfoSectionModules,
                isHeaderVisible = areSectionHeadersVisible,
                isListVisible = config.isSyncInfoModuleListVisible,
                onPopupChange = onPopupChange,
                onSelectModules = actions.onSelectModules,
            )
        }
        if (!areSectionHeadersVisible) {
            // sectionFooter: 3dp white strip closing the card
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DashboardDimens.sectionFooter)
                    .background(SimTheme.colors.surface)
                    .testTag(SyncInfoTags.SECTION_FOOTER),
            )
        }
    }

    if (popup != null) {
        SyncInfoPopupDialog(popup = popup, onDismiss = { onPopupChange(null) })
    }
}

// progressConfigRefresh: indeterminate blue bar in a white strip; INVISIBLE keeps the strip.
@Composable
private fun ConfigurationProgress(
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(SimTheme.colors.surface),
    ) {
        InvisibleBox(
            hidden = !isVisible,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(SyncInfoTags.CONFIG_PROGRESS),
        ) {
            SimLinearProgress(progress = null, style = SimLinearProgressStyles.Blue)
        }
    }
}

// syncStatusHeader: bold title with the "Details" link drawn over it. The link view spans the whole row (match_parent, text at
// the end), so the whole header row opens the standalone screen, as in the legacy layout. The header overlaps the next section
// by 8dp (negative bottom margin), which is drawn over it.
@Composable
private fun StatusHeader(
    isDetailsVisible: Boolean,
    onDetailsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .overlapNext(DashboardDimens.statusHeaderOverlap)
            .background(SimTheme.colors.surface)
            .padding(horizontal = DashboardDimens.syncPaddingXSmall)
            .testTag(SyncInfoTags.STATUS_HEADER),
    ) {
        Text(
            text = stringResource(IDR.string.sync_info_header_title),
            modifier = Modifier
                .fillMaxWidth()
                .padding(DashboardDimens.syncPaddingMedium),
            color = SimTheme.extendedColors.textPrimary,
            style = SimTheme.typography.titleLarge.bold(),
        )
        if (isDetailsVisible) {
            Text(
                text = annotatedStringResource(IDR.string.sync_info_header_settings_button),
                modifier = Modifier
                    .fillMaxWidth()
                    // A clickable TextView without a background: no ripple.
                    .clickable(interactionSource = null, indication = null, onClick = onDetailsClick)
                    .padding(DashboardDimens.syncPaddingMedium)
                    .testTag(SyncInfoTags.DETAILS_BUTTON),
                color = SimTheme.extendedColors.interactive,
                textAlign = TextAlign.End,
                style = SimTheme.typography.titleLarge,
            )
        }
    }
}

// sync_re_login_required_section
@Composable
private fun ReLoginSection(
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = DashboardDimens.syncReloginBottomMargin)
            .background(SimTheme.colors.surface)
            .padding(horizontal = DashboardDimens.syncPaddingMedium, vertical = SimTheme.spacing.small)
            .testTag(SyncInfoTags.RELOGIN_SECTION),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(IDR.string.sync_info_re_login_required),
            modifier = Modifier
                .padding(horizontal = SimTheme.spacing.extraSmall)
                .padding(bottom = SimTheme.spacing.small),
            color = SimTheme.extendedColors.textPrimary,
            style = SimTheme.typography.bodyLarge,
        )
        SimButton(
            text = stringResource(IDR.string.login_log_in_button),
            onClick = onLoginClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = SimTheme.spacing.small)
                .testTag(SyncInfoTags.LOGIN_BUTTON),
        )
    }
}

// layoutRecordsSync
@Composable
private fun RecordsSection(
    records: SyncInfoSectionRecords,
    config: SyncInfoFragmentConfig,
    onSyncClick: () -> Unit,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    actions: SyncInfoActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SimTheme.colors.surface)
            .padding(SimTheme.spacing.small),
    ) {
        if (config.areSyncInfoSectionHeadersVisible) {
            SectionHeader(text = stringResource(IDR.string.sync_info_section_record_sync), tag = SyncInfoTags.RECORDS_HEADER)
        }
        CounterRow(
            iconRes = R.drawable.ic_records,
            label = stringResource(IDR.string.sync_info_records_on_device),
            value = records.counterTotalRecords,
            tag = SyncInfoTags.TOTAL_RECORDS,
        )
        CounterRow(
            iconRes = R.drawable.ic_up_sync,
            label = stringResource(IDR.string.sync_info_records_to_up_sync),
            value = records.counterRecordsToUpload,
            tag = SyncInfoTags.RECORDS_TO_UPLOAD,
        )
        if (records.isCounterRecordsToDownloadVisible) {
            CounterRow(
                iconRes = R.drawable.ic_down_sync,
                label = stringResource(IDR.string.sync_info_records_to_down_sync),
                value = records.counterRecordsToDownload,
                tag = SyncInfoTags.RECORDS_TO_DOWNLOAD,
            )
        }
        // Images may be combined with the records (logout panel); the host decides, as in the legacy layout.
        if (config.isSyncInfoRecordsImagesCombined) {
            CounterRow(
                iconRes = R.drawable.ic_images,
                label = stringResource(IDR.string.sync_info_images_to_up_sync),
                value = records.counterImagesToUpload,
                tag = SyncInfoTags.COMBO_IMAGES_TO_UPLOAD,
            )
        }

        // Instruction or progress above the button, bottom-aligned in a fixed 110dp block (CP-S9).
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(DashboardDimens.syncInstructionBlockHeight),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                RecordsInstruction(
                    records = records,
                    onPopupChange = onPopupChange,
                    actions = actions,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
                InvisibleBox(
                    hidden = !records.isProgressVisible,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = DashboardDimens.syncPaddingTiny)
                        .fillMaxWidth()
                        .testTag(SyncInfoTags.RECORDS_PROGRESS),
                ) {
                    SyncProgressBlock(
                        text = syncProgressText(
                            records.progress,
                            IDR.string.sync_info_item_record_or_event,
                            IDR.string.sync_info_item_image,
                        ),
                        percentage = records.progress.progressBarPercentage,
                        isPulsing = records.isProgressVisible,
                    )
                }
            }
            if (SyncInfoRenderRules.isSyncButtonVisible(config, records)) {
                SimButton(
                    text = stringResource(SyncInfoRenderRules.syncButtonText(records)),
                    onClick = onSyncClick,
                    enabled = records.isSyncButtonEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DashboardDimens.syncPaddingXSmall)
                        .testTag(SyncInfoTags.SYNC_RECORDS_BUTTON),
                )
            }
        }

        RecordsFooter(records = records, config = config)
    }
}

// The instruction line for the records sync state (at most one; GONE for the others).
@Composable
private fun RecordsInstruction(
    records: SyncInfoSectionRecords,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    actions: SyncInfoActions,
    modifier: Modifier = Modifier,
) {
    val state = records.recordSyncVisibleState
    val tag = SyncInfoTags.recordsInstruction(state)
    when (state) {
        RecordSyncVisibleState.ON_STANDBY -> InstructionText(
            text = annotatedStringResource(IDR.string.sync_info_instruction_records),
            onClick = { onPopupChange(SyncInfoPopup.RecordsInfo) },
            tag = tag,
            modifier = modifier,
        )

        RecordSyncVisibleState.COMM_CARE_ERROR -> InstructionText(
            text = annotatedStringResource(IDR.string.sync_info_instruction_comm_care_permission),
            onClick = actions.onOpenAppDetailsSettings,
            tag = tag,
            modifier = modifier,
        )

        RecordSyncVisibleState.OFFLINE_ERROR -> InstructionText(
            text = annotatedStringResource(IDR.string.sync_info_instruction_error_offline),
            onClick = actions.onOpenWirelessSettings,
            tag = tag,
            modifier = modifier,
        )

        RecordSyncVisibleState.NO_MODULES_ERROR -> InstructionText(
            text = annotatedStringResource(IDR.string.sync_info_instruction_error_no_modules),
            onClick = actions.onSelectModules,
            tag = tag,
            modifier = modifier,
        )

        // Text.Body2 (primary colour), unlike the other instructions
        RecordSyncVisibleState.ERROR -> InstructionText(
            text = annotatedStringResource(IDR.string.sync_info_instruction_error),
            onClick = { onPopupChange(SyncInfoPopup.Error(records.instructionPopupErrorInfo)) },
            tag = tag,
            modifier = modifier,
            color = SimTheme.extendedColors.textPrimary,
        )

        RecordSyncVisibleState.NOTHING, RecordSyncVisibleState.IN_PROGRESS -> Unit
    }
}

// textFooter*: 20dp box; the lines are stacked at its top start, each shown independently (CP-S11).
@Composable
private fun RecordsFooter(
    records: SyncInfoSectionRecords,
    config: SyncInfoFragmentConfig,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DashboardDimens.syncFooterHeight),
    ) {
        if (records.isFooterLastSyncTimeVisible) {
            FooterText(
                text = syncLastSyncText(records.footerLastSyncMinutesAgo),
                tag = SyncInfoTags.FOOTER_LAST_SYNC,
            )
        }
        if (SyncInfoRenderRules.isFooterSyncInProgressVisible(config, records)) {
            FooterText(
                text = stringResource(IDR.string.sync_info_footer_sync_in_progress),
                tag = SyncInfoTags.FOOTER_SYNC_IN_PROGRESS,
            )
        }
        if (records.isFooterSyncIncompleteVisible) {
            FooterText(
                text = stringResource(IDR.string.sync_info_footer_sync_incomplete),
                tag = SyncInfoTags.FOOTER_SYNC_INCOMPLETE,
                color = SimTheme.extendedColors.dangerStrong,
            )
        }
        if (records.isFooterReadyToLogOutVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SimTheme.spacing.small)
                    .testTag(SyncInfoTags.FOOTER_LOGGING_OUT),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(IDR.string.sync_info_footer_sync_complete_logging_out),
                    modifier = Modifier.weight(1f),
                    color = SimTheme.extendedColors.successStrong,
                    style = SimTheme.typography.bodyMedium,
                )
                SimCircularProgress(
                    modifier = Modifier.size(DashboardDimens.syncFooterSpinnerSize),
                    color = SimTheme.extendedColors.successStrong,
                )
            }
        }
    }
}

// layoutImagesSync
@Composable
private fun ImagesSection(
    images: SyncInfoSectionImages,
    isHeaderVisible: Boolean,
    onSyncClick: () -> Unit,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    onOpenWirelessSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SimTheme.colors.surface)
            .padding(SimTheme.spacing.small)
            .testTag(SyncInfoTags.IMAGE_SECTION),
    ) {
        if (isHeaderVisible) {
            SectionHeader(text = stringResource(IDR.string.sync_info_section_image_sync), tag = SyncInfoTags.IMAGES_HEADER)
        }
        CounterRow(
            iconRes = R.drawable.ic_images,
            label = stringResource(IDR.string.sync_info_images_to_up_sync),
            value = images.counterImagesToUpload,
            tag = SyncInfoTags.IMAGES_TO_UPLOAD,
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            if (images.isInstructionDefaultVisible) {
                InstructionText(
                    text = annotatedStringResource(IDR.string.sync_info_instruction_images),
                    onClick = { onPopupChange(SyncInfoPopup.ImagesInfo) },
                    tag = SyncInfoTags.IMAGES_INSTRUCTION_DEFAULT,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
            if (images.isInstructionOfflineVisible) {
                InstructionText(
                    text = annotatedStringResource(IDR.string.sync_info_instruction_error_offline),
                    onClick = onOpenWirelessSettings,
                    tag = SyncInfoTags.IMAGES_INSTRUCTION_OFFLINE,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
            // layoutImageSyncProgress: fixed 55dp, INVISIBLE keeps the space
            InvisibleBox(
                hidden = !images.isProgressVisible,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = DashboardDimens.syncPaddingTiny)
                    .fillMaxWidth()
                    .height(DashboardDimens.imageProgressBlockHeight)
                    .testTag(SyncInfoTags.IMAGES_PROGRESS),
            ) {
                SyncProgressBlock(
                    text = syncProgressText(images.progress, IDR.string.sync_info_item_image),
                    percentage = images.progress.progressBarPercentage,
                    isPulsing = images.isProgressVisible,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        SimButton(
            text = stringResource(SyncInfoRenderRules.imageSyncButtonText(images)),
            onClick = onSyncClick,
            enabled = images.isSyncButtonEnabled,
            style = when (SyncInfoRenderRules.imageSyncButtonColor(images)) {
                IDR.color.button_sync_images_background_red -> SimButtonStyles.Red
                else -> SimButtonStyles.Default
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DashboardDimens.syncPaddingXSmall)
                .testTag(SyncInfoTags.SYNC_IMAGES_BUTTON),
        )
        InvisibleBox(
            hidden = !images.isFooterLastSyncTimeVisible,
            modifier = Modifier.testTag(SyncInfoTags.IMAGES_FOOTER_LAST_SYNC),
        ) {
            FooterText(text = syncLastSyncText(images.footerLastSyncMinutesAgo))
        }
    }
}

// layoutModuleSelection
@Composable
private fun ModulesSection(
    modules: SyncInfoSectionModules,
    isHeaderVisible: Boolean,
    isListVisible: Boolean,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    onSelectModules: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SimTheme.colors.surface)
            .padding(SimTheme.spacing.small)
            .testTag(SyncInfoTags.MODULE_SECTION),
    ) {
        if (isHeaderVisible) {
            SectionHeader(text = stringResource(IDR.string.sync_info_section_module_selection), tag = SyncInfoTags.MODULES_HEADER)
        }
        if (isListVisible) {
            ModuleList(modules = modules)
        }
        InstructionText(
            text = annotatedStringResource(IDR.string.sync_info_instruction_modules),
            onClick = { onPopupChange(SyncInfoPopup.ModulesInfo) },
            tag = SyncInfoTags.MODULES_INSTRUCTION,
            contentPadding = PaddingValues(top = SimTheme.spacing.small),
        )
        SimButton(
            text = stringResource(IDR.string.sync_info_button_select_modules),
            onClick = onSelectModules,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DashboardDimens.syncPaddingXSmall)
                .padding(top = DashboardDimens.syncPaddingSmall)
                .testTag(SyncInfoTags.SELECT_MODULES_BUTTON),
        )
    }
}

// selectedModulesView: shows at most five rows, then scrolls; row 0 is the total. Keys include the position because module names
// are not guaranteed to be unique (section 6.2).
@Composable
private fun ModuleList(
    modules: SyncInfoSectionModules,
    modifier: Modifier = Modifier,
) {
    val items = modules.moduleCounts
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .height(DashboardDimens.moduleItemHeight * min(items.size, DashboardDimens.maxVisibleModules))
            .testTag(SyncInfoTags.MODULE_LIST),
    ) {
        itemsIndexed(
            items = items,
            key = { index, module -> "$index:${module.name}" },
            contentType = { _, _ -> "module" },
        ) { index, module ->
            ModuleCountRow(
                moduleCount = module,
                isTotal = index == 0,
                modifier = Modifier.testTag(SyncInfoTags.moduleItem(index)),
            )
        }
    }
}

// item_module_count.xml. The total row uses the globe icon, the "Total records" label and black text (O-5: `textPrimary`,
// OQ-3); the icon keeps the legacy content description for every row.
@Composable
private fun ModuleCountRow(
    moduleCount: ModuleCount,
    isTotal: Boolean,
    modifier: Modifier = Modifier,
) {
    SyncRow(
        iconRes = if (isTotal) R.drawable.ic_global else R.drawable.ic_module,
        iconDescription = stringResource(IDR.string.sync_info_item_default),
        label = if (isTotal) stringResource(IDR.string.sync_info_total_records) else moduleCount.name,
        modifier = modifier,
    ) {
        CounterValue(
            value = moduleCount.count.toString(),
            color = if (isTotal) SimTheme.extendedColors.textPrimary else SimTheme.extendedColors.textSecondary,
        )
    }
}

// Counter row: icon, name and the value, or a spinner while the value is blank (CP-S5).
@Composable
private fun CounterRow(
    @DrawableRes iconRes: Int,
    label: String,
    value: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    SyncRow(
        iconRes = iconRes,
        iconDescription = label,
        label = label,
        modifier = modifier.testTag(tag),
    ) {
        if (value.isNotBlank()) {
            CounterValue(value = value, color = SimTheme.extendedColors.textSecondary)
        } else {
            // Platform ProgressBar (48dp wide, 32dp tall) at the end, light grey (PG-3: `textTertiary`)
            Box(
                modifier = Modifier.size(width = DashboardDimens.syncCounterSpinnerWidth, height = DashboardDimens.syncRowIcon),
                contentAlignment = Alignment.Center,
            ) {
                SimCircularProgress(
                    modifier = Modifier.size(DashboardDimens.syncCounterSpinnerSize),
                    color = SimTheme.extendedColors.textTertiary,
                )
            }
        }
    }
}

// The row layout shared by counters and module rows: 8dp vertical padding, 32dp icon with 4dp padding, one-line name with 4dp
// padding, value at the end. One merged accessibility node.
@Composable
private fun SyncRow(
    @DrawableRes iconRes: Int,
    iconDescription: String,
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = SimTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = iconDescription,
            modifier = Modifier
                .size(DashboardDimens.syncRowIcon)
                .padding(DashboardDimens.syncRowIconPadding),
            tint = SimTheme.extendedColors.textSecondary,
        )
        Text(
            text = label,
            modifier = Modifier
                .weight(1f)
                .padding(SimTheme.spacing.extraSmall),
            color = SimTheme.extendedColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = SimTheme.typography.bodyLarge,
        )
        value()
    }
}

// 32dp tall, end and vertically centred, 7dp from the end (`layout_marginEnd`).
@Composable
private fun CounterValue(
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = value,
        modifier = modifier
            .padding(end = DashboardDimens.syncCountEndMargin)
            .height(DashboardDimens.syncRowIcon)
            .wrapContentHeight(Alignment.CenterVertically),
        color = color,
        textAlign = TextAlign.End,
        style = SimTheme.typography.bodyLarge,
    )
}

// Progress text above a large blue determinate bar that pulses while the sync runs (CP-S8, CP-S12).
@Composable
private fun SyncProgressBlock(
    text: String,
    percentage: Int,
    isPulsing: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(
            text = text,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DashboardDimens.syncPaddingSmall),
            color = SimTheme.extendedColors.textSecondary,
            style = SimTheme.typography.bodyMedium,
        )
        SimLinearProgress(
            progress = { percentage / PERCENT },
            modifier = Modifier.padding(horizontal = SimTheme.spacing.small, vertical = SimTheme.spacing.small),
            style = SimLinearProgressStyles.BlueLarge,
            pulse = isPulsing,
        )
    }
}

// Instruction line with an orange underlined link span; the whole line is clickable (a clickable TextView without background,
// so no ripple). 8dp side margins outside the touch area, [contentPadding] inside it.
@Composable
private fun InstructionText(
    text: AnnotatedString,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    color: Color = SimTheme.extendedColors.textSecondary,
    contentPadding: PaddingValues = PaddingValues(bottom = SimTheme.spacing.small),
) {
    Text(
        text = text,
        modifier = modifier
            .padding(horizontal = SimTheme.spacing.small)
            .fillMaxWidth()
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(contentPadding)
            .testTag(tag),
        color = color,
        style = SimTheme.typography.bodyMedium,
    )
}

// Footer line (Text.Body2.Secondary, 8dp side margins)
@Composable
private fun FooterText(
    text: String,
    modifier: Modifier = Modifier,
    tag: String? = null,
    color: Color = SimTheme.extendedColors.textSecondary,
) {
    Text(
        text = text,
        modifier = modifier
            .padding(horizontal = SimTheme.spacing.small)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        color = color,
        style = SimTheme.typography.bodyMedium,
    )
}

// Section header: orange all-caps Body1, 4dp padding, 4dp below (standalone only, CP-S14).
@Composable
private fun SectionHeader(
    text: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier
            .padding(bottom = SimTheme.spacing.extraSmall)
            .padding(SimTheme.spacing.extraSmall)
            .testTag(tag),
        color = SimTheme.extendedColors.textAccent,
        style = SimTheme.typography.bodyLarge,
    )
}

// sectionDivider*: a 2dp gap showing the off-white background (standalone only, CP-S14).
@Composable
private fun SectionDivider(
    tag: String,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(DashboardDimens.sectionDivider)
            .testTag(tag),
    )
}

// Info and error popups: message and "OK"; back and outside touches dismiss them, as the legacy AppCompat AlertDialog (O-7).
// The hint is a false positive: SimAlertDialog (another module) emits a dialog window, so this function is not read-only.
@Suppress("ComposeReadOnlyComposable")
@Composable
private fun SyncInfoPopupDialog(
    popup: SyncInfoPopup,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SimAlertDialog(
        message = popupMessage(popup),
        confirmText = stringResource(IDR.string.sync_info_details_ok),
        onConfirm = onDismiss,
        onDismissRequest = onDismiss,
        modifier = modifier.testTag(if (popup is SyncInfoPopup.Error) SyncInfoTags.ERROR_DIALOG else SyncInfoTags.INFO_DIALOG),
        confirmTestTag = SyncInfoTags.OK_BUTTON,
    )
}

@Composable
@ReadOnlyComposable
private fun popupMessage(popup: SyncInfoPopup): String = when (popup) {
    SyncInfoPopup.RecordsInfo -> stringResource(IDR.string.sync_info_details_event_sync_default)
    SyncInfoPopup.ImagesInfo -> stringResource(IDR.string.sync_info_details_image_sync_default)
    SyncInfoPopup.ModulesInfo -> stringResource(IDR.string.sync_info_details_module_selection)
    is SyncInfoPopup.Error -> syncErrorPopupMessage(popup.toSyncInfoError())
}

private const val PERCENT = 100f
