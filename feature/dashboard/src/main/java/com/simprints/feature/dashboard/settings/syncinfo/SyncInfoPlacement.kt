package com.simprints.feature.dashboard.settings.syncinfo

/** Where the sync info is shown. Each placement decides which parts of the sync info are visible. */
internal enum class SyncInfoPlacement {
    /** The full sync information screen: section headers, image sync and the module list. */
    Standalone,

    /** The sync card on the main screen: a status header with a details link, records only. */
    MainCard,

    /** The pre-logout sync panel on the logout screen: a status header, records and images combined, logs out once synced. */
    LogoutPanel,
    ;

    val showsStatusHeader: Boolean get() = this != Standalone
    val showsDetailsLink: Boolean get() = this == MainCard
    val showsSectionHeaders: Boolean get() = this == Standalone
    val showsImageSync: Boolean get() = this == Standalone
    val showsModuleList: Boolean get() = this == Standalone
    val combinesRecordsAndImages: Boolean get() = this == LogoutPanel
    val isPreLogout: Boolean get() = this == LogoutPanel
}
