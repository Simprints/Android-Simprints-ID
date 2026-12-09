package com.simprints.feature.dashboard.logout.sync

internal data class LogoutSyncUiState(
    // null: no value yet; the button is shown and the info text is hidden.
    val isLogoutWithoutSyncVisible: Boolean? = null,
)

// No actions: the only clicks on this screen are navigation, handled by the entry.
internal sealed interface LogoutSyncUiAction

internal sealed interface LogoutSyncUiEffect
