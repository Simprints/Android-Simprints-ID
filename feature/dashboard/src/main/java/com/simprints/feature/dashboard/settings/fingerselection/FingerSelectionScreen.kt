package com.simprints.feature.dashboard.settings.fingerselection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.DashboardScaffold
import com.simprints.feature.dashboard.compose.contentWidth
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.composecommon.theme.bold
import com.simprints.infra.resources.R as IDR

/** Test tags of the finger selection screen; exposed as resource IDs for Appium. */
internal object FingerSelectionTags : TestTagScope("finger_selection") {
    val TOOLBAR = label("toolbar")
    val UP_BUTTON = button("up")

    // The fixed header row above the list ("Finger" / "Quantity")
    val FINGER_HEADER = label("finger_header")
    val QUANTITY_HEADER = label("quantity_header")

    // The list below the header row
    val CONTENT = label("content")

    // An SDK's header in the list (`finger_selection_item_<sdk>`)
    fun sdkHeader(sdkName: String) = item(sdkName)

    // A finger row of an SDK's section, one merged node with the name and the count (`finger_selection_item_<sdk>_<finger>`)
    fun fingerItem(
        sdkName: String,
        finger: TemplateIdentifier,
    ) = item("${sdkName}_${finger.name}")
}

/**
 * Finger selection route, the content of the `FingerSelectionKey` entry.
 *
 * `Load` is sent each time the screen enters composition (on entry, after a rotation and after process death), not on a return
 * from the background. The ViewModel has no effects; they are observed so that it keeps one collector.
 */
@Composable
internal fun FingerSelectionScreen(
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FingerSelectionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // FingerSelectionUiEffect has no subtypes: nothing to map.
    ObserveEffects(viewModel.uiEffect) { }
    val load by rememberUpdatedState { viewModel.onAction(FingerSelectionUiAction.Load) }
    LaunchedEffect(Unit) { load() }

    FingerSelectionScreenContent(
        state = state,
        layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
        onNavigateUp = onNavigateUp,
        modifier = modifier,
    )
}

/**
 * The finger selection screen for [state]: a fixed "Finger" / "Quantity" header row, then per SDK its name and a row per finger with
 * its count. Before loading and with no sections only the header row shows; a section without fingers still shows its SDK name.
 *
 * The list takes the side and bottom insets as content padding, so the last row scrolls above the navigation bar, and scrolls
 * across the whole width even when [layout] narrows the rows.
 */
@Composable
internal fun FingerSelectionScreenContent(
    state: FingerSelectionUiState,
    layout: ContentWidthLayout,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DashboardScaffold(
        title = stringResource(IDR.string.dashboard_select_fingers_title),
        toolbarTag = FingerSelectionTags.TOOLBAR,
        upTag = FingerSelectionTags.UP_BUTTON,
        onNavigateUp = onNavigateUp,
        containerColor = SimTheme.colors.background,
        modifier = modifier,
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val start = innerPadding.calculateStartPadding(layoutDirection)
        val end = innerPadding.calculateEndPadding(layoutDirection)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding)
                .padding(top = innerPadding.calculateTopPadding()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .padding(start = start, end = end)
                    .contentWidth(layout),
            ) {
                FingerSelectionHeaderRow()
                HorizontalDivider(color = SimTheme.extendedColors.dividerStrong)
            }
            // 8dp gap between the divider and the list
            Spacer(modifier = Modifier.height(SimTheme.spacing.small))
            FingerSelectionList(
                sections = state.sections.orEmpty(),
                contentPadding = PaddingValues(start = start, end = end, bottom = innerPadding.calculateBottomPadding()),
                layout = layout,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag(FingerSelectionTags.CONTENT),
            )
        }
    }
}

// Width proportions of the finger name and quantity columns
private const val FINGER_NAME_WEIGHT = 0.7f
private const val QUANTITY_WEIGHT = 0.3f

