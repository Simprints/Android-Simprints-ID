package com.simprints.infra.composecommon.components

import android.util.TypedValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.simprints.infra.composecommon.theme.SimTheme
import androidx.appcompat.R as AppCompatR

/** An entry of the top app bar overflow menu. */
@Immutable
data class SimMenuAction(
    val label: String,
    val onClick: () -> Unit,
    val testTag: String? = null,
)

/**
 * `Widget.Simprints.Toolbar` (Material 2 primary toolbar): blue container, white title and icons, optional up
 * navigation and overflow menu. Pads itself for the status bar.
 *
 * Metrics follow the XML `MaterialToolbar` of the dashboard layouts rather than Material 3: the bar is
 * `?android:attr/actionBarSize` tall, read from the theme as those layouts do (56dp; 48dp in landscape; 64dp from sw600dp; under
 * `Theme.Simprints` the AppCompat `?attr/actionBarSize` stays 56dp in landscape, so the platform attribute matters), and the title
 * starts at the toolbar's `contentInsetStart` (16dp) or, with up navigation, `contentInsetStartWithNavigation`
 * (`abc_action_bar_content_inset_with_nav`: 72dp, 80dp from sw600dp).
 *
 * The overflow menu follows the AppCompat overflow of the XML toolbars: the overflow button sits at the bar's end
 * (`Widget.AppCompat.ActionButton.Overflow`: 6dp + 24dp icon + 10dp, toolbar height) and the menu opens over the bar, 4dp in
 * from the button's top and end (`Widget.AppCompat.PopupMenu.Overflow`, `overlapAnchor`), at least 196dp wide
 * (`abc_popup_menu_item_layout`), with 16dp item padding, Subtitle1 text (`textAppearanceLargePopupMenu`) and an 8dp shadow.
 * Back and a touch outside close it. The menu is its own window, so it exposes its entries' tags ([SimMenuAction.testTag]) as
 * resource IDs itself, as the dialogs do.
 *
 * Tag the up button with [navigationIconTestTag] (`<screen>_btn_up`) and the overflow button with [overflowIconTestTag]
 * (`<screen>_btn_menu`); the bar itself is tagged through [modifier].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateUp: (() -> Unit)? = null,
    navigationIconTestTag: String? = null,
    overflowActions: List<SimMenuAction> = emptyList(),
    overflowIconTestTag: String? = null,
) {
    val legacyTitleStart = if (onNavigateUp != null) {
        dimensionResource(AppCompatR.dimen.abc_action_bar_content_inset_with_nav)
    } else {
        LegacyContentInsetStart
    }
    val material3TitleStart = if (onNavigateUp != null) Material3TitleStartWithNavigation else Material3TitleStart
    val barHeight = platformActionBarSize()
    TopAppBar(
        title = {
            Text(
                text = title,
                modifier = Modifier.padding(start = (legacyTitleStart - material3TitleStart).coerceAtLeast(0.dp)),
                style = SimTheme.typography.headlineSmall,
            )
        },
        modifier = modifier,
        expandedHeight = barHeight,
        navigationIcon = {
            if (onNavigateUp != null) {
                IconButton(
                    onClick = onNavigateUp,
                    modifier = if (navigationIconTestTag != null) Modifier.testTag(navigationIconTestTag) else Modifier,
                ) {
                    Icon(
                        painter = painterResource(AppCompatR.drawable.abc_ic_ab_back_material),
                        contentDescription = stringResource(AppCompatR.string.abc_action_bar_up_description),
                    )
                }
            }
        },
        actions = {
            if (overflowActions.isNotEmpty()) {
                OverflowMenu(items = overflowActions, barHeight = barHeight, iconTestTag = overflowIconTestTag)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = SimTheme.colors.primary,
            titleContentColor = SimTheme.colors.onPrimary,
            navigationIconContentColor = SimTheme.colors.onPrimary,
            actionIconContentColor = SimTheme.colors.onPrimary,
        ),
    )
}

/**
 * `?android:attr/actionBarSize` of the current theme, the height of the XML toolbars (`android:layout_height` /
 * `android:minHeight="?android:attr/actionBarSize"`). Falls back to the AppCompat action bar height (same qualifiers) if the theme
 * does not define it in dp.
 */
@Composable
private fun platformActionBarSize(): Dp {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val fallback = dimensionResource(AppCompatR.dimen.abc_action_bar_default_height_material)
    val themeValue = remember(context, configuration) {
        val value = TypedValue()
        val isDp = context.theme.resolveAttribute(android.R.attr.actionBarSize, value, true) &&
            value.type == TypedValue.TYPE_DIMENSION &&
            value.complexUnit == TypedValue.COMPLEX_UNIT_DIP
        if (isDp) TypedValue.complexToFloat(value.data).dp else Dp.Unspecified
    }
    return if (themeValue != Dp.Unspecified) themeValue else fallback
}

