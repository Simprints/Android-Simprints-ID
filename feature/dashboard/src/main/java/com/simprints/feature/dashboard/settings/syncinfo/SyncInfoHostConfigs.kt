package com.simprints.feature.dashboard.settings.syncinfo

/**
 * The three sync info hosts as Kotlin constants (handoff section 4.6, P2-D3). The legacy layouts read the same values from the
 * `SyncFragmentContainerView` attributes of the `ConfigurableSyncInfoFragmentContainer` in fragment_main.xml and
 * fragment_logout_sync.xml; the standalone screen has no container and uses the defaults. SyncInfoHostConfigsTest checks that both
 * sources agree until the cleanup deletes the XML.
 */
internal object SyncInfoHostConfigs {
    // Standalone destination (`syncInfoFragment`): no container, so `SyncInfoFragmentConfig()`.
    val Standalone = SyncInfoFragmentConfig(
        isSyncInfoToolbarVisible = true,
        isSyncInfoStatusHeaderVisible = false,
        isSyncInfoStatusHeaderSettingsButtonVisible = false,
        areSyncInfoSectionHeadersVisible = true,
        isSyncInfoImageSyncVisible = true,
        isSyncInfoRecordsImagesCombined = false,
        isSyncInfoLogoutOnComplete = false,
        isSyncInfoModuleListVisible = true,
    )

    // Sync card on the main screen (fragment_main.xml `dashboard_sync_container`).
    val MainCard = SyncInfoFragmentConfig(
        isSyncInfoToolbarVisible = false,
        isSyncInfoStatusHeaderVisible = true,
        isSyncInfoStatusHeaderSettingsButtonVisible = true,
        areSyncInfoSectionHeadersVisible = false,
        isSyncInfoImageSyncVisible = false,
        isSyncInfoRecordsImagesCombined = false,
        isSyncInfoLogoutOnComplete = false,
        isSyncInfoModuleListVisible = false,
    )

    // Pre-logout sync panel on the logout screen (fragment_logout_sync.xml).
    val LogoutPanel = SyncInfoFragmentConfig(
        isSyncInfoToolbarVisible = false,
        isSyncInfoStatusHeaderVisible = true,
        isSyncInfoStatusHeaderSettingsButtonVisible = false,
        areSyncInfoSectionHeadersVisible = false,
        isSyncInfoImageSyncVisible = false,
        isSyncInfoRecordsImagesCombined = true,
        isSyncInfoLogoutOnComplete = true,
        isSyncInfoModuleListVisible = false,
    )
}
