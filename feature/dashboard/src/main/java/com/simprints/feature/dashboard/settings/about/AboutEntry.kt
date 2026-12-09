package com.simprints.feature.dashboard.settings.about

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.onTop
import com.simprints.feature.dashboard.compose.pop
import com.simprints.feature.dashboard.compose.push
import com.simprints.feature.dashboard.logout.sync.LogoutSyncKey
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** About (legacy `aboutFragment`), pushed by Settings. */
@Serializable
internal data object AboutKey : NavKey

/**
 * What the About entry needs from the `DashboardFragment` shell (handoff sections 5.6, 7.3).
 *
 * - [packageVersionName], [deviceId]: injected into the shell (`@PackageVersionName`, `@DeviceID`), as the legacy
 *   `AboutFragment`'s fields.
 * - [onShowPasswordDialog]: the settings password dialog (default title) with the gated action's key (`logout` /
 *   `troubleshooting`), on the shell's child FragmentManager; [passwordUnlocks]: its unlocks, from the shell's password unlock
 *   bridge (P2-D4, BR-7).
 * - [onNavigateToTroubleshooting]: `graph_troubleshooting`.
 * - [onCopyDeviceId]: the "Copied to clipboard" toast and the device ID on the clipboard (CP-A2).
 */
@Immutable
internal class AboutShellActions(
    val packageVersionName: String,
    val deviceId: String,
    val onShowPasswordDialog: (password: String, actionKey: String) -> Unit,
    val onNavigateToTroubleshooting: () -> Unit,
    val onCopyDeviceId: () -> Unit,
    val passwordUnlocks: Flow<AboutGatedAction>,
)

/**
 * The About entry: the logout pushes the pre-logout sync; toolbar up and back pop it. The password dialog and troubleshooting only
 * open while About is on top (an unlock from a leaving screen would stay buffered and the next visit would act on it).
 */
internal fun EntryProviderScope<NavKey>.aboutEntry(
    backStack: NavBackStack<NavKey>,
    actions: AboutShellActions,
) {
    entry<AboutKey> {
        val entryActions = remember(backStack, actions) {
            AboutShellActions(
                packageVersionName = actions.packageVersionName,
                deviceId = actions.deviceId,
                onShowPasswordDialog = backStack.onTop(AboutKey, actions.onShowPasswordDialog),
                onNavigateToTroubleshooting = backStack.onTop(AboutKey, actions.onNavigateToTroubleshooting),
                onCopyDeviceId = actions.onCopyDeviceId,
                passwordUnlocks = actions.passwordUnlocks,
            )
        }
        AboutScreen(
            onNavigateUp = backStack.pop(AboutKey),
            onNavigateToLogoutSync = backStack.push(from = AboutKey, to = LogoutSyncKey),
            actions = entryActions,
        )
    }
}
