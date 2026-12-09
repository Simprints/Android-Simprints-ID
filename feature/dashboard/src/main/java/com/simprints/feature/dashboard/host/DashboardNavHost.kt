package com.simprints.feature.dashboard.host

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.simprints.feature.dashboard.base.baseEntry
import com.simprints.feature.dashboard.logout.sync.logoutSyncEntry
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineShellActions
import com.simprints.feature.dashboard.logout.syncdecline.logoutSyncDeclineEntry
import com.simprints.feature.dashboard.main.MainShellActions
import com.simprints.feature.dashboard.main.mainEntry
import com.simprints.feature.dashboard.requestlogin.RequestLoginShellActions
import com.simprints.feature.dashboard.requestlogin.requestLoginEntry
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import com.simprints.feature.dashboard.settings.about.aboutEntry
import com.simprints.feature.dashboard.settings.fingerselection.fingerSelectionEntry
import com.simprints.feature.dashboard.settings.settingsEntry
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.syncInfoEntry
import kotlinx.coroutines.flow.Flow

/**
 * The dashboard's Navigation 3 host, the whole content of [DashboardFragment] (docs/migration/compose-ui.md §2). Each screen
 * registers its entry from its own package (`<Screen>Entry.kt`: key, `<Screen>ShellActions` and entry function).
 *
 * - The back stack comes from `rememberNavBackStack`, so it survives the shell's view being re-created after an XML round trip,
 *   configuration changes and process death.
 * - Each entry keeps its saveable state and its own ViewModel store (`hiltViewModel()`) until it is popped, not when the shell's
 *   view is destroyed.
 * - Base and request login replace the whole stack with Main or request login on resume ([isSignedIn]). A logout re-creates the
 *   shell with [startKey] set to request login.
 * - Main → Settings → Finger selection / About / Sync information; Main's sync card and the logout sync panel → Sync information;
 *   About → Logout sync → Decline. Toolbar up and back pop the top entry; with a single entry, back is not handled here and falls
 *   through to the Activity, which finishes.
 * - Navigation and shell actions only act while their entry is on top (see `BackStackGuards.kt`).
 *
 * Each sync info host (Main's card, the standalone screen, the logout panel) owns its own `SyncInfoViewModel` (`SyncInfoHost`); all
 * share [syncInfo] and [syncInfoResults].
 */
@Composable
internal fun DashboardNavHost(
    startKey: NavKey,
    isSignedIn: () -> Boolean,
    requestLogin: RequestLoginShellActions,
    main: MainShellActions,
    settings: SettingsShellActions,
    about: AboutShellActions,
    syncInfo: SyncInfoShellActions,
    syncInfoResults: Flow<SyncInfoUiAction>,
    logoutSyncDecline: LogoutSyncDeclineShellActions,
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(startKey)
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            baseEntry(backStack, isSignedIn)
            requestLoginEntry(backStack, isSignedIn, requestLogin)
            mainEntry(backStack, main, syncInfo, syncInfoResults)
            settingsEntry(backStack, settings)
            fingerSelectionEntry(backStack)
            aboutEntry(backStack, about)
            syncInfoEntry(backStack, syncInfo, syncInfoResults)
            logoutSyncEntry(backStack, syncInfo, syncInfoResults)
            logoutSyncDeclineEntry(backStack, logoutSyncDecline)
        },
    )
}
