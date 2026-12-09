package com.simprints.feature.dashboard.settings.syncinfo

import androidx.annotation.StringRes
import com.simprints.infra.resources.R as IDR

/**
 * Pure decisions behind the sync info render: everything that combines the [SyncInfoPlacement] with the state, or chooses between
 * alternatives. The composables apply the results, and the string mappings in `SyncInfoTexts.kt` format them.
 */
internal object SyncInfoRenderRules {
    // The logout host hides the button when the state does; every other host always shows it.
    fun isSyncButtonVisible(
        placement: SyncInfoPlacement,
        records: SyncInfoSectionRecords,
    ): Boolean = !placement.isPreLogout || records.isSyncButtonVisible

    fun isFooterSyncInProgressVisible(
        placement: SyncInfoPlacement,
        records: SyncInfoSectionRecords,
    ): Boolean = placement.isPreLogout && records.isFooterSyncInProgressVisible

    // Hosts without the module list still show the section while no module is selected, so the user can select some.
    fun isModuleSectionVisible(
        placement: SyncInfoPlacement,
        modules: SyncInfoSectionModules,
    ): Boolean = modules.isSectionAvailable && (placement.showsModuleList || modules.moduleCounts.isEmpty())

    fun isImageSectionVisible(
        placement: SyncInfoPlacement,
        syncInfo: SyncInfo,
    ): Boolean = placement.showsImageSync && syncInfo.isImageSyncSectionVisible

    @StringRes
    fun syncButtonText(records: SyncInfoSectionRecords): Int = when {
        records.isProgressVisible -> IDR.string.sync_info_button_records_syncing
        records.isSyncButtonForRetry -> IDR.string.sync_info_button_try_again
        else -> IDR.string.sync_info_button_sync_records
    }

    @StringRes
    fun imageSyncButtonText(images: SyncInfoSectionImages): Int = if (images.isProgressVisible) {
        IDR.string.sync_info_button_images_sync_stop
    } else {
        IDR.string.sync_info_button_sync_images
    }

    // Priority: too many requests > maintenance with a known outage > maintenance > generic.
    fun errorPopupMessage(error: SyncInfoError): ErrorPopupMessage = when {
        error.isTooManyRequests -> ErrorPopupMessage.TooManyRequests
        error.isBackendMaintenance && error.backendMaintenanceEstimatedOutage > 0 -> ErrorPopupMessage.MaintenanceWithOutage(
            error.backendMaintenanceEstimatedOutage,
        )

        error.isBackendMaintenance -> ErrorPopupMessage.Maintenance
        else -> ErrorPopupMessage.Generic
    }

    fun progressLine(part: SyncProgressInfoPart): ProgressLine = when {
        part.isPending -> ProgressLine.Pending
        part.isDone -> ProgressLine.Done
        !part.areNumbersVisible -> ProgressLine.OngoingWithoutCounters
        else -> ProgressLine.Ongoing(part.currentNumber, part.totalNumber)
    }

    sealed interface ErrorPopupMessage {
        data object TooManyRequests : ErrorPopupMessage

        data class MaintenanceWithOutage(
            val estimatedOutage: Long,
        ) : ErrorPopupMessage

        data object Maintenance : ErrorPopupMessage

        data object Generic : ErrorPopupMessage
    }

    sealed interface ProgressLine {
        data object Pending : ProgressLine

        data object Done : ProgressLine

        data object OngoingWithoutCounters : ProgressLine

        data class Ongoing(
            val current: Int,
            val total: Int,
        ) : ProgressLine
    }
}
