package com.simprints.infra.composecommon.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.composecommon.theme.bold

/** `MaterialCardView` with the Simprints theme: white surface, medium (8dp) shape, 1dp elevation. */
@Composable
fun SimCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(
        modifier = modifier,
        shape = SimTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = SimTheme.colors.surface,
            contentColor = SimTheme.colors.onSurface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
        content = content,
    )
}

/** Card title (`Text.Subtitle1.Bold`); wraps without a line limit, as the XML style (no `maxLines`). */
@Composable
fun SimCardTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = SimTheme.typography.titleLarge.bold(),
    )
}
