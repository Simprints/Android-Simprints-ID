package com.simprints.feature.dashboard.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.PreferenceListScaffold
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.feature.dashboard.settings.SettingsUiState.UpdateConfigSummary
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimPreferenceCategory
import com.simprints.infra.composecommon.components.SimPreferenceItem
import com.simprints.infra.composecommon.components.SimSingleChoiceDialog
import com.simprints.infra.composecommon.components.SimSwitchPreference
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

/** Test tags of the settings screen; exposed as resource IDs for Appium. */
internal object SettingsTags : TestTagScope("settings") {
    val TOOLBAR = label("toolbar")
    val UP_BUTTON = button("up")

    // The scrolling list of preferences below the toolbar
    val CONTENT = label("content")
    val GENERAL_CATEGORY = label("general_category")
    val APP_DETAILS_CATEGORY = label("app_details_category")

    // Preference rows (`settings_btn_<key>`); the switch rows are toggleable
    val LANGUAGE_BUTTON = button("language")
    val FINGER_SELECTION_BUTTON = button("finger_selection")
    val SYNC_INFO_BUTTON = button("sync_info")
    val AUDIO_ALERT_BUTTON = button("audio_alert")
    val FACE_AUTO_CAPTURE_BUTTON = button("face_auto_capture")
    val UPDATE_CONFIG_BUTTON = button("update_config")
    val ABOUT_BUTTON = button("about")

    // The update configuration row's decorative `ic_config_update` (inside the row's merged node)
    val UPDATE_CONFIG_ICON = label("update_config_icon")

    // Language dialog (own window: tags exposed by SimSingleChoiceDialog); options by their index in the dialog
    val LANGUAGE_DIALOG = label("language_dialog")

    fun languageOption(index: Int) = item("language_$index")
}

/**
 * Settings route, the content of the `SettingsKey` entry.
 *
 * `ScreenStarted` is sent each time the entry starts, so the "last updated" text is current on return and after the app comes back
 * to the foreground. Password unlocks ([SettingsShellActions.passwordUnlocks]) are collected with `ObserveEffects`, so an unlock
 * delivered while the entry is stopped or not composed yet (rotation, process death) waits in the bridge's buffer.
 */
