package com.simprints.feature.dashboard.settings.syncinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.simprints.feature.dashboard.R
import com.simprints.infra.composecommon.components.SimButton
import com.simprints.infra.composecommon.text.annotatedStringResource
import com.simprints.infra.composecommon.theme.SimTheme
import kotlin.math.min
import com.simprints.infra.resources.R as IDR

@Composable
internal fun ModulesSection(
    modules: SyncInfoSectionModules,
    isHeaderVisible: Boolean,
    isListVisible: Boolean,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    onSelectModules: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SimTheme.colors.surface)
            .padding(SimTheme.spacing.small)
            .testTag(SyncInfoTags.MODULE_SECTION),
    ) {
        if (isHeaderVisible) {
            SectionHeader(text = stringResource(IDR.string.sync_info_section_module_selection), tag = SyncInfoTags.MODULES_HEADER)
        }
        if (isListVisible) {
            ModuleList(modules = modules)
        }
        InstructionText(
            text = annotatedStringResource(IDR.string.sync_info_instruction_modules),
            onClick = { onPopupChange(SyncInfoPopup.ModulesInfo) },
            tag = SyncInfoTags.MODULES_INSTRUCTION,
            contentPadding = PaddingValues(top = SimTheme.spacing.small),
        )
        SimButton(
            text = stringResource(IDR.string.sync_info_button_select_modules),
            onClick = onSelectModules,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SimTheme.spacing.extraSmall)
                .padding(top = SimTheme.spacing.small)
                .testTag(SyncInfoTags.SELECT_MODULES_BUTTON),
        )
    }
}

// Row 0 is the total, followed by one row per module, while any module is selected. Shows at most five rows, then scrolls. Keys
// include the position because module names are not guaranteed to be unique.
@Composable
private fun ModuleList(
    modules: SyncInfoSectionModules,
    modifier: Modifier = Modifier,
) {
    val moduleCounts = modules.moduleCounts
    val rowCount = if (moduleCounts.isEmpty()) 0 else moduleCounts.size + 1
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .height(MODULE_ITEM_HEIGHT * min(rowCount, MAX_VISIBLE_MODULES))
            .testTag(SyncInfoTags.MODULE_LIST),
    ) {
        if (moduleCounts.isNotEmpty()) {
            item(key = moduleRowKey(index = 0, name = ""), contentType = MODULE_ROW_CONTENT_TYPE) {
                ModuleCountRow(
                    label = stringResource(IDR.string.sync_info_total_records),
                    count = modules.totalCount,
                    isTotal = true,
                    modifier = Modifier.testTag(SyncInfoTags.moduleItem(0)),
                )
            }
        }
        itemsIndexed(
            items = moduleCounts,
            key = { index, module -> moduleRowKey(index = index + 1, name = module.name) },
            contentType = { _, _ -> MODULE_ROW_CONTENT_TYPE },
        ) { index, module ->
            ModuleCountRow(
                label = module.name,
                count = module.count,
                isTotal = false,
                modifier = Modifier.testTag(SyncInfoTags.moduleItem(index + 1)),
            )
        }
    }
}

private fun moduleRowKey(
    index: Int,
    name: String,
) = "$index:$name"

// The total row uses the globe icon and primary text colour. Every row's icon has the generic "Item" content description, kept from
// the previous implementation.
@Composable
private fun ModuleCountRow(
    label: String,
    count: Int,
    isTotal: Boolean,
    modifier: Modifier = Modifier,
) {
    SyncRow(
        iconRes = if (isTotal) R.drawable.ic_global else R.drawable.ic_module,
        label = label,
        modifier = modifier,
    ) {
        CounterValue(
            value = count.toString(),
            color = if (isTotal) SimTheme.extendedColors.textPrimary else SimTheme.extendedColors.textSecondary,
        )
    }
}

private const val MODULE_ROW_CONTENT_TYPE = "module"
private const val MAX_VISIBLE_MODULES = 5

private val MODULE_ITEM_HEIGHT = 48.dp
