package com.simprints.feature.dashboard.compose

import androidx.fragment.app.Fragment
import com.simprints.feature.dashboard.settings.SettingsGatedAction
import com.simprints.feature.dashboard.settings.about.AboutGatedAction
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Routes settings password unlocks from a Fragment shell to the Navigation 3 entries of its host (handoff section 6.1, P2-D4,
 * BR-7).
 *
 * `SettingsPasswordDialogFragment` stays a DialogFragment shown on the shell's `childFragmentManager`, and it has one result
 * key per FragmentManager, so the shell registers one listener and the bridge routes each unlock to its entry. Each flow is a
 * buffered channel with one collector (the entry route, through `ObserveEffects`), so an unlock waits until its entry collects
 * (for example after a rotation, or while the entry is stopped) and is delivered once.
 *
 * - Main shell ([register]): by action key, as the legacy Settings and About Fragments did with `fromKey`: `language` to
 *   Settings ([settingsUnlocks]), `logout` and `troubleshooting` to About ([aboutUnlocks]); unknown keys are dropped. The
 *   Settings entry (PR-7) and the About entry (PR-9) collect them.
 * - Logout shell ([registerForDecline]): every unlock goes to the Decline entry ([declineUnlocks]), whatever its action key, as
 *   the legacy `LogoutSyncDeclineFragment` listened (`onSuccess = { processLogoutConfirmation() }`); its dialog has no key.
 */
internal class PasswordUnlockBridge {
    private val settings = Channel<SettingsGatedAction>(Channel.BUFFERED)
    private val about = Channel<AboutGatedAction>(Channel.BUFFERED)
    private val decline = Channel<Unit>(Channel.BUFFERED)

    val settingsUnlocks: Flow<SettingsGatedAction> = settings.receiveAsFlow()
    val aboutUnlocks: Flow<AboutGatedAction> = about.receiveAsFlow()
    val declineUnlocks: Flow<Unit> = decline.receiveAsFlow()

    /**
     * Main shell: listens for the password dialog's result on [fragment]'s `childFragmentManager`, with the Fragment's lifecycle,
     * as the legacy Settings and About Fragments do, and routes it by action key ([onUnlocked]). A result set while the Fragment
     * is stopped (or re-created) arrives once it is started again. Registering again replaces the listener.
     */
    fun register(fragment: Fragment) {
        SettingsPasswordDialogFragment.registerForResult(
            fragmentManager = fragment.childFragmentManager,
            lifecycleOwner = fragment,
            onSuccess = ::onUnlocked,
        )
    }

    /**
     * Logout shell: listens like [register], but every unlock goes to [declineUnlocks] ([onDeclineUnlocked]), as the legacy
     * Decline Fragment's listener did.
     */
    fun registerForDecline(fragment: Fragment) {
        SettingsPasswordDialogFragment.registerForResult(
            fragmentManager = fragment.childFragmentManager,
            lifecycleOwner = fragment,
            onSuccess = { onDeclineUnlocked() },
        )
    }

    fun onUnlocked(actionKey: String?) {
        SettingsGatedAction.fromKey(actionKey)?.let { action ->
            settings.trySend(action)
            return
        }
        AboutGatedAction.fromKey(actionKey)?.let { action -> about.trySend(action) }
    }

    fun onDeclineUnlocked() {
        decline.trySend(Unit)
    }
}
