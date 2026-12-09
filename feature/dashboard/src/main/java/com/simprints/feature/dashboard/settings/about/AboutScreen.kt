package com.simprints.feature.dashboard.settings.about

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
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
import com.simprints.infra.resources.R as IDR

/** Test tags of the about screen; exposed as resource IDs for Appium. */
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
 * About route, the content of the `AboutKey` entry.
 *
 * The ViewModel loads once, from its `init`, so the route sends no load. Password unlocks ([AboutShellActions.passwordUnlocks]) are
 * collected with `ObserveEffects`, so an unlock delivered while the entry is stopped or not composed yet (rotation, process death)
 * waits in the bridge's buffer.
 */
@Composable
internal fun AboutScreen(
    onNavigateUp: () -> Unit,
    onNavigateToLogoutSync: () -> Unit,
    actions: AboutShellActions,
    modifier: Modifier = Modifier,
    viewModel: AboutViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            is AboutUiEffect.ShowPasswordDialog -> actions.onShowPasswordDialog(effect.password, effect.action.key)
            AboutUiEffect.NavigateToLogoutSync -> onNavigateToLogoutSync()
            AboutUiEffect.NavigateToTroubleshooting -> actions.onNavigateToTroubleshooting()
        }
    }
    ObserveEffects(actions.passwordUnlocks) { action -> viewModel.onAction(AboutUiAction.PasswordUnlocked(action)) }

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
 * The about screen for [state]: app version, device ID, scanner version (fingerprint projects only), sync & search configuration
 * and log out.
 *
 * Clicks on sync & search are counted towards the hidden troubleshooting entry. App version and scanner version are information
 * only, not clickable.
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
        // In its own window; composed with the screen's content, so the content composable emits one piece of content.
        // The cancel button is reported like back and a touch outside.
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
        // Hidden preferences are not composed.
        SimPreferenceItem(
            title = stringResource(IDR.string.dashboard_preference_app_version_title),
            summary = packageVersionName,
            modifier = Modifier.testTag(AboutTags.APP_VERSION_BUTTON),
        )
        SimPreferenceItem(
            title = stringResource(IDR.string.dashboard_preference_device_id_title),
            summary = deviceId,
            onClick = onCopyDeviceId,
            modifier = Modifier.testTag(AboutTags.DEVICE_ID_BUTTON),
        )
        // Hidden until loaded
        if (state.isScannerVersionVisible == true) {
            SimPreferenceItem(
                title = stringResource(IDR.string.dashboard_preference_scanner_version_title),
                summary = state.lastScannerVersion,
                modifier = Modifier.testTag(AboutTags.SCANNER_VERSION_BUTTON),
            )
        }
        SimPreferenceItem(
            title = stringResource(IDR.string.dashboard_preference_sync_and_search_title),
            summary = state.syncAndSearchConfig?.let { syncAndSearchSummary(it) },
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

@Composable
@ReadOnlyComposable
internal fun syncAndSearchSummary(config: SyncAndSearchConfig): String = stringResource(
    IDR.string.dashboard_preference_sync_and_search_summary,
    stringResource(config.sync.label),
    stringResource(config.search.label),
)

// Previews: fingerprint, no scanner, nothing loaded yet, logout confirmation, each at every window size.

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
        syncAndSearchConfig = SyncAndSearchConfig(sync = RecordScope.PROJECT, search = RecordScope.MODULE),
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