@Composable
internal fun SettingsScreen(
    onNavigateUp: () -> Unit,
    onOpenFingerSelection: () -> Unit,
    onOpenSyncInfo: () -> Unit,
    onOpenAbout: () -> Unit,
    actions: SettingsShellActions,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentViewModel by rememberUpdatedState(viewModel)
    LifecycleStartEffect(Unit) {
        currentViewModel.onAction(SettingsUiAction.ScreenStarted)
        onStopOrDispose { }
    }
    ObserveEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            is SettingsUiEffect.ShowPasswordDialog -> actions.onShowPasswordDialog(effect.password, effect.action.key)
            SettingsUiEffect.ConfigUpdated -> actions.onConfigUpdated()
            SettingsUiEffect.RelaunchApp -> actions.onRelaunchApp()
        }
    }
    ObserveEffects(actions.passwordUnlocks) { action -> viewModel.onAction(SettingsUiAction.PasswordUnlocked(action)) }

    SettingsScreenContent(
        state = state,
        layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
        onNavigateUp = onNavigateUp,
        onOpenFingerSelection = onOpenFingerSelection,
        onOpenSyncInfo = onOpenSyncInfo,
        onOpenAbout = onOpenAbout,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

/**
 * The settings screen for [state]: a "General" category (language, finger selection, sync information, the two switches, update
 * configuration) and an "App details" category (about).
 *
 * While the configuration is not loaded yet the audio alert switch is shown and finger selection and face auto-capture are hidden.
 */
@Composable
internal fun SettingsScreenContent(
    state: SettingsUiState,
    layout: ContentWidthLayout,
    onNavigateUp: () -> Unit,
    onOpenFingerSelection: () -> Unit,
    onOpenSyncInfo: () -> Unit,
    onOpenAbout: () -> Unit,
    onAction: (SettingsUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    PreferenceListScaffold(
        title = stringResource(IDR.string.dashboard_settings_title),
        toolbarTag = SettingsTags.TOOLBAR,
        upTag = SettingsTags.UP_BUTTON,
        contentTag = SettingsTags.CONTENT,
        layout = layout,
        onNavigateUp = onNavigateUp,
        modifier = modifier,
        // In its own window; composed with the screen's content, so the content composable emits one piece of content
        dialog = { LanguageDialog(state = state, onAction = onAction) },
    ) {
        SettingsPreferences(
            state = state,
            onOpenFingerSelection = onOpenFingerSelection,
            onOpenSyncInfo = onOpenSyncInfo,
            onOpenAbout = onOpenAbout,
            onAction = onAction,
        )
    }
}

// Hidden preferences are not composed.
@Composable
private fun ColumnScope.SettingsPreferences(
    state: SettingsUiState,
    onOpenFingerSelection: () -> Unit,
    onOpenSyncInfo: () -> Unit,
    onOpenAbout: () -> Unit,
    onAction: (SettingsUiAction) -> Unit,
) {
    SimPreferenceCategory(
        title = stringResource(IDR.string.dashboard_preferences_general_category_title),
        modifier = Modifier.testTag(SettingsTags.GENERAL_CATEGORY),
    )
    SimPreferenceItem(
        title = stringResource(IDR.string.dashboard_preference_select_language_title),
        summary = state.languageCode?.let { languageNames()[it] },
        onClick = { onAction(SettingsUiAction.LanguageClicked) },
        modifier = Modifier.testTag(SettingsTags.LANGUAGE_BUTTON),
    )
    // Hidden until loaded
    if (state.isFingerprintSettingsVisible == true) {
        SimPreferenceItem(
            title = stringResource(IDR.string.dashboard_preference_view_fingers_title),
            summary = stringResource(IDR.string.dashboard_preference_summary_settings_fingers),
            onClick = onOpenFingerSelection,
            modifier = Modifier.testTag(SettingsTags.FINGER_SELECTION_BUTTON),
        )
    }
    SimPreferenceItem(
        title = stringResource(IDR.string.dashboard_preference_sync_information_title),
        summary = stringResource(IDR.string.dashboard_preference_summary_sync_information),
        onClick = onOpenSyncInfo,
        modifier = Modifier.testTag(SettingsTags.SYNC_INFO_BUTTON),
    )
    // Shown until loaded
    if (state.isFingerprintSettingsVisible != false) {
        SimSwitchPreference(
            title = stringResource(IDR.string.dashboard_preference_enable_audio_on_scan_complete),
            summary = stringResource(IDR.string.dashboard_preference_summary_enable_audio_on_scan_complete),
            checked = state.isAudioAlertEnabled,
            onCheckedChange = { onAction(SettingsUiAction.AudioAlertToggled(it)) },
            modifier = Modifier.testTag(SettingsTags.AUDIO_ALERT_BUTTON),
        )
    }
    // Hidden until loaded
    if (state.isFaceAutoCaptureVisible == true) {
        SimSwitchPreference(
            title = stringResource(IDR.string.dashboard_preference_enable_auto_capture),
            summary = stringResource(IDR.string.dashboard_preference_summary_enable_auto_capture),
            checked = state.isFaceAutoCaptureEnabled,
            onCheckedChange = { onAction(SettingsUiAction.FaceAutoCaptureToggled(it)) },
            modifier = Modifier.testTag(SettingsTags.FACE_AUTO_CAPTURE_BUTTON),
        )
    }
    SimPreferenceItem(
        title = stringResource(IDR.string.dashboard_preference_update_config_title),
        summary = updateConfigSummary(state.updateConfigSummary),
        onClick = { onAction(SettingsUiAction.UpdateConfigClicked) },
        modifier = Modifier.testTag(SettingsTags.UPDATE_CONFIG_BUTTON),
        trailing = {
            // Decorative, in its own grey (untinted): the 48dp drawable scaled into a 48dp box with 8dp padding
            Image(
                painter = painterResource(R.drawable.ic_config_update),
                contentDescription = null,
                modifier = Modifier
                    .testTag(SettingsTags.UPDATE_CONFIG_ICON)
                    .size(UPDATE_CONFIG_ICON_SIZE)
                    .padding(SimTheme.spacing.small),
            )
        },
    )
    SimPreferenceCategory(
        title = stringResource(IDR.string.dashboard_preference_app_details_category_title),
        dividerAbove = true,
        modifier = Modifier.testTag(SettingsTags.APP_DETAILS_CATEGORY),
    )
    SimPreferenceItem(
        title = stringResource(IDR.string.dashboard_preference_app_details_title),
        onClick = onOpenAbout,
        modifier = Modifier.testTag(SettingsTags.ABOUT_BUTTON),
    )
}

@Composable
@ReadOnlyComposable
private fun updateConfigSummary(summary: UpdateConfigSummary): String = when (summary) {
    UpdateConfigSummary.Empty -> stringResource(IDR.string.dashboard_preference_summary_update_config)
    UpdateConfigSummary.Scheduled -> stringResource(IDR.string.dashboard_preference_update_config_scheduled)
    is UpdateConfigSummary.LastUpdated -> stringResource(
        IDR.string.dashboard_preference_summary_update_config_last_updated,
        summary.sinceLastUpdate,
    )
}

/**
 * Single-choice language dialog, without title or buttons, shown while `isLanguageDialogVisible`.
 *
 * A pick, back or a touch outside closes it at once through a local "closed by user" flag, before the state hides it, and is
 * reported only once: a second pick during the save would otherwise relaunch the app twice. The flag is cleared when the state
 * hides the dialog, so the next `LanguageClicked` opens it again. It is saveable, so a rotation in between does not bring a closed
 * dialog back.
 */
@Composable
private fun LanguageDialog(
    state: SettingsUiState,
    onAction: (SettingsUiAction) -> Unit,
) {
    var isClosedByUser by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.isLanguageDialogVisible) {
        if (!state.isLanguageDialogVisible) isClosedByUser = false
    }
    if (!state.isLanguageDialogVisible || isClosedByUser) return

    val languages = availableLanguages(state.languageOptions, languageNames())
    SimSingleChoiceDialog(
        title = null,
        options = languages.map { (_, name) -> name },
        selectedIndex = state.languageCode?.let { code -> languages.indexOfFirst { (option, _) -> option == code } } ?: -1,
        // The flag is read when the callback runs, so a second pick or back before the dialog has left the screen reports nothing
        onSelect = { index ->
            if (!isClosedByUser) {
                isClosedByUser = true
                onAction(SettingsUiAction.LanguageSelected(languages[index].first))
            }
        },
        onDismissRequest = {
            if (!isClosedByUser) {
                isClosedByUser = true
                onAction(SettingsUiAction.LanguageDialogDismissed)
            }
        },
        modifier = Modifier.testTag(SettingsTags.LANGUAGE_DIALOG),
        optionTestTag = SettingsTags::languageOption,
    )
}

// Previews: fingerprint (last updated), face, update scheduled, nothing loaded yet, language dialog, each at every window size.

@SimWindowSizePreviews
@Composable
private fun SettingsScreenPreview(
    @PreviewParameter(SettingsPreviewStates::class) state: SettingsUiState,
) {
    SimComposeRoot {
        SettingsScreenContent(
            state = state,
            layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
            onNavigateUp = {},
            onOpenFingerSelection = {},
            onOpenSyncInfo = {},
            onOpenAbout = {},
            onAction = {},
        )
    }
}

private class SettingsPreviewStates : PreviewParameterProvider<SettingsUiState> {
    private val fingerprint = SettingsUiState(
        isFingerprintSettingsVisible = true,
        isFaceAutoCaptureVisible = false,
        languageCode = "en",
        languageOptions = listOf("en", "am", "fr", "om"),
        configLastUpdated = "5 minutes ago",
    )

    override val values = sequenceOf(
        fingerprint,
        fingerprint.copy(isFingerprintSettingsVisible = false, isFaceAutoCaptureVisible = true),
        fingerprint.copy(isConfigUpdateScheduled = true),
        SettingsUiState(),
        fingerprint.copy(isLanguageDialogVisible = true),
    )
}

private val UPDATE_CONFIG_ICON_SIZE = 48.dp
