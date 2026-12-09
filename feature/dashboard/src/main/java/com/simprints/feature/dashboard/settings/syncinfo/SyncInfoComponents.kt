package com.simprints.feature.dashboard.settings.syncinfo

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simprints.infra.composecommon.components.SimCircularProgress
import com.simprints.infra.composecommon.components.SimLinearProgress
import com.simprints.infra.composecommon.components.SimLinearProgressStyles
import com.simprints.infra.composecommon.theme.SimTheme

// Counter row: icon, name and the value, or a spinner while the value is blank.
@Composable
internal fun CounterRow(
    @DrawableRes iconRes: Int,
    label: String,
    value: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    SyncRow(
        iconRes = iconRes,
        label = label,
        modifier = modifier.testTag(tag),
    ) {
        if (value.isNotBlank()) {
            CounterValue(value = value, color = SimTheme.extendedColors.textSecondary)
        } else {
            // Spinner at the end, aligned with the values
            SimCircularProgress(
                modifier = Modifier
                    .padding(end = SimTheme.spacing.small)
                    .size(SYNC_SPINNER_SIZE),
                color = SimTheme.extendedColors.textTertiary,
            )
        }
    }
}

// The row layout shared by counters and module rows: 8dp vertical padding, 24dp icon with 4dp padding, one-line name with 4dp
// padding, value at the end. One merged accessibility node that reads the name and the value; the icon is decorative.
@Composable
internal fun SyncRow(
    @DrawableRes iconRes: Int,
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = SimTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            // Drawn at the drawable's intrinsic 24dp
            modifier = Modifier.padding(SimTheme.spacing.extraSmall),
            tint = SimTheme.extendedColors.textSecondary,
        )
        Text(
            text = label,
            modifier = Modifier
                .weight(1f)
                .padding(SimTheme.spacing.extraSmall),
            color = SimTheme.extendedColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = SimTheme.typography.bodyLarge,
        )
        value()
    }
}

@Composable
internal fun CounterValue(
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = value,
        modifier = modifier.padding(end = SimTheme.spacing.small),
        color = color,
        textAlign = TextAlign.End,
        style = SimTheme.typography.bodyLarge,
    )
}

// Progress text above a large blue determinate bar that pulses while the sync runs.
@Composable
internal fun SyncProgressBlock(
    text: String,
    percentage: Int,
    isPulsing: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(
            text = text,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SimTheme.spacing.small),
            color = SimTheme.extendedColors.textSecondary,
            style = SimTheme.typography.bodyMedium,
        )
        SimLinearProgress(
            progress = { percentage / PERCENT },
            modifier = Modifier.padding(horizontal = SimTheme.spacing.small, vertical = SimTheme.spacing.small),
            style = SimLinearProgressStyles.BlueLarge,
            pulse = isPulsing,
        )
    }
}

// Instruction line with an orange underlined link span; the whole line is clickable, without a ripple. 8dp side margins outside
// the touch area, [contentPadding] inside it.
@Composable
internal fun InstructionText(
    text: AnnotatedString,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    color: Color = SimTheme.extendedColors.textSecondary,
    contentPadding: PaddingValues = PaddingValues(bottom = SimTheme.spacing.small),
) {
    Text(
        text = text,
        modifier = modifier
            .padding(horizontal = SimTheme.spacing.small)
            .fillMaxWidth()
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(contentPadding)
            .testTag(tag),
        color = color,
        style = SimTheme.typography.bodyMedium,
    )
}

@Composable
internal fun FooterText(
    text: String,
    modifier: Modifier = Modifier,
    tag: String? = null,
    color: Color = SimTheme.extendedColors.textSecondary,
) {
    Text(
        text = text,
        modifier = modifier
            .padding(horizontal = SimTheme.spacing.small)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        color = color,
        style = SimTheme.typography.bodyMedium,
    )
}

// Section header: orange all-caps text (standalone only).
@Composable
internal fun SectionHeader(
    text: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier
            .padding(bottom = SimTheme.spacing.extraSmall)
            .padding(SimTheme.spacing.extraSmall)
            .testTag(tag),
        color = SimTheme.extendedColors.textAccent,
        style = SimTheme.typography.bodyLarge,
    )
}

// A gap showing the off-white background (standalone only).
@Composable
internal fun SectionDivider(
    tag: String,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(SimTheme.spacing.extraSmall)
            .testTag(tag),
    )
}

private const val PERCENT = 100f

// Spinners of the counter rows and the "logging out" footer
internal val SYNC_SPINNER_SIZE = 20.dp
