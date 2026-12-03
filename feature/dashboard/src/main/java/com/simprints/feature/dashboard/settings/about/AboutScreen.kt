package com.simprints.feature.dashboard.settings.about

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.PreferenceListScaffold
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimAlertDialog
import com.simprints.infra.composecommon.components.SimPreferenceItem
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import com.simprints.infra.resources.R as IDR

/** Test tags of the about screen (handoff section 6.4); exposed as resource IDs for Appium. */
internal object AboutTags : TestTagScope("about") {
    val TOOLBAR = label("toolbar")
    val UP_BUTTON = button("up")

    // The scrolling list of preferences below the toolbar
    val CONTENT = label("content")

    // Preference rows (`about_btn_<key>`), each one clickable node
    val APP_VERSION_BUTTON = button("app_version")
    val DEVICE_ID_BUTTON = button("device_id")
    val SCANNER_VERSION_BUTTON = button("scanner_version")
    val SYNC_AND_SEARCH_BUTTON = button("sync_and_search")
    val LOGOUT_BUTTON = button("logout")

    // Logout confirmation dialog (own window: tags exposed by SimAlertDialog)
    val LOGOUT_CONFIRMATION_DIALOG = label("logout_confirmation_dialog")
    val DIALOG_LOG_OUT_BUTTON = button("dialog_log_out")
    val DIALOG_CANCEL_BUTTON = button("dialog_cancel")
}

/**
 * Shell values and lambdas of the About entry (handoff sections 5.6, 7.3). `MainFragment` builds them, so every navigation and
 * platform call exists once (D-4).
 *
 * - [packageVersionName], [deviceId]: injected into the Main shell (`@PackageVersionName`, `@DeviceID`), as the legacy
 *   `AboutFragment`'s fields.
 * - [onShowPasswordDialog]: the settings password dialog (default title) with the gated action's key (`logout` /
 *   `troubleshooting`), on the shell's child FragmentManager; its unlocks come back through the route's `passwordUnlocks`.
 * - [onNavigateToLogoutSync]: `logout_navigation` by destination ID; [onNavigateToTroubleshooting]: `graph_troubleshooting` by
 *   destination ID (section 7.3, no new action; the legacy actions carry no options).
 * - [onCopyDeviceId]: the "Copied to clipboard" toast and the device ID on the clipboard (CP-A2).
 */
@Immutable
internal class AboutShellActions(
    val packageVersionName: String,
    val deviceId: String,
    val onShowPasswordDialog: (password: String, actionKey: String) -> Unit,
    val onNavigateToLogoutSync: () -> Unit,
    val onNavigateToTroubleshooting: () -> Unit,
    val onCopyDeviceId: () -> Unit,
)

/**
 * About route, the content of the `AboutKey` Navigation 3 entry of the Main host (handoff sections 5.6, 7.2; legacy destination
 * `aboutFragment`).
 *
 * - The ViewModel comes from the entry (`hiltViewModel()`, cleared when the entry is popped, section 7.4); its state is collected
 *   while the entry is STARTED, as the legacy `repeatOnLifecycle(STARTED)`. It loads once, from its `init` (the legacy Fragment sent
 *   nothing on resume or start), so the route sends no load.
 * - Effects (`ObserveEffects`): the password dialog, the logout sync and troubleshooting navigation go to the shell ([actions],
 *   CP-A5).
 * - [passwordUnlocks]: the shell's password unlock bridge for the `logout` and `troubleshooting` keys (P2-D4); each unlock is
 *   `PasswordUnlocked`, as the legacy `registerForResult(onSuccess = { fromKey(it)?.let(PasswordUnlocked) })`. Collected with
 *   `ObserveEffects` too, so an unlock delivered while the entry is stopped or not composed yet (rotation, process death) waits in
 *   the bridge's buffer (BR-7).
 * - [onNavigateUp]: toolbar up, `popBackStack()` in the legacy Fragment; here the host pops this entry (CP-A6).
 */
