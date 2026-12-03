package com.simprints.feature.dashboard.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import kotlinx.coroutines.flow.Flow
import com.simprints.infra.resources.R as IDR

/** Test tags of the settings screen (handoff section 6.4); exposed as resource IDs for Appium. */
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
 * Shell lambdas of the Settings entry (handoff sections 5.5, 7.3): navigation out of the Main host and the effects the shell
 * performs. `MainFragment` builds them, so every navigation and platform call exists once (D-4).
 *
 * - [onOpenSyncInfo]: the standalone `syncInfoFragment` (`action_mainFragment_to_syncInfoFragment`). Finger selection and About
 *   are the host's `FingerSelectionKey` (PR-8) and `AboutKey` (PR-9) entries, so the route takes them separately
 *   (`onOpenFingerSelection`, `onOpenAbout`), as up.
 * - [onShowPasswordDialog]: the settings password dialog (default title) with the gated action's key, on the shell's child
 *   FragmentManager (CP-T5); its unlocks come back through the route's `passwordUnlocks`.
 * - [onConfigUpdated]: the "Configuration updated" toast (P2-D7); [onRelaunchApp]: `finishAffinity` and a new `DashboardActivity`
 *   without a transition (PC-51/52).
 */
@Immutable
internal class SettingsShellActions(
    val onOpenSyncInfo: () -> Unit,
    val onShowPasswordDialog: (password: String, actionKey: String) -> Unit,
    val onConfigUpdated: () -> Unit,
    val onRelaunchApp: () -> Unit,
)

/**
 * Settings route, the content of the `SettingsKey` Navigation 3 entry of the Main host (handoff sections 5.5, 7.2; legacy
 * destination `settingsFragment`).
 *
 * - The ViewModel comes from the entry (`hiltViewModel()`, cleared when the entry is popped, section 7.4); its state is collected
 *   while the entry is STARTED, as the legacy `repeatOnLifecycle(STARTED)`.
 * - `ScreenStarted` each time the entry starts: on entry, on return from another destination (the shell's view is re-created) and
 *   when the app comes back to the foreground, as the legacy Fragment sent it from its view's `repeatOnLifecycle(STARTED)` (CP-T6).
 * - Effects (`ObserveEffects`): the password dialog, the toast and the relaunch go to the shell ([actions], CP-T5).
 * - [onNavigateUp], [onOpenFingerSelection] and [onOpenAbout]: the host's Navigation 3 pop of this entry and pushes of the
 *   `FingerSelectionKey` (PR-8) and `AboutKey` (PR-9) entries, not shell calls.
 * - [passwordUnlocks]: the shell's password unlock bridge for the `language` key (P2-D4); each unlock is `PasswordUnlocked`, as the
 *   legacy `registerForResult(onSuccess = { fromKey(it)?.let(PasswordUnlocked) })`. Collected with `ObserveEffects` too, so an unlock
 *   delivered while the entry is stopped or not composed yet (rotation, process death) waits in the bridge's buffer (BR-7).
 */
@Composable
internal fun SettingsScreen(
    onNavigateUp: () -> Unit,
    onOpenFingerSelection: () -> Unit,
    onOpenAbout: () -> Unit,
    actions: SettingsShellActions,
    passwordUnlocks: Flow<SettingsGatedAction>,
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
    ObserveEffects(passwordUnlocks) { action -> viewModel.onAction(SettingsUiAction.PasswordUnlocked(action)) }

    SettingsScreenContent(
        state = state,
        layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
        onNavigateUp = onNavigateUp,
        onOpenFingerSelection = onOpenFingerSelection,
        onOpenSyncInfo = actions.onOpenSyncInfo,
        onOpenAbout = onOpenAbout,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

/**
 * The settings screen for [state] (`fragment_settings.xml` + `preference_general.xml`, CP-T1): white background, blue toolbar
 * "Settings" with up, and the AndroidX preference list: category "GENERAL" with Language, View default fingers, Sync Information, the
 * audio alert and face auto-capture switches and Update configuration (trailing `ic_config_update`); the divider and category
 * "APP DETAILS" with About.
 *
 * - Visibility (CP-T2, D-3 XML defaults): finger selection iff `isFingerprintSettingsVisible == true`, the audio switch iff it is not
 *   `false` (shown while unknown), face auto-capture iff `isFaceAutoCaptureVisible == true`.
 * - Summaries: the language name (none while unknown or without a name); update configuration per [UpdateConfigSummary] (CP-T3:
 *   the XML summary, "started", or the XML summary with "Last updated: x", also for an empty x, O-10).
 * - Switches render the stored values and send the new value (`AudioAlertToggled` / `FaceAutoCaptureToggled`, CP-T7).
 * - Clicks: language → `LanguageClicked`; update configuration → `UpdateConfigClicked`; finger selection and about (the host's
 *   entries since PR-8 / PR-9) and sync information (the shell) → their lambdas (CP-T8).
 * - The language dialog: see [LanguageDialog] (CP-T4).
 * - Insets: the scaffold's safe drawing padding (status bar under the toolbar, navigation bar) is applied to the scrolling list.
 * - [layout]: full width (legacy) or, on expanded windows, the list at most 500dp wide and centred (section 11.3, P2-D11).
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

// preference_general.xml, in order; hidden preferences are not composed (AndroidX removes them from the list)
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
    // XML default: hidden (`isPreferenceVisible="false"`)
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
    // XML default: shown
    if (state.isFingerprintSettingsVisible != false) {
        SimSwitchPreference(
            title = stringResource(IDR.string.dashboard_preference_enable_audio_on_scan_complete),
            summary = stringResource(IDR.string.dashboard_preference_summary_enable_audio_on_scan_complete),
            checked = state.isAudioAlertEnabled,
            onCheckedChange = { onAction(SettingsUiAction.AudioAlertToggled(it)) },
            modifier = Modifier.testTag(SettingsTags.AUDIO_ALERT_BUTTON),
        )
    }
    // XML default: hidden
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
            // view_settings_update_config_item.xml: decorative, in its own grey (`simprints_text_grey_light`, untinted)
            Image(
                painter = painterResource(R.drawable.ic_config_update),
                contentDescription = null,
                modifier = Modifier
                    .testTag(SettingsTags.UPDATE_CONFIG_ICON)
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
 * The language dialog (`MaterialAlertDialogBuilder.setSingleChoiceItems`, CP-T4) while `isLanguageDialogVisible`: the configured
 * languages that have a name, the current one selected (none when unknown), **no title and no buttons** (O-12).
 *
 * - A pick sends `LanguageSelected(code)` once and closes the dialog at once (P2-D14): the legacy dialog dismissed itself on a pick
 *   ("a second pick during the save would otherwise relaunch the app twice"), before the state confirmed it.
 * - Back and a touch outside send `LanguageDialogDismissed` and close it at once too, as the legacy dialog closed on cancel before
 *   the state hid it; a second back is not reported again (the legacy cancel listener fired once).
 * - Closed by the state (`isLanguageDialogVisible` false) nothing is reported. The local "closed" flag is cleared when the state
 *   hides the dialog, so the next `LanguageClicked` opens it again. It is saveable, so a rotation in between does not bring a
 *   picked dialog back (handoff section 11.3).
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

// Previews (section 6.3): fingerprint (last updated), face, update scheduled, nothing loaded yet, language dialog, each at every
// window size.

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