@Composable
private fun FingerSelectionHeaderRow(modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(IDR.string.dashboard_select_fingers_finger_label),
            style = SimTheme.typography.titleLarge,
            color = SimTheme.extendedColors.textSecondary,
            modifier = Modifier
                .weight(FINGER_NAME_WEIGHT)
                .testTag(FingerSelectionTags.FINGER_HEADER)
                .padding(SimTheme.spacing.medium),
        )
        Text(
            text = stringResource(IDR.string.dashboard_select_fingers_quantity_label),
            style = SimTheme.typography.titleLarge,
            color = SimTheme.extendedColors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(QUANTITY_WEIGHT)
                .testTag(FingerSelectionTags.QUANTITY_HEADER)
                .padding(SimTheme.spacing.medium),
        )
    }
}

// Per section the SDK header, then its finger rows. Keys are unique per section (the ViewModel groups the fingers of a section),
// and the section index keeps them unique across sections (duplicate keys crash a lazy list).
@Composable
private fun FingerSelectionList(
    sections: List<FingerSelectionSection>,
    contentPadding: PaddingValues,
    layout: ContentWidthLayout,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        sections.forEachIndexed { index, section ->
            item(key = "header_${index}_${section.sdkName}", contentType = "header") {
                SdkHeader(sdkName = section.sdkName, modifier = Modifier.contentWidth(layout))
            }
            section.items.forEach { fingerItem ->
                item(key = "${index}_${section.sdkName}_${fingerItem.finger.name}", contentType = "finger") {
                    FingerRow(
                        item = fingerItem,
                        modifier = Modifier
                            .contentWidth(layout)
                            .testTag(FingerSelectionTags.fingerItem(section.sdkName, fingerItem.finger)),
                    )
                }
            }
        }
    }
}

@Composable
private fun SdkHeader(
    sdkName: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = sdkName,
        style = SimTheme.typography.headlineSmall.bold(),
        color = SimTheme.extendedColors.textPrimary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .testTag(FingerSelectionTags.sdkHeader(sdkName))
            .padding(SimTheme.spacing.medium),
    )
}

// One merged accessibility node with the name and the count
@Composable
private fun FingerRow(
    item: FingerSelectionItem,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(item.finger.nameRes()),
            style = SimTheme.typography.bodyLarge,
            color = SimTheme.extendedColors.textPrimary,
            modifier = Modifier
                .weight(FINGER_NAME_WEIGHT)
                .padding(SimTheme.spacing.medium),
        )
        Text(
            text = item.quantity.toString(),
            style = SimTheme.typography.bodyLarge,
            color = SimTheme.extendedColors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(QUANTITY_WEIGHT)
                .padding(SimTheme.spacing.medium),
        )
    }
}

// Previews: two SDKs and empty, each at every window size.

@SimWindowSizePreviews
@Composable
private fun FingerSelectionScreenPreview(
    @PreviewParameter(FingerSelectionPreviewStates::class) state: FingerSelectionUiState,
) {
    SimComposeRoot {
        FingerSelectionScreenContent(
            state = state,
            layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
            onNavigateUp = {},
        )
    }
}

private class FingerSelectionPreviewStates : PreviewParameterProvider<FingerSelectionUiState> {
    override val values = sequenceOf(
        FingerSelectionUiState(
            sections = listOf(
                FingerSelectionSection(
                    sdkName = "SimMatcher",
                    items = listOf(
                        FingerSelectionItem(TemplateIdentifier.LEFT_THUMB, 1),
                        FingerSelectionItem(TemplateIdentifier.RIGHT_THUMB, 1),
                        FingerSelectionItem(TemplateIdentifier.LEFT_INDEX_FINGER, 2),
                    ),
                ),
                FingerSelectionSection(
                    sdkName = "NEC",
                    items = listOf(FingerSelectionItem(TemplateIdentifier.RIGHT_INDEX_FINGER, 1)),
                ),
            ),
        ),
        FingerSelectionUiState(sections = emptyList()),
    )
}
