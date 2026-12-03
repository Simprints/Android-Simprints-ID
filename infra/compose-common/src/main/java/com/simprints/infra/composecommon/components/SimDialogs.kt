package com.simprints.infra.composecommon.components

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.simprints.infra.composecommon.theme.SimTheme
import androidx.compose.material3.R as Material3R

/**
 * State-driven alert dialog: show it only while the `UiState` says so and report dismissal as an action.
 * Orange all-caps text buttons, negative ([dismissText]) before positive ([confirmText]).
 *
 * It renders the `MaterialAlertDialogBuilder` dialog, with the Material Components box:
 * - window: at least `windowMinWidthMinor` / `windowMinWidthMajor` of the screen width (AppCompat `abc_dialog_min_width_*`: 95% in
 *   portrait and 65% in landscape; 80% / 55% on large and 72% / 45% on xlarge screens) and at most the screen, with the dialog
 *   background inset 24dp at the sides and 80dp above and below when the screen is at least 480dp tall, 10dp otherwise
 *   (`mtrl_alert_dialog_background_inset_*`), so the card is the window minus the insets (325dp on a 393dp phone);
 * - card: medium shape, surface colour; title 24dp from the sides and 18dp from the top (`abc_dialog_padding_top_material`), then
 *   8dp (`abc_dialog_title_divider_material`); the message 24dp from the sides in a scrolling panel at least 48dp tall, 18dp below
 *   the top when there is no title (`textSpacerNoTitle`); the buttons at the end of a bar with 8dp side and 2dp top and bottom
 *   padding (`mtrl_alert_dialog_actions`);
 * - window dim 0.32 (`ThemeOverlay.MaterialComponents.MaterialAlertDialog` `android:backgroundDimAmount`): an attribute of the
 *   dialog's own window, set once for that window here (`DialogWindowProvider`; the one exception to the `compose-theme.md` window
 *   rule), never the Activity window;
 * - the maximum card size comes from the dialog window (system bars excluded), as the legacy window's;
 * - the pane title (accessibility) is the title, or the generic "Dialog" without one, as the legacy `Window.setTitle`;
 * - title `MaterialAlertDialog.MaterialComponents.Title.Text`: Subtitle1 (16sp) on one line in high emphasis
 *   (`material_on_surface_emphasis_high_type`, 87% of `colorOnSurface`); a title that does not fit switches to 18sp on up to two lines,
 *   as AppCompat's `DialogTitle`;
 * - message `MaterialAlertDialog.MaterialComponents.Body.Text`: Body2 (14sp) in medium emphasis (60% of `colorOnSurface`);
 * - buttons `Widget.Simprints.AlertDialog.Button` (`Widget.Simprints.Button.TextButton`, 88dp minimum width, the [SimTextButton] default).
 *
 * A dialog has its own window and semantics root, so it exposes test tags as resource IDs itself (the screen's `simComposeView` setting does not reach it).
 * Tag the dialog with [modifier] and its buttons with [confirmTestTag] / [dismissTestTag], using the screen's `TestTagScope`.
 */
@Composable
fun SimAlertDialog(
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    dismissText: String? = null,
    onDismiss: () -> Unit = onDismissRequest,
    confirmTestTag: String? = null,
    dismissTestTag: String? = null,
) {
    MaterialDialogWindow(onDismissRequest = onDismissRequest) { window ->
        MaterialDialogCard(
            title = title,
            modifier = modifier
                .widthIn(min = window.minCardWidth, max = window.maxCardWidth)
                .heightIn(max = window.maxCardHeight)
                .width(IntrinsicSize.Max),
        ) {
            if (title != null) {
                MaterialDialogTitle(title = title)
                Spacer(modifier = Modifier.height(MaterialDialogTitleDivider))
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = MaterialDialogContentMinHeight)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (title == null) Spacer(modifier = Modifier.height(MaterialDialogPaddingTop))
                Text(
                    text = message,
                    style = SimTheme.typography.bodyMedium,
                    color = SimTheme.colors.onSurface.emphasis(MATERIAL_EMPHASIS_MEDIUM),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MaterialDialogPaddingHorizontal),
                )
            }
            MaterialDialogButtonBar {
                if (dismissText != null) {
                    SimTextButton(text = dismissText, onClick = onDismiss, modifier = Modifier.optionalTestTag(dismissTestTag))
                }
                SimTextButton(text = confirmText, onClick = onConfirm, modifier = Modifier.optionalTestTag(confirmTestTag))
            }
        }
    }
}

