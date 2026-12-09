package com.simprints.feature.dashboard.settings

import com.simprints.infra.config.store.models.SettingsPasswordConfig

internal data class SettingsUiState(
    // Finger selection and audio alert. null: not loaded yet; finger selection is hidden and the audio alert shown.
    val isFingerprintSettingsVisible: Boolean? = null,
    // null: not loaded yet, hidden.
    val isFaceAutoCaptureVisible: Boolean? = null,
    // null: not loaded yet, no language summary.
    val languageCode: String? = null,
    val languageOptions: List<String> = emptyList(),
    val passwordConfig: SettingsPasswordConfig = SettingsPasswordConfig.NotSet,
    // Relative "since last update" text from ConfigSyncCache, re-read on every ScreenStarted so it is current whenever the screen
    // is shown. null: not read yet, the update-config row shows its default summary.
    val configLastUpdated: String? = null,
    // From the update-config click until the next refresh emission.
    val isConfigUpdateScheduled: Boolean = false,
    // Shows languageOptions with languageCode selected. State, not an effect, so the dialog comes back after view re-creation.
    val isLanguageDialogVisible: Boolean = false,
    // Stored switch values. Read from storage when the ViewModel is created, then kept equal to storage. Defaults match
    // SettingsSwitchesStore.
    val isAudioAlertEnabled: Boolean = false,
    val isFaceAutoCaptureEnabled: Boolean = true,
) {
    val updateConfigSummary: UpdateConfigSummary
        get() = when {
            isConfigUpdateScheduled -> UpdateConfigSummary.Scheduled
            !configLastUpdated.isNullOrEmpty() -> UpdateConfigSummary.LastUpdated(configLastUpdated)
            else -> UpdateConfigSummary.Empty
        }

    sealed interface UpdateConfigSummary {
        data object Empty : UpdateConfigSummary

        data object Scheduled : UpdateConfigSummary

        data class LastUpdated(
            val sinceLastUpdate: String,
        ) : UpdateConfigSummary
    }
}

// Actions that sit behind the settings password. The key is passed through SettingsPasswordDialogFragment and back.
internal enum class SettingsGatedAction(
    val key: String,
) {
    LANGUAGE("language"),
    ;

    companion object {
        fun fromKey(key: String?): SettingsGatedAction? = entries.firstOrNull { it.key == key }
    }
}

internal sealed interface SettingsUiAction {
    // Sent once, from the ViewModel's init.
    data object Load : SettingsUiAction

    // Sent each time the screen's view reaches STARTED: re-reads the "since last update" text.
    data object ScreenStarted : SettingsUiAction

    data object LanguageClicked : SettingsUiAction

    data class PasswordUnlocked(
        val action: SettingsGatedAction,
    ) : SettingsUiAction

    data class LanguageSelected(
        val code: String,
    ) : SettingsUiAction

    data object LanguageDialogDismissed : SettingsUiAction

    data object UpdateConfigClicked : SettingsUiAction

    // The new switch value, stored before the state changes.
    data class AudioAlertToggled(
        val isEnabled: Boolean,
    ) : SettingsUiAction

    data class FaceAutoCaptureToggled(
        val isEnabled: Boolean,
    ) : SettingsUiAction
}

internal sealed interface SettingsUiEffect {
    data class ShowPasswordDialog(
        val password: String,
        val action: SettingsGatedAction,
    ) : SettingsUiEffect

    // "Configuration updated" toast, once per update-config refresh.
    data object ConfigUpdated : SettingsUiEffect

    // Sent only after the new language is saved, so the relaunched app starts in it.
    data object RelaunchApp : SettingsUiEffect
}
