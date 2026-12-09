package com.simprints.feature.dashboard.settings.syncinfo

import android.os.Parcelable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.simprints.infra.composecommon.components.SimAlertDialog
import kotlinx.parcelize.Parcelize
import com.simprints.infra.resources.R as IDR

/**
 * The info or error popup on screen: transient UI state that the route saves across configuration changes. The error popup keeps
 * the error of the moment it was opened.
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
        val error: SyncInfoError,
    ) : SyncInfoPopup
}

// Info and error popups: message and "OK"; back and outside touches dismiss them.
// The hint is a false positive: SimAlertDialog (another module) emits a dialog window, so this function is not read-only.
@Suppress("ComposeReadOnlyComposable")
@Composable
internal fun SyncInfoPopupDialog(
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
    is SyncInfoPopup.Error -> syncErrorPopupMessage(popup.error)
}
