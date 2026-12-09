package com.simprints.feature.dashboard.requestlogin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.simprints.feature.dashboard.compose.DashboardDimens
import com.simprints.feature.dashboard.compose.OnResumeEffect
import com.simprints.feature.dashboard.compose.maxContentWidth
import com.simprints.feature.troubleshooting.AutoResettingClickCounter
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimAlertDialog
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

internal object RequestLoginTags : TestTagScope("request_login") {
    val LOGO_BUTTON = button("logo")
    val LIBSIMPRINTS_LABEL = label("libsimprints")
    val VERSION_LABEL = label("version")
    val MESSAGE_LABEL = label("message")
    val DEVICE_ID_LABEL = label("device_id")
    val LOGOUT_REASON_DIALOG = label("logout_reason_dialog")
    val CLOSE_BUTTON = button("close")
}

/**
 * Content of the [RequestLoginKey] entry.
 *
 * - The logout reason is shown once per entry and stays open until the user closes it. Both the shown-once flag and the open dialog
 *   are saveable, so a configuration change or process death keeps the dialog open, and once closed it does not come back, also
 *   after an XML round trip (troubleshooting).
 * - Ten quick taps on the logo open troubleshooting.
 * - [onResume] is called each time the entry resumes; the entry redirects a signed-in user from there.
 */
@Composable
internal fun RequestLoginScreen(
    logoutReason: LogoutReason?,
    onResume: () -> Unit,
    actions: RequestLoginShellActions,
    modifier: Modifier = Modifier,
) {
    var wasLogoutReasonDisplayed by rememberSaveable { mutableStateOf(false) }
    var displayedLogoutReason by rememberSaveable { mutableStateOf<LogoutReason?>(null) }
    LaunchedEffect(logoutReason) {
        if (logoutReason != null && !wasLogoutReasonDisplayed) {
            wasLogoutReasonDisplayed = true
            displayedLogoutReason = logoutReason
        }
    }

    OnResumeEffect(onResume)

    // Requires so many clicks in short window to make it less likely to open on accident
    val clickCounter = remember { AutoResettingClickCounter(requiredClicks = 10) }
    val clickResetScope = rememberCoroutineScope()

    RequestLoginScreenContent(
        deviceId = actions.deviceId,
        versionName = actions.packageVersionName,
        logoutReason = displayedLogoutReason,
        onLogoClick = { if (clickCounter.handleClick(clickResetScope)) actions.onOpenTroubleshooting() },
        onLogoutReasonDismissed = { displayedLogoutReason = null },
        modifier = modifier,
    )
}

/**
 * The blue background fills the whole window, behind the system bars; the centred column sits inside the safe drawing area,
 * is at most [DashboardDimens.contentMaxWidth] wide and scrolls when the window is too short (phone landscape).
 *
 * All texts use `textOnDark` (87% white), including three labels that used to be pure white, which has no token.
 */
@Composable
internal fun RequestLoginScreenContent(
    deviceId: String,
    versionName: String,
    logoutReason: LogoutReason?,
    onLogoClick: () -> Unit,
    onLogoutReasonDismissed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SimTheme.colors.primary),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(
                    start = SimTheme.spacing.medium,
                    end = SimTheme.spacing.medium,
                    bottom = SimTheme.spacing.medium,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .maxContentWidth()
                    .verticalScroll(rememberScrollState())
                    // Vertically centred while it fits; scrolls from the top when it does not.
                    .heightIn(min = maxHeight),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val textColor = SimTheme.extendedColors.textOnDark
                Image(
                    painter = painterResource(IDR.drawable.simprints_logo),
                    // Hidden 10-tap entry to troubleshooting: clickable but unlabelled and without ripple, on purpose.
                    contentDescription = null,
                    modifier = Modifier
                        .size(LOGO_SIZE)
                        .clickable(interactionSource = null, indication = null, onClick = onLogoClick)
                        .testTag(RequestLoginTags.LOGO_BUTTON),
                )
                Text(
                    text = stringResource(IDR.string.dashboard_request_login_libsimprints_label),
                    modifier = Modifier
                        .padding(top = SimTheme.spacing.extraLarge)
                        .testTag(RequestLoginTags.LIBSIMPRINTS_LABEL),
                    color = textColor,
                    style = SimTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(IDR.string.dashboard_request_login_simprints_version, versionName),
                    modifier = Modifier
                        .padding(top = SimTheme.spacing.extraSmall)
                        .testTag(RequestLoginTags.VERSION_LABEL),
                    color = textColor,
                    style = SimTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(IDR.string.dashboard_request_login_message),
                    modifier = Modifier
                        .padding(top = SimTheme.spacing.medium)
                        .testTag(RequestLoginTags.MESSAGE_LABEL),
                    color = textColor,
                    textAlign = TextAlign.Center,
                    style = SimTheme.typography.headlineMedium,
                )
                // The device ID can be selected and copied
                SelectionContainer(modifier = Modifier.padding(top = SimTheme.spacing.medium)) {
                    Text(
                        text = stringResource(IDR.string.dashboard_request_login_device_id, deviceId),
                        modifier = Modifier.testTag(RequestLoginTags.DEVICE_ID_LABEL),
                        color = textColor,
                        textAlign = TextAlign.Center,
                        style = SimTheme.typography.headlineSmall,
                    )
                }
            }
        }
    }

    if (logoutReason != null) {
        // Back and outside touches dismiss it.
        SimAlertDialog(
            title = logoutReason.title,
            message = logoutReason.body,
            confirmText = stringResource(IDR.string.dashboard_request_login_close_reason_dialog),
            onConfirm = onLogoutReasonDismissed,
            onDismissRequest = onLogoutReasonDismissed,
            modifier = Modifier.testTag(RequestLoginTags.LOGOUT_REASON_DIALOG),
            confirmTestTag = RequestLoginTags.CLOSE_BUTTON,
        )
    }
}

@SimWindowSizePreviews
@Composable
private fun RequestLoginScreenPreview() {
    SimComposeRoot {
        RequestLoginScreenContent(
            deviceId = PREVIEW_DEVICE_ID,
            versionName = PREVIEW_VERSION,
            logoutReason = null,
            onLogoClick = {},
            onLogoutReasonDismissed = {},
        )
    }
}

@SimWindowSizePreviews
@Composable
private fun RequestLoginScreenLogoutReasonPreview() {
    SimComposeRoot {
        RequestLoginScreenContent(
            deviceId = PREVIEW_DEVICE_ID,
            versionName = PREVIEW_VERSION,
            logoutReason = LogoutReason(
                title = "Logged out",
                body = "The project configuration has changed. Please log in again.",
            ),
            onLogoClick = {},
            onLogoutReasonDismissed = {},
        )
    }
}

private const val PREVIEW_DEVICE_ID = "deviceId"
private const val PREVIEW_VERSION = "2026.4.0"

// Simprints logo
private val LOGO_SIZE = 100.dp
