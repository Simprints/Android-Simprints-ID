package com.simprints.infra.composecommon.components

import android.content.Context
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import androidx.appcompat.widget.AppCompatTextView
import androidx.appcompat.widget.SwitchCompat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

/*
 * AndroidX Preference 1.2 (`preference_material`, `preference_category_material`, `image_frame`, `preference_widget_switch_compat`,
 * the `*.Material` preference styles of `PreferenceThemeOverlay`) under Theme.Simprints:
 * - row: at least `?android:attr/listPreferredItemHeightSmall` (48dp) tall, `?android:attr/listPreferredItemPaddingStart` / `End`
 *   (16dp, 24dp from sw600dp), the 56dp icon frame (reserved from sw360dp, `config_materialPreferenceIconSpaceReserved`),
 *   the texts with 16dp above and below, the widget frame with 16dp start padding;
 * - title `?android:attr/textAppearanceListItem` (16sp, no letter spacing) in `simprints_text_black` (Muli through
 *   `Widget.Simprints.TextView`), on as many lines as needed (`singleLineTitle=false`), one line for a switch row;
 * - summary `?android:attr/textAppearanceSmall` (14sp, no letter spacing) in `?android:attr/textColorSecondary`
 *   (`abc_secondary_text_material_light`, 54% black), at most 10 lines;
 * - category: 16dp top margin, the title (`TextAppearance.AppCompat.Body2` size, 14sp, no letter spacing, in
 *   `preferenceCategoryTitleTextColor` = `simprints_text_orange`) with 8dp above and below; an accessibility heading;
 * - divider between a preference and the next category (`allowDividerBelow` / `allowDividerAbove`): `preference_list_divider_material`,
 *   1dp of 12% `colorForeground`, drawn over the top of the category without taking space.
 */
private val DefaultHorizontalPadding = 16.dp
private val IconFrameWidth = 56.dp
private val PreferenceMinHeight = 48.dp
private val PreferenceTextVerticalPadding = 16.dp
private val CategoryTopMargin = 16.dp
private val CategoryTextVerticalPadding = 8.dp
private val DividerThickness = 1.dp
private val WidgetFramePaddingStart = 16.dp
private const val SUMMARY_MAX_LINES = 10
private const val DISABLED_ALPHA = 0.38f

// `abc_secondary_text_material_light`: the `?android:attr/textColorSecondary` of the legacy summary
private const val SUMMARY_ALPHA = 0.54f

// `config_materialPreferenceIconSpaceReserved` is `true` from `values-sw360dp-v13`
private const val ICON_SPACE_RESERVED_MIN_SMALLEST_WIDTH_DP = 360

object SimPreferenceDefaults {
    /**
     * The rows' and categories' start and end padding: `?android:attr/listPreferredItemPaddingStart` / `End` of the theme, as the
     * AndroidX layouts read them (16dp on phones, 24dp from sw600dp); 16dp if the theme does not define them in dp.
     */
    val horizontalPadding: PaddingValues
        @Composable
        get() {
            val context = LocalContext.current
            val configuration = LocalConfiguration.current
            return remember(context, configuration) {
                PaddingValues(
                    start = context.themeDp(android.R.attr.listPreferredItemPaddingStart) ?: DefaultHorizontalPadding,
                    end = context.themeDp(android.R.attr.listPreferredItemPaddingEnd) ?: DefaultHorizontalPadding,
                )
            }
        }

    /**
     * AndroidX Preference reserves the 56dp icon frame of every row and category on screens at least 360dp wide in their smallest
     * dimension (`config_materialPreferenceIconSpaceReserved`), so the texts start 72dp in there and 16dp in on smaller screens.
     */
    val iconSpaceReserved: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalConfiguration.current.smallestScreenWidthDp >= ICON_SPACE_RESERVED_MIN_SMALLEST_WIDTH_DP
}

/**
 * Compose replacements for the AndroidX Preference widgets used by settings screens (there is no AndroidX Compose equivalent), with the
 * legacy `PreferenceFragmentCompat` metrics (see above). The screen owns the values and persists them through its ViewModel; these are
 * pure UI.
 *
 * [dividerAbove]: the 1dp list divider AndroidX draws between a preference and the category that follows it; pass `true` for every
 * category except the first one.
 */
@Composable
fun SimPreferenceCategory(
    title: String,
    modifier: Modifier = Modifier,
    dividerAbove: Boolean = false,
) {
    val iconSpaceReserved = SimPreferenceDefaults.iconSpaceReserved
    val dividerColor = SimTheme.colors.outline
    val horizontalPadding = SimPreferenceDefaults.horizontalPadding
    Text(
        text = title,
        modifier = modifier
            // `PreferenceCategory` marks its row as an accessibility heading
            .semantics { heading() }
            .fillMaxWidth()
            .drawBehind {
                if (dividerAbove) {
                    // Whole pixels, as the divider drawable's intrinsic height
                    val thickness = DividerThickness.roundToPx().toFloat()
                    drawRect(dividerColor, topLeft = Offset.Zero, size = Size(size.width, thickness))
                }
            }.padding(top = CategoryTopMargin)
            .padding(horizontalPadding)
            .padding(
                start = if (iconSpaceReserved) IconFrameWidth else 0.dp,
                top = CategoryTextVerticalPadding,
                bottom = CategoryTextVerticalPadding,
            ),
        style = PreferenceCategoryTextStyle,
        color = SimTheme.extendedColors.textAccent,
    )
}

