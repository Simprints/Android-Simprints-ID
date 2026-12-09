package com.simprints.feature.dashboard.settings.syncinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.simprints.feature.dashboard.compose.InvisibleBox
import com.simprints.feature.dashboard.compose.overlapNext
import com.simprints.infra.composecommon.components.SimButton
import com.simprints.infra.composecommon.components.SimLinearProgress
import com.simprints.infra.composecommon.components.SimLinearProgressStyles
import com.simprints.infra.composecommon.text.annotatedStringResource
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.composecommon.theme.bold
import com.simprints.infra.resources.R as IDR

/**
 * Sync info rendered from [state] for [placement]. Shared by the standalone screen and the embedded panels; it neither scrolls nor
 * applies insets (the host does).
 *
 * Visibility decisions that combine the placement with the state come from [SyncInfoRenderRules]. Hidden elements are left out,
 * except the configuration progress bar, the progress blocks and the image footer, which keep their space through [InvisibleBox].
 */
@Composable
internal fun SyncInfoContent(
    state: SyncInfoUiState,
    placement: SyncInfoPlacement,
    popup: SyncInfoPopup?,
    onAction: (SyncInfoUiAction) -> Unit,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    onOpenStandaloneSyncInfo: () -> Unit,
    actions: SyncInfoShellActions,
    modifier: Modifier = Modifier,
) {
    val syncInfo = state.syncInfo
    val areSectionHeadersVisible = placement.showsSectionHeaders
    // The off-white background shows between the white sections.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SimTheme.extendedColors.neutral),
    ) {
        ConfigurationProgress(isVisible = syncInfo.isConfigurationLoadingProgressBarVisible)
        if (placement.showsStatusHeader) {
            StatusHeader(
                isDetailsVisible = placement.showsDetailsLink,
                onDetailsClick = onOpenStandaloneSyncInfo,
            )
        }
        if (syncInfo.isLoginPromptSectionVisible) {
            ReLoginSection(onLoginClick = { onAction(SyncInfoUiAction.RequestLogin) })
        }
        RecordsSection(
            records = syncInfo.syncInfoSectionRecords,
            placement = placement,
            onSyncClick = { onAction(SyncInfoUiAction.SyncRecordsClicked) },
            onPopupChange = onPopupChange,
            actions = actions,
        )
        if (areSectionHeadersVisible) SectionDivider(tag = SyncInfoTags.RECORDS_DIVIDER)
        if (SyncInfoRenderRules.isImageSectionVisible(placement, syncInfo)) {
            ImagesSection(
                images = syncInfo.syncInfoSectionImages,
                isHeaderVisible = areSectionHeadersVisible,
                onSyncClick = { onAction(SyncInfoUiAction.SyncImagesClicked) },
                onPopupChange = onPopupChange,
                onOpenWirelessSettings = actions.onOpenWirelessSettings,
            )
        }
        if (areSectionHeadersVisible) SectionDivider(tag = SyncInfoTags.IMAGES_DIVIDER)
        if (SyncInfoRenderRules.isModuleSectionVisible(placement, syncInfo.syncInfoSectionModules)) {
            ModulesSection(
                modules = syncInfo.syncInfoSectionModules,
                isHeaderVisible = areSectionHeadersVisible,
                isListVisible = placement.showsModuleList,
                onPopupChange = onPopupChange,
                onSelectModules = actions.onSelectModules,
            )
        }
        if (!areSectionHeadersVisible) {
            // White strip closing the card
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SimTheme.spacing.extraSmall)
                    .background(SimTheme.colors.surface)
                    .testTag(SyncInfoTags.SECTION_FOOTER),
            )
        }
    }

    if (popup != null) {
        SyncInfoPopupDialog(popup = popup, onDismiss = { onPopupChange(null) })
    }
}

// Indeterminate blue bar in a white strip; the strip keeps its height while the bar is hidden.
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

// Bold title with the "Details" link drawn over it. The link spans the whole row (text at the end), so the whole header row opens
// the standalone screen, kept from the previous implementation. The header overlaps the next section, which is drawn over it.
@Composable
private fun StatusHeader(
    isDetailsVisible: Boolean,
    onDetailsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .overlapNext(SimTheme.spacing.small)
            .background(SimTheme.colors.surface)
            .padding(horizontal = SimTheme.spacing.extraSmall)
            .testTag(SyncInfoTags.STATUS_HEADER),
    ) {
        Text(
            text = stringResource(IDR.string.sync_info_header_title),
            modifier = Modifier
                .fillMaxWidth()
                .padding(SimTheme.spacing.small),
            color = SimTheme.extendedColors.textPrimary,
            style = SimTheme.typography.titleLarge.bold(),
        )
        if (isDetailsVisible) {
            Text(
                text = annotatedStringResource(IDR.string.sync_info_header_settings_button),
                modifier = Modifier
                    .fillMaxWidth()
                    // No ripple, kept from the previous implementation.
                    .clickable(interactionSource = null, indication = null, onClick = onDetailsClick)
                    .padding(SimTheme.spacing.small)
                    .testTag(SyncInfoTags.DETAILS_BUTTON),
                color = SimTheme.extendedColors.interactive,
                textAlign = TextAlign.End,
                style = SimTheme.typography.titleLarge,
            )
        }
    }
}

@Composable
private fun ReLoginSection(
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = SimTheme.spacing.extraSmall)
            .background(SimTheme.colors.surface)
            .padding(horizontal = SimTheme.spacing.small, vertical = SimTheme.spacing.small)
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
