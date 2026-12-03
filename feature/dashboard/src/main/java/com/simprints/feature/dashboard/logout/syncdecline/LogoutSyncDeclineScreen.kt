package com.simprints.feature.dashboard.logout.syncdecline

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.DashboardScaffold
import com.simprints.feature.dashboard.compose.contentWidth
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimAlertDialog
import com.simprints.infra.composecommon.components.SimButton
import com.simprints.infra.composecommon.components.SimButtonStyles
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.composecommon.theme.bold
import kotlinx.coroutines.flow.Flow
import com.simprints.infra.resources.R as IDR

/** Test tags of the logout sync decline screen (handoff section 6.4); exposed as resource IDs for Appium. */
internal object LogoutSyncDeclineTags : TestTagScope("logout_sync_decline") {
    val TOOLBAR = label("toolbar")
    val UP_BUTTON = button("up")

    // The scrolling content below the toolbar
    val CONTENT = label("content")
    val WARNING_ICON = label("warning_icon")
    val WARNING_TITLE = label("warning_title")
    val WARNING_BODY = label("warning_body")
    val CANCEL_BUTTON = button("cancel")

    // "Log out" (red): asks for the confirmation or the password
    val CONFIRM_BUTTON = button("confirm")

    // Logout confirmation dialog (own window: tags exposed by SimAlertDialog)
    val LOGOUT_CONFIRMATION_DIALOG = label("logout_confirmation_dialog")
    val DIALOG_LOG_OUT_BUTTON = button("dialog_log_out")
    val DIALOG_CANCEL_BUTTON = button("dialog_cancel")
}

/**
 * Logout sync decline route, the content of the `LogoutSyncDeclineKey` Navigation 3 entry of the Logout host (handoff sections
 * 5.9, 7.2; legacy destination `logOutSyncDeclineFragment`).
 *
 * - The ViewModel comes from the entry (`hiltViewModel()`, cleared when the entry is popped, section 7.4); its state is collected
 *   while the entry is STARTED, as the legacy `repeatOnLifecycle(STARTED)`.
 * - Effects (`ObserveEffects`): [LogoutSyncDeclineUiEffect.ShowPasswordDialog] → [onShowPasswordDialog], the shell shows the
 *   settings password dialog with the logout title (CP-X3).
 * - [passwordUnlocks]: the shell's password unlock bridge. Every unlock confirms the logout (`LogoutConfirmed`), whatever its
 *   action key, as the legacy Fragment's `registerForResult(onSuccess = { processLogoutConfirmation() })` (CP-X3, PC-84). Collected
 *   with `ObserveEffects` too, so an unlock delivered while the entry is stopped or not composed yet (rotation, process death)
 *   waits in the bridge's buffer (BR-7).
 * - [onNavigateBack]: cancel and toolbar up, both `popBackStack()` in the legacy Fragment; here the host pops this entry.
 */
@Composable
internal fun LogoutSyncDeclineScreen(
    onNavigateBack: () -> Unit,
    onShowPasswordDialog: (password: String) -> Unit,
    passwordUnlocks: Flow<Unit>,
    modifier: Modifier = Modifier,
    viewModel: LogoutSyncDeclineViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            is LogoutSyncDeclineUiEffect.ShowPasswordDialog -> onShowPasswordDialog(effect.password)
        }
    }
    ObserveEffects(passwordUnlocks) { viewModel.onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) }

    LogoutSyncDeclineScreenContent(
        state = state,
        layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
        onNavigateUp = onNavigateBack,
        onCancel = onNavigateBack,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

/**
 * The logout sync decline screen for [state] (`fragment_logout_sync_decline.xml`, CP-X1): blue toolbar "Logout" with up; on the
 * blue background a scrolling column with the bold white warning title (`Text.Headline5.White.Bold`, `wrap_content` centred, 16dp
 * horizontal and 8dp vertical padding, the white `ic_warning` 16dp before the text), the white body (`Text.Body1.White`, same
 * padding) and, side by side, the orange `CANCEL` ([onCancel]) and red `LOG OUT` (`ConfirmClicked`) buttons, each half of the
 * width with 16dp margins around it.
 *
 * - [LogoutSyncDeclineUiState.isLogoutConfirmationVisible]: the logout confirmation dialog (`MaterialAlertDialogBuilder`, CP-X2):
 *   `LOG OUT` → `LogoutConfirmed`; `CANCEL`, back and a touch outside → `LogoutConfirmationDismissed`. Driven by the state, so it
 *   comes back after a rotation.
 * - Insets: the scaffold's safe drawing padding (status bar under the toolbar, navigation bar) is applied to the scrolling
 *   column; the legacy screen applied none (O-3, accepted divergence P2-D13).
 * - [layout]: full width (legacy) or, on expanded windows, the content at most 500dp wide and centred (section 11.3, P2-D11).
 */
@Composable
internal fun LogoutSyncDeclineScreenContent(
    state: LogoutSyncDeclineUiState,
    layout: ContentWidthLayout,
    onNavigateUp: () -> Unit,
    onCancel: () -> Unit,
    onAction: (LogoutSyncDeclineUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    DashboardScaffold(
        title = stringResource(IDR.string.dashboard_logout_title),
        toolbarTag = LogoutSyncDeclineTags.TOOLBAR,
        upTag = LogoutSyncDeclineTags.UP_BUTTON,
        onNavigateUp = onNavigateUp,
        containerColor = SimTheme.colors.primary,
        modifier = modifier,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .testTag(LogoutSyncDeclineTags.CONTENT)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            LogoutSyncDeclineWarning(
                onCancel = onCancel,
                onConfirm = { onAction(LogoutSyncDeclineUiAction.ConfirmClicked) },
                modifier = Modifier.contentWidth(layout),
            )
        }
    }

    if (state.isLogoutConfirmationVisible) {
        SimAlertDialog(
            title = stringResource(IDR.string.dashboard_logout_confirmation_title),
            message = stringResource(IDR.string.dashboard_logout_confirmation_message),
            confirmText = stringResource(IDR.string.dashboard_logout_confirmation_log_out_button),
            dismissText = stringResource(IDR.string.dashboard_logout_confirmation_cancel_button),
            onConfirm = { onAction(LogoutSyncDeclineUiAction.LogoutConfirmed) },
            // The legacy cancel button calls DialogInterface.cancel(), reported like back and a touch outside
            onDismissRequest = { onAction(LogoutSyncDeclineUiAction.LogoutConfirmationDismissed) },
            modifier = Modifier.testTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG),
            confirmTestTag = LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON,
            dismissTestTag = LogoutSyncDeclineTags.DIALOG_CANCEL_BUTTON,
        )
    }
}