/**
 * The window of a Material Components dialog (`MaterialAlertDialogBuilder`), shared by [SimAlertDialog] and [SimSingleChoiceDialog]:
 * a dialog window without the platform width, whose dim (0.32) is set once on that window, and the card size limits of
 * [materialDialogWindow] from that window's own size (system bars excluded, as the legacy window's).
 */
@Composable
private fun MaterialDialogWindow(
    onDismissRequest: () -> Unit,
    content: @Composable (MaterialDialogWindow) -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // The dim is an attribute of this dialog's own window (MDC `backgroundDimAmount`), set once for that window
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow) {
            dialogWindow?.setDimAmount(MATERIAL_DIALOG_DIM_AMOUNT)
            onDispose { }
        }
        val configuration = LocalConfiguration.current
        // The dialog window's own size: it excludes the system bars (decorFitsSystemWindows), as the legacy dialog window does,
        // where the configuration's screen size includes them from API 35
        BoxWithConstraints {
            content(materialDialogWindow(configuration, windowWidth = maxWidth, windowHeight = maxHeight))
        }
    }
}

// The dialog card (`parentPanel` on the inset background): medium shape, surface colour, test tags exposed as resource IDs (own window)
// and, as the legacy `AlertController.setTitle` (`Window.setTitle`), the pane announced by its title, or as a dialog without one.
@Composable
private fun MaterialDialogCard(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val paneTitle = title ?: stringResource(Material3R.string.m3c_dialog)
    Surface(
        modifier = modifier
            .exposeTestTags()
            .semantics { this.paneTitle = paneTitle },
        shape = SimTheme.shapes.medium,
        color = SimTheme.colors.surface,
    ) {
        Column(content = content)
    }
}

// `mtrl_alert_dialog_actions`: the buttons at the end of a bar with 8dp side and 2dp top and bottom padding (mirrored in RTL)
@Composable
private fun MaterialDialogButtonBar(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = MaterialDialogButtonBarPaddingHorizontal,
                vertical = MaterialDialogButtonBarPaddingVertical,
            ),
        horizontalArrangement = Arrangement.End,
        content = content,
    )
}

// AppCompat `DialogTitle`: one line; a title that does not fit takes `?android:textAppearanceMedium` (18sp) and up to two lines.
@Composable
private fun MaterialDialogTitle(title: String) {
    val style = SimTheme.typography.titleLarge
    var isLong by remember(title) { mutableStateOf(false) }
    Text(
        text = title,
        style = if (isLong) style.copy(fontSize = MaterialDialogLongTitleSize) else style,
        color = SimTheme.colors.onSurface.emphasis(MATERIAL_EMPHASIS_HIGH),
        maxLines = if (isLong) MATERIAL_DIALOG_LONG_TITLE_MAX_LINES else 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!isLong && it.hasVisualOverflow) isLong = true },
        modifier = Modifier.padding(
            start = MaterialDialogPaddingHorizontal,
            top = MaterialDialogPaddingTop,
            end = MaterialDialogPaddingHorizontal,
        ),
    )
}

/**
 * The card size limits of the Material Components dialog window: the minimum width from the screen (`windowMinWidthMinor/Major`
 * are fractions of the display width), the maximum size from the dialog window ([windowWidth], [windowHeight]: the space the dialog
 * window gets, without the system bars) minus the background insets, whose size depends on the screen height (`values-h480dp`).
 */
internal class MaterialDialogWindow(
    val minCardWidth: Dp,
    val maxCardWidth: Dp,
    val maxCardHeight: Dp,
)

