package com.simprints.feature.dashboard.compose

import androidx.fragment.app.Fragment
import com.simprints.feature.dashboard.settings.SettingsGatedAction
import com.simprints.feature.dashboard.settings.about.AboutGatedAction
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Routes settings password unlocks from the `DashboardFragment` shell to the Navigation 3 entries that asked for them (handoff
 * section 6.1, P2-D4, BR-7).
 *
 * `SettingsPasswordDialogFragment` stays a DialogFragment shown on the shell's `childFragmentManager`, and it has one result key per
 * FragmentManager, so the shell registers one listener ([register]) and the bridge routes each unlock by its action key
 * ([onUnlocked]):
 * - `language` to Settings ([settingsUnlocks]), as the legacy Settings Fragment did with `fromKey`;
 * - `logout` and `troubleshooting` to About ([aboutUnlocks]), as the legacy About Fragment did;
 * - no key to Decline ([declineUnlocks]): its dialog has no key, and the legacy `LogoutSyncDeclineFragment` took every unlock of its
 *   own FragmentManager (`onSuccess = { processLogoutConfirmation() }`);
 * - unknown keys are dropped.
 *
 * Each flow is a buffered channel with one collector (the entry route, through `ObserveEffects`), so an unlock waits until its entry
 * collects (for example after a rotation, or while the entry is stopped) and is delivered once.
 */
internal class PasswordUnlockBridge {
    private val settings = Channel<SettingsGatedAction>(Channel.BUFFERED)
    private val about = Channel<AboutGatedAction>(Channel.BUFFERED)
    private val decline = Channel<Unit>(Channel.BUFFERED)

    val settingsUnlocks: Flow<SettingsGatedAction> = settings.receiveAsFlow()
    val aboutUnlocks: Flow<AboutGatedAction> = about.receiveAsFlow()
    val declineUnlocks: Flow<Unit> = decline.receiveAsFlow()

    /**
     * Listens for the password dialog's result on [fragment]'s `childFragmentManager`, with the Fragment's lifecycle, as the legacy
     * Settings, About and Decline Fragments do, and routes it ([onUnlocked]). A result set while the Fragment is stopped (or
     * re-created) arrives once it is started again. Registering again replaces the listener.
     */
    fun register(fragment: Fragment) {
        SettingsPasswordDialogFragment.registerForResult(
            fragmentManager = fragment.childFragmentManager,
            lifecycleOwner = fragment,
            onSuccess = ::onUnlocked,
        )
    }

    fun onUnlocked(actionKey: String?) {
        if (actionKey == null) {
            decline.trySend(Unit)
            return
        }
        SettingsGatedAction.fromKey(actionKey)?.let { action ->
            settings.trySend(action)
            return
        }
        AboutGatedAction.fromKey(actionKey)?.let { action -> about.trySend(action) }
    }
}
