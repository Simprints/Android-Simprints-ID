package com.simprints.feature.dashboard.main

import androidx.compose.runtime.Immutable
import com.simprints.feature.dashboard.settings.SettingsGatedAction
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.about.AboutGatedAction
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import kotlinx.coroutines.flow.Flow

/**
 * Shell lambdas of the Main Navigation 3 host (handoff sections 5.1, 5.5, 5.6, 6.1). `MainFragment` builds them from the navigation
 * functions it shares with the legacy menu and from its effect functions, so every navigation out of the host exists once (D-4,
 * section 7.3).
 *
 * - [onPrivacyNotice]: the privacy notice (XML, `graph_privacy`).
 * - [settings]: the Settings entry's navigation out of the host and its effects (PR-7); [settingsUnlocks]: the shell's password unlock
 *   bridge flow for the Settings entry (`language` key, P2-D4).
 * - [about]: the About entry's shell values (version name, device ID), its navigation out of the host (logout sync,
 *   troubleshooting), its password dialog and the device ID copy (PR-9); [aboutUnlocks]: the bridge flow for the About entry
 *   (`logout` and `troubleshooting` keys, P2-D4).
 *
 * Settings, Finger selection and About are the host's `SettingsKey` (PR-7, pushed by the menu), `FingerSelectionKey` (PR-8) and
 * `AboutKey` (PR-9) entries (both pushed by Settings; no shell call for the pushes).
 */
@Immutable
internal class MainShellActions(
    val onPrivacyNotice: () -> Unit,
    val settings: SettingsShellActions,
    val settingsUnlocks: Flow<SettingsGatedAction>,
    val about: AboutShellActions,
    val aboutUnlocks: Flow<AboutGatedAction>,
)