// Widget.AppCompat.Toolbar `contentInsetStart`
private val LegacyContentInsetStart = 16.dp

// Where the Material 3 TopAppBar places its title: after the 4dp bar padding and the 48dp navigation icon, plus the title's own
// 4dp padding (56dp), or at its 16dp title inset without navigation. SimLegacyMetricsTest pins the resulting legacy positions.
private val Material3TitleStartWithNavigation = 56.dp
private val Material3TitleStart = 16.dp

// Where the Material 3 TopAppBar ends its actions: 4dp before the bar's end
private val Material3ActionsEndPadding = 4.dp

// AppCompat overflow button: `abc_action_bar_overflow_padding_start_material` 6dp, 24dp icon,
// `abc_action_bar_overflow_padding_end_material` 10dp
private val LegacyOverflowButtonWidth = 40.dp
private val LegacyOverflowIconStart = 6.dp

// AppCompat overflow popup: opens over its anchor, 4dp in from its top and end (`overlapAnchor`, `dropDownHorizontalOffset`);
// items are at least 196dp wide (`abc_popup_menu_item_layout` `minWidth`) with 16dp padding (`listPreferredItemPaddingStart`),
// 8dp above and below the items, 8dp elevation
private val LegacyPopupInset = 4.dp
private val LegacyPopupMinWidth = 196.dp
private val LegacyPopupItemPadding = 16.dp
private val LegacyPopupVerticalPadding = 8.dp
private val LegacyPopupElevation = 8.dp

@Composable
private fun OverflowMenu(
    items: List<SimMenuAction>,
    barHeight: Dp,
    iconTestTag: String?,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val description = stringResource(AppCompatR.string.abc_action_menu_overflow_description)
    Box(
        modifier = Modifier
            // Flush with the bar's end, as the legacy ActionMenuView: cancels the actions' end padding
            .offset(x = Material3ActionsEndPadding)
            .size(width = LegacyOverflowButtonWidth, height = barHeight)
            .then(if (iconTestTag != null) Modifier.testTag(iconTestTag) else Modifier)
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = LegacyOverflowButtonWidth / 2),
                role = Role.Button,
                onClick = { expanded = true },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Icon(
            painter = painterResource(AppCompatR.drawable.abc_ic_menu_overflow_material),
            contentDescription = null,
            modifier = Modifier.padding(start = LegacyOverflowIconStart),
        )
        if (expanded) {
            OverflowPopup(items = items, onDismiss = { expanded = false })
        }
    }
}

@Composable
private fun OverflowPopup(
    items: List<SimMenuAction>,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val positionProvider = remember(density) { LegacyOverflowPositionProvider(density) }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = SimTheme.shapes.extraSmall,
            color = SimTheme.colors.surface,
            contentColor = SimTheme.colors.onSurface,
            shadowElevation = LegacyPopupElevation,
        ) {
            Column(
                modifier = Modifier
                    // The popup is its own window: expose the entries' tags as resource IDs here (Appium)
                    .semantics { testTagsAsResourceId = true }
                    .width(IntrinsicSize.Max)
                    .widthIn(min = LegacyPopupMinWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = LegacyPopupVerticalPadding),
            ) {
                items.forEach { item ->
                    DropdownMenuItem(
                        // `textAppearanceLargePopupMenu` = `?attr/textAppearanceSubtitle1` in Theme.MaterialComponents
                        text = { Text(item.label, style = SimTheme.typography.titleLarge) },
                        onClick = {
                            onDismiss()
                            item.onClick()
                        },
                        modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier,
                        contentPadding = PaddingValues(horizontal = LegacyPopupItemPadding),
                    )
                }
            }
        }
    }
}

/** Places the popup over its anchor, [LegacyPopupInset] in from the anchor's top and end, kept inside the window. */
private class LegacyOverflowPositionProvider(
    private val density: Density,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val inset = with(density) { LegacyPopupInset.roundToPx() }
        val x = if (layoutDirection == LayoutDirection.Ltr) {
            anchorBounds.right - inset - popupContentSize.width
        } else {
            anchorBounds.left + inset
        }
        val y = anchorBounds.top + inset
        return IntOffset(
            x = x.coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width)),
            y = y.coerceIn(0, maxOf(0, windowSize.height - popupContentSize.height)),
        )
    }
}
