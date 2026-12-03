package com.simprints.feature.dashboard.settings.syncinfo

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.simprints.core.tools.utils.TimeUtils
import com.simprints.infra.resources.R as IDR

/*
 * String mappings of the sync info render rules for Compose (handoff section 6.1), the same strings the legacy
 * SyncInfoFragment builds with getString. The decisions stay in SyncInfoRenderRules.
 */

/**
 * Progress text: one line per progress part, joined with new lines. Part `i` is named by [itemNames]`[i]`, and parts beyond
 * the named items by `sync_info_item_default` (legacy `renderProgress`).
 */
@Composable
@ReadOnlyComposable
internal fun syncProgressText(
    progress: SyncProgressInfo,
    @StringRes vararg itemNames: Int,
): String = progress.progressParts
    .mapIndexed { index, part ->
        val itemName = stringResource(itemNames.getOrNull(index) ?: IDR.string.sync_info_item_default)
        when (val line = SyncInfoRenderRules.progressLine(part)) {
            SyncInfoRenderRules.ProgressLine.Pending -> stringResource(IDR.string.sync_info_progress_pending, itemName)
            SyncInfoRenderRules.ProgressLine.Done -> stringResource(IDR.string.sync_info_progress_complete, itemName)
            SyncInfoRenderRules.ProgressLine.OngoingWithoutCounters -> stringResource(
                IDR.string.sync_info_progress_ongoing_no_counters,
                itemName,
            )

            is SyncInfoRenderRules.ProgressLine.Ongoing -> stringResource(
                IDR.string.sync_info_progress_ongoing,
                itemName,
                line.current,
                line.total,
            )
        }
    }.joinToString(separator = "\n")

/** Error popup message, in the priority of [SyncInfoRenderRules.errorPopupMessage] (CP-S7). */
@Composable
@ReadOnlyComposable
internal fun syncErrorPopupMessage(error: SyncInfoError): String = when (val message = SyncInfoRenderRules.errorPopupMessage(error)) {
    SyncInfoRenderRules.ErrorPopupMessage.TooManyRequests -> stringResource(IDR.string.sync_info_details_too_many_modules)

    is SyncInfoRenderRules.ErrorPopupMessage.MaintenanceWithOutage -> stringResource(
        IDR.string.error_backend_maintenance_with_time_message,
        TimeUtils.getFormattedEstimatedOutage(message.estimatedOutage),
    )

    SyncInfoRenderRules.ErrorPopupMessage.Maintenance -> stringResource(IDR.string.error_backend_maintenance_message)

    SyncInfoRenderRules.ErrorPopupMessage.Generic -> stringResource(IDR.string.sync_info_details_error)
}

/** "Last sync: x" footer line (`sync_info_last_sync`). */
@Composable
@ReadOnlyComposable
internal fun syncLastSyncText(minutesAgo: String): String = stringResource(IDR.string.sync_info_last_sync, minutesAgo)