/** A clickable preference row: title, optional summary and trailing content (the widget frame). */
@Composable
fun SimPreferenceItem(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    PreferenceRow(
        // Without a click the row is still read as one item: title and summary together
        modifier = if (onClick != null) {
            modifier.clickable(enabled = enabled, onClick = onClick)
        } else {
            modifier.semantics(mergeDescendants = true) {}
        },
        title = title,
        isTitleSingleLine = false,
        summary = summary,
        enabled = enabled,
        trailing = trailing,
    )
}

/**
 * `SwitchPreferenceCompat`: the whole row toggles the switch. The switch is the legacy AppCompat `SwitchCompat` the row showed
 * (`preference_widget_switch_compat` under Theme.Simprints: 48dp box, thumb and track drawables and tints, the thumb animation), drawn
 * only: the row handles clicks, focus and accessibility (one toggleable node), as the legacy row whose switch is neither clickable nor
 * focusable.
 */
@Composable
fun SimSwitchPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    PreferenceRow(
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        title = title,
        // `Preference.SwitchPreferenceCompat.Material` does not set `singleLineTitle`: the layout's single line title
        isTitleSingleLine = true,
        summary = summary,
        enabled = enabled,
        trailing = { LegacySwitch(checked = checked, enabled = enabled) },
    )
}

// The legacy `SwitchCompat` (`?attr/switchStyle` of Theme.Simprints, `Widget.MaterialComponents.CompoundButton.Switch`), as
// `preference_widget_switch_compat` inflates it: not clickable, not focusable, no background. A View, so the thumb, the track, their
// tints and the toggle animation are the legacy ones by construction; it takes no input and has no semantics of its own.
@Composable
private fun LegacySwitch(
    checked: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        factory = { context ->
            val themed = ContextThemeWrapper(context, IDR.style.Theme_Simprints)
            // AppCompat tints its switch drawables only once its drawable manager is set up, which an AppCompat activity (the
            // dashboard's) has done, and an AppCompat text view does too: so a preview or a test host that is not an AppCompat activity
            // draws the same tinted thumb and track
            AppCompatTextView(themed)
            SwitchCompat(themed).apply {
                isClickable = false
                isFocusable = false
                background = null
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                // The first value is shown without the toggle animation, as a bound preference row
                isChecked = checked
            }
        },
        modifier = modifier.clearAndSetSemantics { },
        update = { switch ->
            switch.isEnabled = enabled
            switch.isChecked = checked
        },
    )
}

@Composable
private fun PreferenceRow(
    title: String,
    isTitleSingleLine: Boolean,
    summary: String?,
    enabled: Boolean,
    trailing: @Composable (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PreferenceMinHeight)
            .padding(SimPreferenceDefaults.horizontalPadding)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The reserved, empty icon frame
        if (SimPreferenceDefaults.iconSpaceReserved) {
            Box(modifier = Modifier.width(IconFrameWidth))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = PreferenceTextVerticalPadding),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                style = PreferenceTitleTextStyle,
                color = SimTheme.extendedColors.textPrimary,
                maxLines = if (isTitleSingleLine) 1 else Int.MAX_VALUE,
                overflow = if (isTitleSingleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = PreferenceSummaryTextStyle,
                    color = SimTheme.colors.onSurface.copy(alpha = SUMMARY_ALPHA),
                    // `android:maxLines="10"` without `ellipsize`: clipped
                    maxLines = SUMMARY_MAX_LINES,
                    overflow = TextOverflow.Clip,
                )
            }
        }
        if (trailing != null) {
            // `widget_frame`: 16dp start padding (not themed)
            Box(modifier = Modifier.padding(start = WidgetFramePaddingStart)) { trailing() }
        }
    }
}

// The platform list item text appearances keep Muli (`Widget.Simprints.TextView`) at their own sizes, without letter spacing
private val PreferenceTitleTextStyle
    @Composable @ReadOnlyComposable
    get() = SimTheme.typography.bodyLarge.copy(letterSpacing = 0.sp)

private val PreferenceSummaryTextStyle
    @Composable @ReadOnlyComposable
    get() = SimTheme.typography.bodyMedium.copy(letterSpacing = 0.sp)

private val PreferenceCategoryTextStyle
    @Composable @ReadOnlyComposable
    get() = SimTheme.typography.bodyMedium.copy(letterSpacing = 0.sp)

// A dimension attribute of the context's theme in dp, or null when the theme does not define it in dp
private fun Context.themeDp(attr: Int): Dp? {
    val value = TypedValue()
    val isDp = theme.resolveAttribute(attr, value, true) &&
        value.type == TypedValue.TYPE_DIMENSION &&
        value.complexUnit == TypedValue.COMPLEX_UNIT_DIP
    return if (isDp) TypedValue.complexToFloat(value.data).dp else null
}
