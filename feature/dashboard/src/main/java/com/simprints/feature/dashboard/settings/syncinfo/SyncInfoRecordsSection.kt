package com.simprints.feature.dashboard.settings.syncinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.InvisibleBox
import com.simprints.infra.composecommon.components.SimButton
import com.simprints.infra.composecommon.components.SimCircularProgress
import com.simprints.infra.composecommon.text.annotatedStringResource
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

@Composable
internal fun RecordsSection(
    records: SyncInfoSectionRecords,
    placement: SyncInfoPlacement,
    onSyncClick: () -> Unit,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    actions: SyncInfoShellActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SimTheme.colors.surface)
            .padding(SimTheme.spacing.small),
    ) {
        if (placement.showsSectionHeaders) {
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
        // The logout panel shows the images counter with the records.
        if (placement.combinesRecordsAndImages) {
            CounterRow(
                iconRes = R.drawable.ic_images,
                label = stringResource(IDR.string.sync_info_images_to_up_sync),
                value = records.counterImagesToUpload,
                tag = SyncInfoTags.COMBO_IMAGES_TO_UPLOAD,
            )
        }

        // Instruction or progress above the button, bottom-aligned in a fixed 110dp block.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(INSTRUCTION_BLOCK_HEIGHT),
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
            if (SyncInfoRenderRules.isSyncButtonVisible(placement, records)) {
                SimButton(
                    text = stringResource(SyncInfoRenderRules.syncButtonText(records)),
                    onClick = onSyncClick,
                    enabled = records.isSyncButtonEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SimTheme.spacing.extraSmall)
                        .testTag(SyncInfoTags.SYNC_RECORDS_BUTTON),
                )
            }
        }

        RecordsFooter(records = records, placement = placement)
    }
}

// The instruction line for the records sync state, if it has one.
@Composable
private fun RecordsInstruction(
    records: SyncInfoSectionRecords,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    actions: SyncInfoShellActions,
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

        // Primary text colour, unlike the other instructions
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

// Fixed 20dp box; the lines are stacked at its top start, each shown independently.
@Composable
private fun RecordsFooter(
    records: SyncInfoSectionRecords,
    placement: SyncInfoPlacement,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(FOOTER_HEIGHT),
    ) {
        if (records.isFooterLastSyncTimeVisible) {
            FooterText(
                text = syncLastSyncText(records.footerLastSyncMinutesAgo),
                tag = SyncInfoTags.FOOTER_LAST_SYNC,
            )
        }
        if (SyncInfoRenderRules.isFooterSyncInProgressVisible(placement, records)) {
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
                    modifier = Modifier.size(SYNC_SPINNER_SIZE),
                    color = SimTheme.extendedColors.successStrong,
                )
            }
        }
    }
}

// Fixed heights of the instruction/progress block and the footer line, so the button and footer do not move when the sync
// state changes
private val INSTRUCTION_BLOCK_HEIGHT = 110.dp
private val FOOTER_HEIGHT = 20.dp