@Composable
internal fun AboutScreen(
    onNavigateUp: () -> Unit,
    actions: AboutShellActions,
    passwordUnlocks: Flow<AboutGatedAction>,
    modifier: Modifier = Modifier,
    viewModel: AboutViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            is AboutUiEffect.ShowPasswordDialog -> actions.onShowPasswordDialog(effect.password, effect.action.key)
            AboutUiEffect.NavigateToLogoutSync -> actions.onNavigateToLogoutSync()
            AboutUiEffect.NavigateToTroubleshooting -> actions.onNavigateToTroubleshooting()
        }
    }
    ObserveEffects(passwordUnlocks) { action -> viewModel.onAction(AboutUiAction.PasswordUnlocked(action)) }

    AboutScreenContent(
        state = state,
        packageVersionName = actions.packageVersionName,
        deviceId = actions.deviceId,
        layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
        onNavigateUp = onNavigateUp,
        onCopyDeviceId = actions.onCopyDeviceId,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

/**
 * The about screen for [state] (`fragment_settings_about.xml` + `preference_about.xml`, CP-A1): white background, blue toolbar
 * "About" with up, and the AndroidX preference list without categories: App Version ([packageVersionName]), Device ID ([deviceId]),
 * Scanner Version, Sync & Search Configuration and Log Out.
 *
 * - Scanner Version (D-3 XML default: hidden) iff `isScannerVersionVisible == true`; its summary is `lastScannerVersion` (none while
 *   unknown).
 * - Sync & Search summary: "<Sync> Sync - <Search> Search", an untranslated English template (O-14), none while unknown.
 * - Clicks: Device ID → [onCopyDeviceId] (CP-A2); Sync & Search → `TroubleshootingClicked` (counted in the ViewModel, CP-A3); Log
 *   Out → `LogoutClicked`. App Version and Scanner Version have no click listener, but AndroidX preferences are selectable by
 *   default, so their rows stay clickable without an action (ripple, actionable for TalkBack; kept for parity, O-15).
 * - [AboutUiState.isLogoutConfirmationVisible]: the logout confirmation dialog (`MaterialAlertDialogBuilder`, CP-A4): `LOGOUT` →
 *   `LogoutConfirmed`; `CANCEL`, back and a touch outside → `LogoutConfirmationDismissed`. Driven by the state, so it comes back
 *   after a rotation.
 * - Insets: the scaffold's safe drawing padding (status bar under the toolbar, navigation bar) is applied to the scrolling list.
 * - [layout]: full width (legacy) or, on expanded windows, the list at most 500dp wide and centred (section 11.3, P2-D11).
 */
@Composable
internal fun AboutScreenContent(
    state: AboutUiState,
    packageVersionName: String,
    deviceId: String,
    layout: ContentWidthLayout,
    onNavigateUp: () -> Unit,
    onCopyDeviceId: () -> Unit,
    onAction: (AboutUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    PreferenceListScaffold(
        title = stringResource(IDR.string.dashboard_settings_about_title),
        toolbarTag = AboutTags.TOOLBAR,
        upTag = AboutTags.UP_BUTTON,
        contentTag = AboutTags.CONTENT,
        layout = layout,
        onNavigateUp = onNavigateUp,
        modifier = modifier,
        // The logout confirmation dialog (CP-A4, PC-63), in its own window; composed with the screen's content, so the content
        // composable emits one piece of content. The legacy `MaterialAlertDialogBuilder` dialog (title, message, `CANCEL` and
        // `LOGOUT`), as the Decline screen's (CP-X2): `LOGOUT` sends `LogoutConfirmed`, whose reduce hides the dialog; the legacy
        // cancel button calls `DialogInterface.cancel()`, reported like back and a touch outside.
        dialog = {
            if (state.isLogoutConfirmationVisible) {
                SimAlertDialog(
                    title = stringResource(IDR.string.dashboard_logout_confirmation_title),
                    message = stringResource(IDR.string.dashboard_logout_confirmation_message),
                    confirmText = stringResource(IDR.string.dashboard_logout_confirmation_log_out_button),
                    dismissText = stringResource(IDR.string.dashboard_logout_confirmation_cancel_button),
                    onConfirm = { onAction(AboutUiAction.LogoutConfirmed) },
                    onDismissRequest = { onAction(AboutUiAction.LogoutConfirmationDismissed) },
                    modifier = Modifier.testTag(AboutTags.LOGOUT_CONFIRMATION_DIALOG),
                    confirmTestTag = AboutTags.DIALOG_LOG_OUT_BUTTON,
                    dismissTestTag = AboutTags.DIALOG_CANCEL_BUTTON,
                )
            }
        },
    ) {
        // preference_about.xml, in order; hidden preferences are not composed (AndroidX removes them from the list)
        SimPreferenceItem(
            title = stringResource(IDR.string.dashboard_preference_app_version_title),
            summary = packageVersionName,
            // Selectable without a listener (O-15)
            onClick = {},
            modifier = Modifier.testTag(AboutTags.APP_VERSION_BUTTON),
        )
        SimPreferenceItem(
            title = stringResource(IDR.string.dashboard_preference_device_id_title),
            summary = deviceId,
            onClick = onCopyDeviceId,
            modifier = Modifier.testTag(AboutTags.DEVICE_ID_BUTTON),
        )
        // XML default: hidden (`isPreferenceVisible="false"`)
        if (state.isScannerVersionVisible == true) {
            SimPreferenceItem(
                title = stringResource(IDR.string.dashboard_preference_scanner_version_title),
                summary = state.lastScannerVersion,
                // Selectable without a listener (O-15)
                onClick = {},
                modifier = Modifier.testTag(AboutTags.SCANNER_VERSION_BUTTON),
            )
        }
        SimPreferenceItem(
            title = stringResource(IDR.string.dashboard_preference_sync_and_search_title),
            summary = state.syncAndSearchConfig?.let(::syncAndSearchSummary),
            onClick = { onAction(AboutUiAction.TroubleshootingClicked) },
            modifier = Modifier.testTag(AboutTags.SYNC_AND_SEARCH_BUTTON),
        )
        SimPreferenceItem(
            title = stringResource(IDR.string.dashboard_preference_logout_title),
            onClick = { onAction(AboutUiAction.LogoutClicked) },
            modifier = Modifier.testTag(AboutTags.LOGOUT_BUTTON),
        )
    }
}

/**
 * The legacy summary, an untranslated English template (O-14): each configuration name lower-cased and capitalised with the
 * default locale, as `AboutFragment.lowerCaseCapitalized` ("PROJECT", "MODULE" → "Project Sync - Module Search").
 */
internal fun syncAndSearchSummary(config: SyncAndSearchConfig): String =
    "${config.sync.lowerCaseCapitalized()} Sync - ${config.search.lowerCaseCapitalized()} Search"

private fun String.lowerCaseCapitalized() =
    lowercase(Locale.getDefault()).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

// Previews (section 6.3): fingerprint, no scanner, nothing loaded yet, logout confirmation, each at every window size.

@SimWindowSizePreviews
@Composable
private fun AboutScreenPreview(
    @PreviewParameter(AboutPreviewStates::class) state: AboutUiState,
) {
    SimComposeRoot {
        AboutScreenContent(
            state = state,
            packageVersionName = "2026.4.0",
            deviceId = "0123456789abcdef",
            layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
            onNavigateUp = {},
            onCopyDeviceId = {},
            onAction = {},
        )
    }
}

private class AboutPreviewStates : PreviewParameterProvider<AboutUiState> {
    private val fingerprint = AboutUiState(
        syncAndSearchConfig = SyncAndSearchConfig(sync = "PROJECT", search = "MODULE"),
        isScannerVersionVisible = true,
        lastScannerVersion = "SP424242",
    )

    override val values = sequenceOf(
        fingerprint,
        fingerprint.copy(isScannerVersionVisible = false),
        AboutUiState(),
        fingerprint.copy(isLogoutConfirmationVisible = true),
    )
}