// The scrolling content of fragment_logout_sync_decline.xml: warning title, body and the two buttons.
@Composable
private fun LogoutSyncDeclineWarning(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // `wrap_content` TextView with a start compound drawable, constrained to both sides: centred; the text, measured last,
        // wraps in the width left next to the icon
        Row(
            modifier = Modifier.padding(horizontal = SimTheme.spacing.medium, vertical = SimTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Decorative (section 11.4); drawn in its own white, as the untinted compound drawable
            Image(
                painter = painterResource(R.drawable.ic_warning),
                contentDescription = null,
                modifier = Modifier
                    .testTag(LogoutSyncDeclineTags.WARNING_ICON),
            )
            Spacer(modifier = Modifier.width(SimTheme.spacing.medium))
            Text(
                text = stringResource(IDR.string.dashboard_logout_confirmation_sync_decline_warning_title),
                style = SimTheme.typography.headlineMedium.bold(),
                color = SimTheme.extendedColors.textOnDark,
                modifier = Modifier.testTag(LogoutSyncDeclineTags.WARNING_TITLE),
            )
        }
        Text(
            text = stringResource(IDR.string.dashboard_logout_confirmation_sync_decline_warning_body),
            style = SimTheme.typography.bodyLarge,
            color = SimTheme.extendedColors.textOnDark,
            modifier = Modifier
                .padding(horizontal = SimTheme.spacing.medium, vertical = SimTheme.spacing.small)
                .testTag(LogoutSyncDeclineTags.WARNING_BODY),
        )
        // Each button is constrained between a side and the 50% guideline with 16dp margins, below the body; a shorter button is
        // centred next to a taller one (top and bottom constraints)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SimButton(
                text = stringResource(IDR.string.dashboard_logout_confirmation_cancel_button),
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .padding(SimTheme.spacing.medium)
                    .testTag(LogoutSyncDeclineTags.CANCEL_BUTTON),
            )
            SimButton(
                text = stringResource(IDR.string.dashboard_logout_confirmation_log_out_button),
                onClick = onConfirm,
                style = SimButtonStyles.Red,
                modifier = Modifier
                    .weight(1f)
                    .padding(SimTheme.spacing.medium)
                    .testTag(LogoutSyncDeclineTags.CONFIRM_BUTTON),
            )
        }
    }
}

// Previews (section 6.3): default and the confirmation dialog, each at every window size.

@SimWindowSizePreviews
@Composable
private fun LogoutSyncDeclineScreenPreview(
    @PreviewParameter(LogoutSyncDeclinePreviewStates::class) state: LogoutSyncDeclineUiState,
) {
    SimComposeRoot {
        LogoutSyncDeclineScreenContent(
            state = state,
            layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
            onNavigateUp = {},
            onCancel = {},
            onAction = {},
        )
    }
}

private class LogoutSyncDeclinePreviewStates : PreviewParameterProvider<LogoutSyncDeclineUiState> {
    override val values = sequenceOf(
        LogoutSyncDeclineUiState(isLogoutConfirmationVisible = false),
        LogoutSyncDeclineUiState(isLogoutConfirmationVisible = true),
    )
}