internal fun materialDialogWindow(
    configuration: Configuration,
    windowWidth: Dp,
    windowHeight: Dp,
): MaterialDialogWindow {
    val screenWidth = configuration.screenWidthDp.dp
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val minWidthFraction = when (configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) {
        Configuration.SCREENLAYOUT_SIZE_XLARGE -> if (isPortrait) 0.72f else 0.45f
        Configuration.SCREENLAYOUT_SIZE_LARGE -> if (isPortrait) 0.80f else 0.55f
        else -> if (isPortrait) 0.95f else 0.65f
    }
    val tall = configuration.screenHeightDp >= MATERIAL_DIALOG_TALL_SCREEN_HEIGHT_DP
    val insetHorizontal = if (tall) 24.dp else 10.dp
    val insetVertical = if (tall) 80.dp else 10.dp
    val maxCardWidth = (windowWidth - insetHorizontal * 2).coerceAtLeast(0.dp)
    return MaterialDialogWindow(
        minCardWidth = (screenWidth * minWidthFraction - insetHorizontal * 2).coerceIn(0.dp, maxCardWidth),
        maxCardWidth = maxCardWidth,
        maxCardHeight = (windowHeight - insetVertical * 2).coerceAtLeast(0.dp),
    )
}

// MDC emphasis alphas (`material_emphasis_high_type`, `material_emphasis_medium`), applied over `colorOnSurface`
private const val MATERIAL_EMPHASIS_HIGH = 0.87f
private const val MATERIAL_EMPHASIS_MEDIUM = 0.6f

private fun Color.emphasis(alpha: Float): Color = copy(alpha = this.alpha * alpha)

// `ThemeOverlay.MaterialComponents.MaterialAlertDialog` `android:backgroundDimAmount`
internal const val MATERIAL_DIALOG_DIM_AMOUNT = 0.32f

// `values-h480dp` `mtrl_alert_dialog_background_inset_*`
private const val MATERIAL_DIALOG_TALL_SCREEN_HEIGHT_DP = 480

// `abc_dialog_padding_top_material`, `title_template` / message side padding, `abc_dialog_title_divider_material`,
// `mtrl_alert_dialog` content panel `android:minHeight`, `mtrl_alert_dialog_actions` padding
private val MaterialDialogPaddingTop = 18.dp
private val MaterialDialogPaddingHorizontal = 24.dp
private val MaterialDialogTitleDivider = 8.dp
private val MaterialDialogContentMinHeight = 48.dp
private val MaterialDialogButtonBarPaddingHorizontal = 8.dp
private val MaterialDialogButtonBarPaddingVertical = 2.dp

// `abc_dialog_list_padding_top_no_title`, `abc_dialog_list_padding_bottom_no_buttons` (`RecycleListView`)
private val MaterialDialogListPaddingNoTitle = 8.dp
private val MaterialDialogListPaddingNoButtons = 8.dp

// `mtrl_alert_select_dialog_singlechoice`: `?attr/listPreferredItemHeightSmall`, `abc_select_dialog_padding_start_material`,
// `android:drawablePadding`
private val SingleChoiceOptionMinHeight = 48.dp
private val SingleChoiceOptionPaddingStart = 20.dp
private val SingleChoiceOptionDrawablePadding = 20.dp

// `btn_radio_on_mtrl` geometry and `colorControlNormal` (`?android:attr/textColorSecondary`, 54% black)
private val LegacyRadioSize = 32.dp
private val LegacyRadioRingRadius = 9.dp
private val LegacyRadioRingStroke = 2.dp
private val LegacyRadioDotRadius = 5.dp
private const val CONTROL_NORMAL_ALPHA = 0.54f

// AppCompat `DialogTitle` for a title that does not fit on one line: `?android:textAppearanceMedium` size, two lines
private val MaterialDialogLongTitleSize = 18.sp
private const val MATERIAL_DIALOG_LONG_TITLE_MAX_LINES = 2

/**
 * Single-choice list dialog (`MaterialAlertDialogBuilder.setSingleChoiceItems`); selecting an option reports it immediately.
 * [title] and [dismissText] are optional, matching dialogs built without them. Exposes test tags as resource IDs like
 * [SimAlertDialog]; [optionTestTag] tags each option row by index, [dismissTestTag] the dismiss button.
 *
 * The Material Components dialog under Theme.Simprints, as [SimAlertDialog] (same window, insets, dim 0.32, title and
 * button bar, pane title), with the `select_dialog_singlechoice` list:
 * - the card is as wide as the window allows (the list fills the width it is given): the window minus the 24dp side insets;
 * - the list (`RecycleListView`, `clipToPadding="false"`) has 8dp above its options without a title and 8dp below them without
 *   buttons, and scrolls inside the card, whose height is at most the window's minus the 80dp insets; a list that scrolls starts with
 *   the selected option at its very top, as `ListView.setSelection` (no scroll bar: as the accepted PG-5 lists);
 * - each option (`mtrl_alert_select_dialog_singlechoice`) is at least 48dp tall: the radio button (32dp `listChoiceIndicatorSingle`:
 *   a 2dp ring of radius 9dp and a 5dp dot, orange `colorControlActivated` when selected, 54% black `colorControlNormal` otherwise)
 *   20dp from the start, the text 20dp after it and 24dp from the end, in Body1 at 60% of `colorOnSurface`, on as many lines as it
 *   needs; the radio button is centred on the text;
 * - the dismiss button is a Material dialog button (88dp minimum width).
 */
