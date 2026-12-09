package com.simprints.feature.dashboard.host

import androidx.fragment.app.Fragment
import com.simprints.feature.dashboard.settings.SettingsGatedAction
import com.simprints.feature.dashboard.settings.about.AboutGatedAction
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Routes settings password unlocks from the [DashboardFragment] shell to the Navigation 3 entries that asked for them.
 *
 * `SettingsPasswordDialogFragment` is shown on the shell's `childFragmentManager` and has one result key per FragmentManager, so the
 * shell registers one listener ([register]) and the bridge routes each unlock by its action key ([onUnlocked]): Settings keys to
 * [settingsUnlocks], About keys to [aboutUnlocks], no key (the Decline dialog) to [declineUnlocks]; unknown keys are dropped.
 *
 * Each flow is a buffered channel with one collector (the entry, through `ObserveEffects`), so an unlock waits until its entry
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
     * Listens for the password dialog's result on [fragment]'s `childFragmentManager`, with the Fragment's lifecycle, and routes it
     * ([onUnlocked]). A result set while the Fragment is stopped (or re-created) arrives once it is started again. Registering again
     * replaces the listener.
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
