package com.simprints.infra.composecommon.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.theme.SimTheme

/** Every shared component in its main variants. Rendered by the preview and by the component screenshot test. */
@Composable
internal fun ComponentGallery(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(SimTheme.colors.background)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(SimTheme.spacing.small),
    ) {
        SimTopAppBar(
            title = "Top app bar",
            onNavigateUp = {},
            overflowActions = listOf(SimMenuAction("Settings", {})),
        )
        Column(
            modifier = Modifier.padding(horizontal = SimTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(SimTheme.spacing.small),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(SimTheme.spacing.small)) {
                SimButton("Default", {})
                SimButton("Blue", {}, style = SimButtonStyles.Blue)
                SimButton("Off", {}, enabled = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(SimTheme.spacing.small)) {
                SimButton("Red", {}, style = SimButtonStyles.Red)
                SimButton("Green", {}, style = SimButtonStyles.Green)
                SimButton("White", {}, style = SimButtonStyles.White)
            }
            Row {
                SimTextButton("Text", {})
                SimTextButton("Grey", {}, style = SimTextButtonStyles.Grey)
                SimTextButton("Blue", {}, style = SimTextButtonStyles.Blue)
                SimTextButton("Red", {}, style = SimTextButtonStyles.Red)
            }
            SimCard {
                Column(Modifier.padding(SimTheme.spacing.medium)) {
                    SimCardTitle("Card title")
                    Text("Card body", style = SimTheme.typography.bodyMedium, color = SimTheme.extendedColors.textSecondary)
                }
            }
            SimLinearProgress(progress = { 0.6f })
            SimLinearProgress(progress = { 0.4f }, style = SimLinearProgressStyles.BlueLarge)
            SimCircularProgress()
        }
        SimPreferenceCategory("Category")
        SimPreferenceItem(title = "Preference", summary = "Summary", onClick = {})
        SimSwitchPreference(title = "Switch preference", checked = true, onCheckedChange = {})
        SimSwitchPreference(title = "Disabled switch", checked = false, onCheckedChange = {}, enabled = false)
    }
}

@SimWindowSizePreviews
@Composable
private fun ComponentGalleryPreview() {
    SimComposeRoot { ComponentGallery() }
}