@Composable
fun SimSingleChoiceDialog(
    title: String?,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = null,
    optionTestTag: ((index: Int) -> String)? = null,
    dismissTestTag: String? = null,
) {
    MaterialDialogWindow(onDismissRequest = onDismissRequest) { window ->
        MaterialDialogCard(
            title = title,
            modifier = modifier
                .width(window.maxCardWidth)
                .heightIn(max = window.maxCardHeight),
        ) {
            if (title != null) {
                MaterialDialogTitle(title = title)
                Spacer(modifier = Modifier.height(MaterialDialogTitleDivider))
            }
            val listPaddingTop = if (title == null) MaterialDialogListPaddingNoTitle else 0.dp
            // `ListView.setSelection(checkedItem)` before the first layout: the selected option at the very top of a list that
            // scrolls (its top padding scrolled away, `clipToPadding="false"`); a list that fits is not scrolled
            val selectedOptionOffset = with(LocalDensity.current) { listPaddingTop.roundToPx() }
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
                initialFirstVisibleItemScrollOffset = if (selectedIndex >= 0) selectedOptionOffset else 0,
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .selectableGroup(),
                state = listState,
                contentPadding = PaddingValues(
                    top = listPaddingTop,
                    bottom = if (dismissText == null) MaterialDialogListPaddingNoButtons else 0.dp,
                ),
            ) {
                itemsIndexed(options) { index, option ->
                    SingleChoiceOption(
                        text = option,
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                        modifier = Modifier.optionalTestTag(optionTestTag?.invoke(index)),
                    )
                }
            }
            if (dismissText != null) {
                MaterialDialogButtonBar {
                    SimTextButton(
                        text = dismissText,
                        onClick = onDismissRequest,
                        modifier = Modifier.optionalTestTag(dismissTestTag),
                    )
                }
            }
        }
    }
}

// `mtrl_alert_select_dialog_singlechoice`: a `CheckedTextView` with the radio button as its start drawable
@Composable
private fun SingleChoiceOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SingleChoiceOptionMinHeight)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(start = SingleChoiceOptionPaddingStart, end = MaterialDialogPaddingHorizontal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegacyRadioButton(selected = selected)
        Spacer(modifier = Modifier.width(SingleChoiceOptionDrawablePadding))
        Text(
            text = text,
            style = SimTheme.typography.bodyLarge,
            color = SimTheme.colors.onSurface.emphasis(MATERIAL_EMPHASIS_MEDIUM),
        )
    }
}

// AppCompat `abc_btn_radio_material` (`btn_radio_on_mtrl` / `btn_radio_off_mtrl`): in a 32dp box, a ring of radius 9dp drawn with a 2dp
// stroke and, when checked, a dot of radius 5dp; tinted with `abc_tint_btn_checkable` (`colorControlActivated` / `colorControlNormal`)
@Composable
private fun LegacyRadioButton(
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) SimTheme.extendedColors.interactive else SimTheme.colors.onSurface.copy(alpha = CONTROL_NORMAL_ALPHA)
    Canvas(modifier = modifier.size(LegacyRadioSize)) {
        drawCircle(color = color, radius = LegacyRadioRingRadius.toPx(), style = Stroke(width = LegacyRadioRingStroke.toPx()))
        if (selected) drawCircle(color = color, radius = LegacyRadioDotRadius.toPx())
    }
}

private fun Modifier.exposeTestTags(): Modifier = semantics { testTagsAsResourceId = true }

private fun Modifier.optionalTestTag(tag: String?): Modifier = if (tag != null) testTag(tag) else this
