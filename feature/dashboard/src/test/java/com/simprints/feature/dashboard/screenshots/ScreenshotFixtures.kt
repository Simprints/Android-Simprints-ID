package com.simprints.feature.dashboard.screenshots

import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState.DailyActivityUi
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.settings.syncinfo.RecordSyncVisibleState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionImages
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionModules
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionRecords
import com.simprints.feature.dashboard.settings.syncinfo.SyncProgressInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncProgressInfoPart
import com.simprints.feature.dashboard.settings.syncinfo.modulecount.ModuleCount

// Fixed, realistic data for the reference screenshots. No clock reads, so the images are stable.

internal val PROJECT_DETAILS_LOADED = ProjectDetailsUiState(
    isLoaded = true,
    title = "Maternal Health Kenya",
    lastUser = "field.worker.01",
    lastScanner = "SP424242",
)

internal val DAILY_ACTIVITY_ALL_COUNTS = DailyActivityUiState(
    activity = DailyActivityUi(
        enrolments = 12,
        identifications = 34,
        verifications = 5,
        currentDate = "Nov 15, 2022",
    ),
)

internal val DAILY_ACTIVITY_EMPTY = DailyActivityUiState(
    activity = DailyActivityUi(
        enrolments = 0,
        identifications = 0,
        verifications = 0,
        currentDate = "Nov 15, 2022",
    ),
)

private const val LAST_SYNC = "5 minutes ago"

// The ViewModel prepends a total row (blank name) to the selected modules.
internal val MODULE_COUNTS = listOf(
    ModuleCount(name = "", count = 1250),
    ModuleCount(name = "Nairobi North", count = 640),
    ModuleCount(name = "Nairobi South", count = 410),
    ModuleCount(name = "Kisumu", count = 200),
)

internal val SYNC_RECORDS_IDLE = SyncInfoSectionRecords(
    counterTotalRecords = "1250",
    counterRecordsToUpload = "3",
    counterRecordsToDownload = "12",
    counterImagesToUpload = "24",
    recordSyncVisibleState = RecordSyncVisibleState.ON_STANDBY,
    isSyncButtonVisible = true,
    isSyncButtonEnabled = true,
    isFooterSyncInProgressVisible = false,
    isFooterLastSyncTimeVisible = true,
    footerLastSyncMinutesAgo = LAST_SYNC,
)

internal val SYNC_IMAGES_IDLE = SyncInfoSectionImages(
    counterImagesToUpload = "0",
    isInstructionDefaultVisible = true,
    isSyncButtonEnabled = true,
    isFooterLastSyncTimeVisible = true,
    footerLastSyncMinutesAgo = LAST_SYNC,
)

internal val SYNC_MODULES_SELECTED = SyncInfoSectionModules(
    isSectionAvailable = true,
    moduleCounts = MODULE_COUNTS,
)

/** Synced and idle, as on a project with image upload and module selection. */
internal val SYNC_INFO_IDLE = SyncInfo(
    isImageSyncSectionVisible = true,
    syncInfoSectionRecords = SYNC_RECORDS_IDLE,
    syncInfoSectionImages = SYNC_IMAGES_IDLE,
    syncInfoSectionModules = SYNC_MODULES_SELECTED,
)

/** Records sync running: counters are blank (spinners) while syncing, the button reads "syncing" and is disabled. */
internal val SYNC_INFO_IN_PROGRESS = SYNC_INFO_IDLE.copy(
    syncInfoSectionRecords = SyncInfoSectionRecords(
        recordSyncVisibleState = RecordSyncVisibleState.IN_PROGRESS,
        isProgressVisible = true,
        progress = SyncProgressInfo(
            progressParts = listOf(
                SyncProgressInfoPart(isPending = false, areNumbersVisible = true, currentNumber = 45, totalNumber = 120),
            ),
            progressBarPercentage = 38,
        ),
        isSyncButtonVisible = true,
        isSyncButtonEnabled = false,
        isFooterSyncInProgressVisible = false,
    ),
)

/** Pre-logout up-sync (LogoutSync host): records and images combined, in progress. */
internal val SYNC_INFO_PRE_LOGOUT_IN_PROGRESS = SyncInfo(
    syncInfoSectionRecords = SyncInfoSectionRecords(
        isCounterRecordsToDownloadVisible = false,
        isCounterImagesToUploadVisible = true,
        counterImagesToUpload = "24",
        recordSyncVisibleState = RecordSyncVisibleState.IN_PROGRESS,
        isProgressVisible = true,
        progress = SyncProgressInfo(
            progressParts = listOf(
                SyncProgressInfoPart(isPending = false, areNumbersVisible = true, currentNumber = 2, totalNumber = 3),
                SyncProgressInfoPart(isPending = true),
            ),
            progressBarPercentage = 33,
        ),
        isSyncButtonVisible = false,
        isFooterSyncInProgressVisible = true,
    ),
)

/** Pre-logout up-sync (LogoutSync host): everything uploaded, ready to log out. */
internal val SYNC_INFO_PRE_LOGOUT_READY = SyncInfo(
    syncInfoSectionRecords = SyncInfoSectionRecords(
        counterTotalRecords = "1250",
        counterRecordsToUpload = "0",
        isCounterRecordsToDownloadVisible = false,
        isCounterImagesToUploadVisible = true,
        counterImagesToUpload = "0",
        recordSyncVisibleState = RecordSyncVisibleState.NOTHING,
        isSyncButtonVisible = false,
        isFooterSyncInProgressVisible = false,
        isFooterReadyToLogOutVisible = true,
    ),
)
