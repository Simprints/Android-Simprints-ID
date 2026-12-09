package com.simprints.feature.dashboard.settings.syncinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.InvisibleBox
import com.simprints.infra.composecommon.components.SimButton
import com.simprints.infra.composecommon.components.SimButtonStyles
import com.simprints.infra.composecommon.text.annotatedStringResource
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

@Composable
internal fun ImagesSection(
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
            // Keeps its space while hidden
            InvisibleBox(
                hidden = !images.isProgressVisible,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .testTag(SyncInfoTags.IMAGES_PROGRESS),
            ) {
                SyncProgressBlock(
                    text = syncProgressText(images.progress, IDR.string.sync_info_item_image),
                    percentage = images.progress.progressBarPercentage,
                    isPulsing = images.isProgressVisible,
                )
            }
        }
        SimButton(
            text = stringResource(SyncInfoRenderRules.imageSyncButtonText(images)),
            onClick = onSyncClick,
            enabled = images.isSyncButtonEnabled,
            // A red stop button while images sync
            style = if (images.isProgressVisible) SimButtonStyles.Red else SimButtonStyles.Default,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SimTheme.spacing.extraSmall)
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
