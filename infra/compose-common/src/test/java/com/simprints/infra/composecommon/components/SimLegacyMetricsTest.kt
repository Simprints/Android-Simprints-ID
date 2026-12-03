package com.simprints.infra.composecommon.components

import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.os.Looper
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.appcompat.R as AppCompatR
import androidx.compose.material3.R as Material3R
import com.google.android.material.R as MaterialR
import com.simprints.infra.resources.R as IDR

/**
 * XML parity of the toolbar and button metrics: `MaterialToolbar` (`?actionBarSize`, `contentInsetStart`,
 * `contentInsetStartWithNavigation`) and `MaterialButton` (56dp `minHeight`, 6dp `insetTop`/`insetBottom`); card titles wrap
 * like a `Text.Subtitle1.Bold` `TextView` (no line limit).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
class SimLegacyMetricsTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `top app bar is 56dp tall with the title at 72dp after up navigation`() {
        setTopAppBar(withUp = true)

        assertBar(height = 56.dp, titleStart = 72.dp)
    }

    @Test
    fun `top app bar without up navigation starts the title at 16dp`() {
        setTopAppBar(withUp = false)

        assertBar(height = 56.dp, titleStart = 16.dp)
    }

    @Test
    @Config(qualifiers = "w851dp-h393dp-land-xxhdpi")
    fun `top app bar is 48dp tall in phone landscape, as actionBarSize`() {
        setTopAppBar(withUp = true)

        assertBar(height = 48.dp, titleStart = 72.dp)
    }

    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun `top app bar is 64dp tall with the title at 80dp on tablets`() {
        setTopAppBar(withUp = true)

        assertBar(height = 64.dp, titleStart = 80.dp)
    }

    @Test
    fun `button keeps a 56dp footprint and draws its container inside 6dp insets`() {
        setButton { Box(Modifier.testTag(FOOTPRINT)) { SimButton("Sync", {}, Modifier.fillMaxWidth().testTag(BUTTON)) } }

        // The button node (click, role, accessibility and Appium bounds) is the whole footprint, as the legacy view.
        assertDp(height(FOOTPRINT), 56.dp)
        assertDp(height(BUTTON), 56.dp)
        composeTestRule.onNodeWithTag(BUTTON).assertHasClickAction().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        val image = composeTestRule.onNodeWithTag(FOOTPRINT).captureToImage().toPixelMap()
        val orange = Color(composeTestRule.activity.getColor(IDR.color.simprints_orange))
        val column = image.width / 10
        val drawnRows = (0 until image.height).filter { image[column, it] == orange }
        val density = composeTestRule.activity.resources.displayMetrics.density
        assertThat(drawnRows.size / density).isWithin(1f).of(44f)
        assertThat(drawnRows.first() / density).isWithin(1f).of(6f)
    }

    @Test
    fun `button and text button react to touches in their insets, as the legacy view bounds`() {
        var clicks = 0
        var textClicks = 0
        setButton {
            Column {
                Box(Modifier.testTag(FOOTPRINT)) { SimButton("Sync", { clicks++ }, Modifier.fillMaxWidth()) }
                Box(Modifier.testTag(TEXT_FOOTPRINT)) { SimTextButton("Cancel", { textClicks++ }, Modifier.fillMaxWidth()) }
            }
        }

        // Touches in the 6dp insets, above and below the drawn container
        listOf(FOOTPRINT, TEXT_FOOTPRINT).forEach { tag ->
            assertDp(height(tag), 56.dp)
            composeTestRule.onNodeWithTag(tag).performTouchInput { click(Offset(centerX, 1.dp.toPx())) }
            composeTestRule.onNodeWithTag(tag).performTouchInput { click(Offset(centerX, height - 1.dp.toPx())) }
        }

        assertThat(clicks).isEqualTo(2)
        assertThat(textClicks).isEqualTo(2)
    }

    // The inset is part of the button, not a near miss: a small clickable directly above (whose own minimum touch target would
    // reach into the inset) must not take the tap, as with the legacy view bounds.
    @Test
    fun `a tap in the inset clicks the button even with a small clickable directly above`() {
        var clicks = 0
        var textClicks = 0
        var aboveClicks = 0
        setButton {
            Column {
                Box(Modifier.size(width = 200.dp, height = 20.dp).clickable { aboveClicks++ })
                Box(Modifier.testTag(FOOTPRINT)) { SimButton("Sync", { clicks++ }, Modifier.fillMaxWidth()) }
                Box(Modifier.size(width = 200.dp, height = 20.dp).clickable { aboveClicks++ })
                Box(Modifier.testTag(TEXT_FOOTPRINT)) { SimTextButton("Cancel", { textClicks++ }, Modifier.fillMaxWidth()) }
            }
        }

        listOf(FOOTPRINT, TEXT_FOOTPRINT).forEach { tag ->
            composeTestRule.onNodeWithTag(tag).performTouchInput { click(Offset(50.dp.toPx(), 1.dp.toPx())) }
        }

        assertThat(clicks).isEqualTo(1)
        assertThat(textClicks).isEqualTo(1)
        assertThat(aboveClicks).isEqualTo(0)
    }

    @Test
    fun `disabled button keeps its footprint and ignores taps`() {
        var clicks = 0
        setButton { SimButton("Sync", { clicks++ }, Modifier.fillMaxWidth().testTag(BUTTON), enabled = false) }

        composeTestRule.onNodeWithTag(BUTTON).assertIsNotEnabled().performTouchInput { click(Offset(centerX, 1.dp.toPx())) }
        composeTestRule.onNodeWithTag(BUTTON).performTouchInput { click(center) }

        assertDp(height(BUTTON), 56.dp)
        assertThat(clicks).isEqualTo(0)
    }

    // A disabled MaterialButton still consumes touches in its whole bounds (a clickable View does, enabled or not), so taps on
    // a disabled button, insets included, reach neither a neighbour whose touch target reaches into the inset nor a clickable
    // parent.
    @Test
    fun `disabled buttons swallow taps in their insets and centre, from neighbours and a clickable parent`() {
        var clicks = 0
        var neighbourClicks = 0
        var parentClicks = 0
        setButton {
            Column(Modifier.clickable { parentClicks++ }) {
                Box(Modifier.size(width = 200.dp, height = 20.dp).clickable { neighbourClicks++ })
                Box(Modifier.testTag(FOOTPRINT)) { SimButton("Sync", { clicks++ }, Modifier.fillMaxWidth(), enabled = false) }
                Box(Modifier.size(width = 200.dp, height = 20.dp).clickable { neighbourClicks++ })
                Box(Modifier.testTag(TEXT_FOOTPRINT)) { SimTextButton("Cancel", { clicks++ }, Modifier.fillMaxWidth(), enabled = false) }
            }
        }

        // The clickable parent merges its children's semantics, so the footprints are found in the unmerged tree.
        listOf(FOOTPRINT, TEXT_FOOTPRINT).forEach { tag ->
            composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).performTouchInput { click(Offset(50.dp.toPx(), 1.dp.toPx())) }
            composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).performTouchInput { click(center) }
        }

        assertThat(clicks).isEqualTo(0)
        assertThat(neighbourClicks).isEqualTo(0)
        assertThat(parentClicks).isEqualTo(0)
    }

    // Under Theme.Simprints the AppCompat `?attr/actionBarSize` is 56dp in landscape; the XML toolbars use
    // `?android:attr/actionBarSize`, which is 48dp.
    @Test
    @Config(qualifiers = "w851dp-h393dp-land-xxhdpi")
    fun `top app bar uses android actionBarSize under the app theme in landscape`() {
        composeTestRule.setContent {
            val themed = ContextThemeWrapper(LocalContext.current, IDR.style.Theme_Simprints)
            CompositionLocalProvider(LocalContext provides themed) {
                SimTheme { Box { SimTopAppBar(title = TITLE, modifier = Modifier.testTag(BAR), onNavigateUp = {}) } }
            }
        }

        assertBar(height = 48.dp, titleStart = 72.dp)
        val themed = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
        assertThat(actionBarSizeDp(themed, android.R.attr.actionBarSize)).isWithin(0.5f).of(48f)
        assertThat(actionBarSizeDp(themed, androidx.appcompat.R.attr.actionBarSize)).isWithin(0.5f).of(56f)
    }

    // AppCompat overflow of the XML toolbars (dashboard `main_menu_open.png`): the button at the bar's end, the icon 22dp from it
    @Test
    fun `overflow button sits at the bar's end with the icon 22dp from it, as the AppCompat overflow`() {
        setMenuBar()

        val bar = composeTestRule.onNodeWithTag(BAR).getUnclippedBoundsInRoot()
        val button = composeTestRule.onNodeWithTag(MENU_BUTTON).getUnclippedBoundsInRoot()
        assertDp(button.right, bar.right)
        assertDp(button.right - button.left, 40.dp)
        assertDp(button.bottom - button.top, 56.dp)
        // The white overflow dots on the blue bar, inside the button
        val image = composeTestRule.onNodeWithTag(BAR).captureToImage().toPixelMap()
        val density = composeTestRule.activity.resources.displayMetrics.density
        val buttonStart = ((button.left - bar.left).value * density).roundToInt()
        val dotColumns = (buttonStart until image.width).filter { x -> (0 until image.height).any { y -> image[x, y].red > 0.8f } }
        val iconCentre = (dotColumns.first() + dotColumns.last() + 1) / 2f / density
        assertThat((bar.right - bar.left).value - iconCentre).isWithin(1f).of(22f)
    }

    @Test
    fun `overflow menu opens over the bar, 4dp in from the button's top and end, with the legacy item metrics`() {
        setMenuBar()
        composeTestRule.onNodeWithTag(MENU_BUTTON).performClick()

        val bar = onScreen(composeTestRule.onNodeWithTag(BAR).fetchSemanticsNode())
        val first = onScreen(composeTestRule.onNodeWithTag(FIRST_ITEM).fetchSemanticsNode())
        val second = onScreen(composeTestRule.onNodeWithTag(SECOND_ITEM).fetchSemanticsNode())
        val text = onScreen(composeTestRule.onNodeWithText(FIRST_LABEL, useUnmergedTree = true).fetchSemanticsNode())
        // 4dp below the bar's top plus the menu's 8dp top padding; 4dp in from the bar's end
        assertDp(first.top - bar.top, 4.dp + 8.dp)
        assertDp(bar.right - first.right, 4.dp)
        assertThat((first.right - first.left).value).isAtLeast(196f)
        assertDp(first.bottom - first.top, 48.dp)
        assertDp(second.top, first.bottom)
        assertDp(text.left - first.left, 16.dp)
    }

    // The overflow popup's entries use `textAppearanceLargePopupMenu` (`?attr/textAppearanceSubtitle1` in
    // Theme.MaterialComponents): same size as Body1, less letter spacing, so the label is as wide as the legacy one
    @Test
    fun `overflow menu entries are as wide as the legacy popup menu text`() {
        setMenuBar()
        composeTestRule.onNodeWithTag(MENU_BUTTON).performClick()

        listOf(FIRST_LABEL, SECOND_LABEL).forEach { label ->
            val composeWidth = composeTestRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().size.width
            val themed = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
            val appearance = TypedValue().also { check(themed.theme.resolveAttribute(AppCompatR.attr.textAppearanceLargePopupMenu, it, true)) }
            val legacy = TextView(themed).apply {
                setTextAppearance(appearance.resourceId)
                text = label
                measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
            }
            assertThat(composeWidth.toFloat()).isWithin(2f).of(legacy.measuredWidth.toFloat())
        }
    }

    private fun setMenuBar() {
        composeTestRule.setContent {
            SimTheme {
                Box {
                    SimTopAppBar(
                        title = TITLE,
                        modifier = Modifier.testTag(BAR),
                        overflowActions = listOf(
                            SimMenuAction(FIRST_LABEL, {}, testTag = FIRST_ITEM),
                            SimMenuAction(SECOND_LABEL, {}, testTag = SECOND_ITEM),
                        ),
                        overflowIconTestTag = MENU_BUTTON,
                    )
                }
            }
        }
    }

    // Popup entries are in their own window: compare positions on screen, in dp
    private fun onScreen(node: SemanticsNode): DpRect = with(composeTestRule.density) {
        val position = node.positionOnScreen
        DpRect(
            left = position.x.toDp(),
            top = position.y.toDp(),
            right = (position.x + node.size.width).toDp(),
            bottom = (position.y + node.size.height).toDp(),
        )
    }

    private fun setTopAppBar(withUp: Boolean) {
        composeTestRule.setContent {
            SimTheme {
                Box {
                    SimTopAppBar(
                        title = TITLE,
                        modifier = Modifier.testTag(BAR),
                        onNavigateUp = if (withUp) ({}) else null,
                    )
                }
            }
        }
    }

    private fun setButton(content: @Composable () -> Unit) {
        composeTestRule.setContent { SimTheme { content() } }
    }

    // The dashboard card titles are `Text.Subtitle1.Bold` TextViews without maxLines: a long project name shows in full.
    @Test
    fun `card title wraps a long title over as many lines as the legacy text view, without ellipsis`() {
        composeTestRule.setContent {
            SimTheme { SimCardTitle(LONG_CARD_TITLE, Modifier.width(CARD_TITLE_WIDTH).testTag(CARD_TITLE)) }
        }
        val layout = mutableListOf<TextLayoutResult>()
        composeTestRule
            .onNodeWithTag(CARD_TITLE)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action!!
            .invoke(layout)
        val legacy = TextView(
            ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints),
            null,
            0,
            IDR.style.Text_Subtitle1_Bold,
        ).apply {
            text = LONG_CARD_TITLE
            val widthPx = (CARD_TITLE_WIDTH.value * resources.displayMetrics.density).roundToInt()
            measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        }

        val title = layout.single()
        assertThat(legacy.lineCount).isGreaterThan(2)
        assertThat(title.lineCount).isEqualTo(legacy.lineCount)
        assertThat(title.isLineEllipsized(title.lineCount - 1)).isFalse()
        assertThat(title.hasVisualOverflow).isFalse()
        assertThat(height(CARD_TITLE).value * composeTestRule.activity.resources.displayMetrics.density)
            .isWithin(title.lineCount.toFloat())
            .of(legacy.measuredHeight.toFloat())
    }

    // MDC `LinearProgressIndicator` (`Widget.Simprints.LinearProgressIndicator.Blue`, `.Blue.Large`, `.White`): the indicator ends
    // exactly at progress × width, rounded inside the bar, with the track after it and no stop dot (dashboard sync progress bars)
    @Test
    fun `determinate linear progress ends at progress times the width without a stop dot, for every legacy style`() {
        lateinit var styles: List<Pair<String, SimLinearProgressStyle>>
        composeTestRule.setContent {
            SimTheme {
                styles = listOf(
                    "progress_blue" to SimLinearProgressStyles.Blue,
                    "progress_blue_large" to SimLinearProgressStyles.BlueLarge,
                    "progress_white" to SimLinearProgressStyles.White,
                )
                Column(Modifier.background(Color.Black).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    styles.forEach { (tag, style) ->
                        SimLinearProgress({ PROGRESS }, Modifier.width(PROGRESS_BAR_WIDTH).testTag(tag), style = style)
                    }
                }
            }
        }

        styles.forEach { (tag, style) ->
            assertDp(height(tag), style.thickness)
            val pixels = composeTestRule.onNodeWithTag(tag).captureToImage().toPixelMap()
            val row = pixels.height / 2
            // The track is drawn under the whole bar and the indicator over it, as MDC does (the White style is translucent)
            val track = style.trackColor.compositeOver(Color.Black)
            val indicator = style.color.compositeOver(track)
            val expectedEnd = PROGRESS * pixels.width
            val indicatorColumns = (0 until pixels.width).filter { pixels[it, row].isCloseTo(indicator) }
            // From the start of the bar (the clipped edge pixel is antialiased)
            assertThat(indicatorColumns.first()).isAtMost(1)
            assertThat(indicatorColumns.last() + 1f).isWithin(1.5f).of(expectedEnd)
            // Only track after the indicator, up to the rounded end of the bar: no stop dot
            val radiusPx = style.cornerRadius.value * composeTestRule.density.density
            ((expectedEnd + 2).toInt() until (pixels.width - radiusPx - 2).toInt()).forEach { x ->
                assertThat(pixels[x, row].isCloseTo(track)).isTrue()
            }
        }
    }

    @Test
    fun `determinate linear progress fills from the right in RTL`() {
        var indicator = Color.Unspecified
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SimTheme {
                    indicator = SimLinearProgressStyles.BlueLarge.color
                    Box(Modifier.background(Color.Black)) {
                        SimLinearProgress(
                            { PROGRESS },
                            Modifier.width(PROGRESS_BAR_WIDTH).testTag(PROGRESS_BAR),
                            style = SimLinearProgressStyles.BlueLarge,
                        )
                    }
                }
            }
        }

        val pixels = composeTestRule.onNodeWithTag(PROGRESS_BAR).captureToImage().toPixelMap()
        val row = pixels.height / 2
        val indicatorColumns = (0 until pixels.width).filter { pixels[it, row].isCloseTo(indicator) }
        assertThat(indicatorColumns.last()).isAtLeast(pixels.width - 2)
        assertThat(indicatorColumns.first().toFloat()).isWithin(1.5f).of(pixels.width * (1 - PROGRESS))
    }

    // The indicator's end is rounded like the legacy one (a square end would fill the corner), and out-of-range progress is
    // clamped to 0..1 (drawn and announced), as MDC clamps `setProgress`
    @Test
    fun `determinate linear progress has a rounded end and clamps progress outside 0 to 1`() {
        var progress by mutableFloatStateOf(PROGRESS)
        var indicator = Color.Unspecified
        var track = Color.Unspecified
        var radiusPx = 0f
        composeTestRule.setContent {
            SimTheme {
                val style = SimLinearProgressStyles.BlueLarge
                track = style.trackColor.compositeOver(Color.Black)
                indicator = style.color.compositeOver(track)
                radiusPx = with(LocalDensity.current) { style.cornerRadius.toPx() }
                Box(Modifier.background(Color.Black)) {
                    SimLinearProgress({ progress }, Modifier.width(PROGRESS_BAR_WIDTH).testTag(PROGRESS_BAR), style = style)
                }
            }
        }

        val pixels = composeTestRule.onNodeWithTag(PROGRESS_BAR).captureToImage().toPixelMap()
        val end = (PROGRESS * pixels.width).toInt()
        // Middle row: indicator up to the end; top row just before the end: outside the rounded corner, so track
        assertThat(pixels[end - 2, pixels.height / 2].isCloseTo(indicator)).isTrue()
        assertThat(pixels[end - 2, 1].isCloseTo(track)).isTrue()
        // ...while the same row a full radius before the end is indicator
        assertThat(pixels[end - radiusPx.toInt() - 2, 1].isCloseTo(indicator)).isTrue()

        listOf(1.5f to 1f, -0.5f to 0f).forEach { (value, clamped) ->
            progress = value
            composeTestRule.waitForIdle()
            val node = composeTestRule.onNodeWithTag(PROGRESS_BAR).fetchSemanticsNode()
            assertThat(node.config[SemanticsProperties.ProgressBarRangeInfo].current).isEqualTo(clamped)
            val bar = composeTestRule.onNodeWithTag(PROGRESS_BAR).captureToImage().toPixelMap()
            val middle = bar[bar.width / 2, bar.height / 2]
            assertThat(middle.isCloseTo(if (clamped == 1f) indicator else track)).isTrue()
        }
    }

    // `Widget.Simprints.Button.TextButton` (`borderlessButtonStyle` of Theme.Simprints, also the dialog button style): 8dp
    // padding beside the label and an 88dp minimum width, so the footprint (click, TalkBack and Appium bounds) is as wide as
    // the legacy view
    @Test
    fun `text button footprint has the legacy padding beside its label and the legacy minimum width`() {
        val themed = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
        val legacy = MaterialButton(themed, null, AppCompatR.attr.borderlessButtonStyle)
        val density = composeTestRule.activity.resources.displayMetrics.density
        assertThat(legacy.paddingLeft / density).isWithin(0.5f).of(8f)
        assertThat(legacy.paddingRight / density).isWithin(0.5f).of(8f)
        assertThat(legacy.minimumWidth / density).isWithin(0.5f).of(88f)
        assertThat(legacy.minimumHeight / density).isWithin(0.5f).of(56f)
        val legacyShort = MaterialButton(themed, null, AppCompatR.attr.borderlessButtonStyle).apply {
            text = SHORT_LABEL
            measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        }
        setButton {
            Column {
                SimTextButton(LONG_LABEL, {}, Modifier.testTag(TEXT_FOOTPRINT))
                SimTextButton(SHORT_LABEL, {}, Modifier.testTag(SHORT_TEXT_FOOTPRINT))
            }
        }

        // Long label: the footprint is the label plus the legacy padding on each side
        val footprintPx = widthPx(composeTestRule.onNodeWithTag(TEXT_FOOTPRINT))
        val labelPx = widthPx(composeTestRule.onNodeWithText(LONG_LABEL.uppercase(), useUnmergedTree = true))
        assertThat((footprintPx - labelPx).toFloat()).isWithin(1f).of((legacy.paddingLeft + legacy.paddingRight).toFloat())
        // Short label: the legacy minimum width and height, as the measured view
        val shortFootprint = composeTestRule.onNodeWithTag(SHORT_TEXT_FOOTPRINT).fetchSemanticsNode().size
        assertThat(shortFootprint.width.toFloat()).isWithin(1f).of(legacyShort.measuredWidth.toFloat())
        assertThat(shortFootprint.height.toFloat()).isWithin(1f).of(legacyShort.measuredHeight.toFloat())
    }

    // `MaterialAlertDialogBuilder` dialogs use `Widget.Simprints.Button.TextButton` (88dp minimum width), as `SimAlertDialog`.
    @Test
    fun `alert dialog buttons have the material dialog width`() {
        val appTheme = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
        val materialDialogButton = MaterialButton(appTheme, null, AppCompatR.attr.borderlessButtonStyle).apply {
            text = SHORT_LABEL
            measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        }
        val density = composeTestRule.activity.resources.displayMetrics.density
        assertThat(materialDialogButton.minimumWidth / density).isWithin(0.5f).of(SimTextButtonDefaults.MinWidth.value)
        composeTestRule.setContent {
            SimTheme {
                SimAlertDialog(
                    message = "Message",
                    confirmText = SHORT_LABEL,
                    onConfirm = {},
                    onDismissRequest = {},
                    dismissText = SHORT_LABEL,
                    confirmTestTag = DIALOG_BUTTON,
                    dismissTestTag = DIALOG_DISMISS_BUTTON,
                )
            }
        }

        // Confirm and dismiss buttons both take the dialog's button width
        listOf(DIALOG_BUTTON, DIALOG_DISMISS_BUTTON).forEach {
            assertThat(widthPx(composeTestRule.onNodeWithTag(it)).toFloat()).isWithin(1f).of(materialDialogButton.measuredWidth.toFloat())
        }
    }

    // `MaterialAlertDialogBuilder` under Theme.Simprints (`ThemeOverlay.Simprints.AlertDialog`): the title is
    // `MaterialAlertDialog.MaterialComponents.Title.Text` (Subtitle1, one line, ellipsized), the message
    // `MaterialAlertDialog.MaterialComponents.Body.Text` (Body2, medium emphasis), as `SimAlertDialog` renders them.
    @Test
    fun `alert dialog text is the material dialog's`() {
        val appTheme = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
        lateinit var materialTitle: TextView
        lateinit var materialMessage: TextView
        composeTestRule.runOnUiThread {
            val material = MaterialAlertDialogBuilder(appTheme)
                .setTitle(DIALOG_TITLE)
                .setMessage(DIALOG_MESSAGE)
                .show()
            materialTitle = checkNotNull(material.findViewById(AppCompatR.id.alertTitle))
            materialMessage = checkNotNull(material.findViewById(android.R.id.message))
            material.dismiss()
        }
        composeTestRule.setContent {
            SimTheme {
                SimAlertDialog(
                    title = DIALOG_TITLE,
                    message = DIALOG_MESSAGE,
                    confirmText = SHORT_LABEL,
                    onConfirm = {},
                    onDismissRequest = {},
                )
            }
        }

        // The Material dialog's text sizes as the measured views, the title on one line (the legacy emphasis colours, 76% and 52%
        // black, have no token yet: recorded, not matched)
        val title = dialogText(DIALOG_TITLE)
        val message = dialogText(DIALOG_MESSAGE)
        assertThat(fontSizePx(title)).isWithin(0.5f).of(materialTitle.textSize)
        assertThat(fontSizePx(message)).isWithin(0.5f).of(materialMessage.textSize)
        assertThat(materialTitle.maxLines).isEqualTo(1)
        assertThat(title.layoutInput.maxLines).isEqualTo(1)
    }

    // A `TextView` breaks lines with `BREAK_STRATEGY_HIGH_QUALITY` (its default since API 23); Compose's default breaks greedily
    // (`LineBreak.Simple`), so a long paragraph wrapped at the same width ends some lines one word later than on the legacy screen.
    // SimTypography uses `LineBreak.Paragraph` (high quality), so every line ends where the legacy `Text.Body1` view ends it.
    @Test
    fun `body paragraphs break lines where a text view breaks them`() {
        val themed = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
        val widthPx = (PARAGRAPH_WIDTH.value * composeTestRule.activity.resources.displayMetrics.density).roundToInt()
        val legacy = TextView(themed).apply {
            setTextAppearance(IDR.style.TextAppearance_Simprints_Body1)
            text = PARAGRAPH
            measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
            layout(0, 0, measuredWidth, measuredHeight)
        }
        composeTestRule.setContent {
            SimTheme {
                Text(PARAGRAPH, style = SimTheme.typography.bodyLarge, modifier = Modifier.width(PARAGRAPH_WIDTH))
            }
        }

        val compose = dialogText(PARAGRAPH)
        assertThat(compose.lineCount).isEqualTo(legacy.layout.lineCount)
        (0 until legacy.layout.lineCount).forEach { line ->
            assertThat(compose.getLineEnd(line)).isEqualTo(legacy.layout.getLineEnd(line))
        }
    }

    // `MaterialAlertDialogBuilder` under Theme.Simprints: window at least 95% (portrait) / 65% (landscape) of the screen, card inset
    // 24dp/80dp (screens at least 480dp tall) or 10dp, `mtrl_alert_dialog` layout, emphasis colours and dim 0.32. The default
    // `SimAlertDialog` is measured against the real dialog with the same content: card size, title, message and button positions
    // inside the card, text sizes and colours, and the window dim.
    @Test
    fun `material alert dialog has the legacy box, layout, colours and dim in portrait`() {
        assertMaterialDialogMatchesLegacy(title = DIALOG_TITLE, message = DIALOG_MESSAGE, dismiss = "Cancel")
    }

    @Test
    @Config(qualifiers = "w851dp-h393dp-land-xxhdpi")
    fun `material alert dialog has the legacy box, layout, colours and dim in landscape`() {
        assertMaterialDialogMatchesLegacy(title = DIALOG_TITLE, message = DIALOG_MESSAGE, dismiss = "Cancel")
    }

    @Test
    fun `material alert dialog without a title has the legacy top spacing`() {
        assertMaterialDialogMatchesLegacy(title = null, message = DIALOG_MESSAGE, dismiss = null)
    }

    // A long message widens the card up to the screen minus the insets; a title that does not fit on one line takes 18sp and two
    // lines, as AppCompat's DialogTitle
    @Test
    fun `material alert dialog with a long title and message grows as the legacy dialog`() {
        assertMaterialDialogMatchesLegacy(title = LONG_DIALOG_TITLE, message = LONG_DIALOG_MESSAGE, dismiss = null)
    }

    // AppCompat `abc_dialog_min_width_*` on large (80% / 55%) and xlarge (72% / 45%) screens
    @Test
    @Config(qualifiers = "w800dp-h1280dp-large-port-mdpi")
    fun `material alert dialog has the legacy box on a large screen`() {
        assertMaterialDialogMatchesLegacy(title = DIALOG_TITLE, message = DIALOG_MESSAGE, dismiss = "Cancel")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-xlarge-land-mdpi")
    fun `material alert dialog has the legacy box on an xlarge screen`() {
        assertMaterialDialogMatchesLegacy(title = DIALOG_TITLE, message = DIALOG_MESSAGE, dismiss = "Cancel")
    }

    // RTL: the title and message start at the right, and the buttons sit at the start (left) edge, mirrored as in
    // `ButtonBarLayout`: the positive button leftmost, the negative one to its right
    @Test
    @Config(qualifiers = "ar-ldrtl-w393dp-h851dp-port-xxhdpi")
    fun `material alert dialog mirrors the legacy layout in RTL`() {
        // The app declares `android:supportsRtl="true"` (`:id` manifest); the test application does not
        composeTestRule.activity.applicationInfo.flags = composeTestRule.activity.applicationInfo.flags or ApplicationInfo.FLAG_SUPPORTS_RTL
        assertMaterialDialogMatchesLegacy(title = DIALOG_TITLE, message = DIALOG_MESSAGE, dismiss = "Cancel", expectRtl = true)

        val card = composeTestRule.onNodeWithTag(DIALOG).fetchSemanticsNode().boundsInRoot
        val confirm = composeTestRule.onNodeWithTag(DIALOG_BUTTON).fetchSemanticsNode().boundsInRoot
        val dismiss = composeTestRule.onNodeWithTag(DIALOG_DISMISS_BUTTON).fetchSemanticsNode().boundsInRoot
        val density = composeTestRule.density.density
        assertThat(confirm.left - card.left).isWithin(1f).of(8 * density)
        assertThat(dismiss.left).isWithin(1f).of(confirm.right)
    }

    // From API 35 the configuration's screen size includes the system bars; the card's maximum height comes from the dialog window.
    // A message longer than the screen scrolls inside a card as tall as the legacy one (Robolectric draws no system bars, so the
    // window and the screen are the same size here: the window limit itself is pinned below and checked on a device).
    @Test
    @Config(sdk = [35])
    fun `material alert dialog with a scrolling message has the legacy maximum height at API 35`() {
        assertMaterialDialogMatchesLegacy(title = DIALOG_TITLE, message = SCROLLING_DIALOG_MESSAGE, dismiss = "Cancel")
    }

    @Test
    fun `material dialog window limits come from the dialog window, the minimum width from the screen`() {
        val configuration = Configuration().apply {
            screenWidthDp = 393
            screenHeightDp = 851
            orientation = Configuration.ORIENTATION_PORTRAIT
            screenLayout = Configuration.SCREENLAYOUT_SIZE_NORMAL
        }

        // A dialog window without the 24dp status bar and the 48dp navigation bar of an edge-to-edge (API 35) screen
        val window = materialDialogWindow(configuration, windowWidth = 393.dp, windowHeight = 779.dp)

        assertThat(window.minCardWidth.value).isWithin(0.01f).of(393 * 0.95f - 48)
        assertThat(window.maxCardWidth.value).isWithin(0.01f).of(393f - 48)
        assertThat(window.maxCardHeight.value).isWithin(0.01f).of(779f - 160)

        // Landscape on a phone (393dp tall: 10dp insets) with a 48dp navigation bar at the side: the card is at most the window wide
        val landscape = Configuration().apply {
            screenWidthDp = 851
            screenHeightDp = 393
            orientation = Configuration.ORIENTATION_LANDSCAPE
            screenLayout = Configuration.SCREENLAYOUT_SIZE_NORMAL
        }
        val landscapeWindow = materialDialogWindow(landscape, windowWidth = 803.dp, windowHeight = 369.dp)
        assertThat(landscapeWindow.minCardWidth.value).isWithin(0.01f).of(851 * 0.65f - 20)
        assertThat(landscapeWindow.maxCardWidth.value).isWithin(0.01f).of(803f - 20)
        assertThat(landscapeWindow.maxCardHeight.value).isWithin(0.01f).of(369f - 20)
    }

    // B1: the dialog pane is announced by its title (legacy `AlertController.setTitle` → `Window.setTitle`), or as a dialog
    @Test
    fun `material alert dialog pane title is its title, or Dialog without one`() {
        var title by mutableStateOf<String?>(DIALOG_TITLE)
        composeTestRule.setContent {
            SimTheme {
                SimAlertDialog(
                    title = title,
                    message = DIALOG_MESSAGE,
                    confirmText = SHORT_LABEL,
                    onConfirm = {},
                    onDismissRequest = {},
                    modifier = Modifier.testTag(DIALOG),
                )
            }
        }
        composeTestRule.onNodeWithTag(DIALOG).assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, DIALOG_TITLE))

        title = null
        composeTestRule.waitForIdle()
        val dialog = composeTestRule.activity.getString(Material3R.string.m3c_dialog)
        assertThat(dialog).isEqualTo("Dialog")
        composeTestRule.onNodeWithTag(DIALOG).assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, dialog))
    }

    private fun assertMaterialDialogMatchesLegacy(
        title: String?,
        message: String,
        dismiss: String?,
        expectRtl: Boolean = false,
    ) {
        val appTheme = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
        lateinit var legacy: LegacyDialog
        composeTestRule.runOnUiThread {
            val dialog = MaterialAlertDialogBuilder(appTheme)
                .apply { if (title != null) setTitle(title) }
                .setMessage(message)
                .setPositiveButton(SHORT_LABEL) { _, _ -> }
                .apply { if (dismiss != null) setNegativeButton(dismiss) { _, _ -> } }
                .show()
            shadowOf(Looper.getMainLooper()).idle()
            legacy = LegacyDialog(dialog)
            // The legacy positive button sits at the end: the right in LTR, the left (mirrored) in RTL
            val confirmLeftOfCentre = legacy.confirm.centerX() < legacy.card.centerX()
            check(confirmLeftOfCentre == expectRtl) { "Legacy dialog layout direction is not the expected one" }
            dialog.dismiss()
        }
        composeTestRule.setContent {
            // In the app an RTL screen's composition is RTL, and the dialog takes its layout direction
            CompositionLocalProvider(LocalLayoutDirection provides if (expectRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                SimTheme {
                    SimAlertDialog(
                        title = title,
                        message = message,
                        confirmText = SHORT_LABEL,
                        onConfirm = {},
                        onDismissRequest = {},
                        dismissText = dismiss,
                        modifier = Modifier.testTag(DIALOG),
                        confirmTestTag = DIALOG_BUTTON,
                        dismissTestTag = DIALOG_DISMISS_BUTTON,
                    )
                }
            }
        }

        val card = composeTestRule.onNodeWithTag(DIALOG).fetchSemanticsNode().boundsInRoot
        assertThat(card.width).isWithin(1f).of(legacy.card.width().toFloat())
        assertThat(card.height).isWithin(1f).of(legacy.card.height().toFloat())
        if (title != null) {
            val titleNode = composeTestRule.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
            val legacyTitle = checkNotNull(legacy.title)
            assertThat(titleNode.left - card.left).isWithin(1f).of((legacyTitle.left - legacy.card.left).toFloat())
            assertThat(titleNode.top - card.top).isWithin(1f).of((legacyTitle.top - legacy.card.top).toFloat())
            assertThat(titleNode.height).isWithin(1f).of(legacyTitle.height().toFloat())
            val titleText = dialogText(title)
            assertThat(fontSizePx(titleText)).isWithin(0.5f).of(legacy.titleSize)
            assertThat(titleText.lineCount).isEqualTo(legacy.titleLines)
            assertThat(
                titleText.layoutInput.style.color
                    .toArgb(),
            ).isEqualTo(legacy.titleColor)
        }
        val messageNode = composeTestRule.onNodeWithText(message).fetchSemanticsNode().boundsInRoot
        assertThat(messageNode.top - card.top).isWithin(1f).of((legacy.message.top - legacy.card.top).toFloat())
        assertThat(
            dialogText(message)
                .layoutInput.style.color
                .toArgb(),
        ).isEqualTo(legacy.messageColor)
        val confirm = composeTestRule.onNodeWithTag(DIALOG_BUTTON).fetchSemanticsNode().boundsInRoot
        assertThat(confirm.right - card.left).isWithin(1f).of((legacy.confirm.right - legacy.card.left).toFloat())
        assertThat(confirm.bottom - card.top).isWithin(1f).of((legacy.confirm.bottom - legacy.card.top).toFloat())
        if (dismiss != null) {
            val dismissNode = composeTestRule.onNodeWithTag(DIALOG_DISMISS_BUTTON).fetchSemanticsNode().boundsInRoot
            assertThat(dismissNode.left - card.left).isWithin(1f).of((checkNotNull(legacy.dismiss).left - legacy.card.left).toFloat())
        }
        val window = checkNotNull(ShadowDialog.getLatestDialog()).window!!
        assertThat(window.attributes.dimAmount).isEqualTo(legacy.dim)
    }

    // A shown legacy dialog's card (`parentPanel`), texts and buttons, in window pixels
    private class LegacyDialog(
        dialog: android.app.Dialog,
    ) {
        val card = dialog.boundsOf(AppCompatR.id.parentPanel)!!
        val title = dialog.boundsOf(AppCompatR.id.alertTitle)
        val message = dialog.boundsOf(android.R.id.message)!!
        val confirm = dialog.boundsOf(android.R.id.button1)!!
        val dismiss = dialog.boundsOf(android.R.id.button2)
        val titleSize = dialog.findViewById<TextView>(AppCompatR.id.alertTitle)?.textSize ?: 0f
        val titleLines = dialog.findViewById<TextView>(AppCompatR.id.alertTitle)?.lineCount ?: 0
        val titleColor = dialog.findViewById<TextView>(AppCompatR.id.alertTitle)?.currentTextColor ?: 0
        val messageColor = dialog.findViewById<TextView>(android.R.id.message)!!.currentTextColor
        val dim = dialog.window!!.attributes.dimAmount

        private companion object {
            fun android.app.Dialog.boundsOf(id: Int): android.graphics.Rect? {
                val view = findViewById<View>(id)?.takeIf { it.isShown } ?: return null
                val location = IntArray(2).also(view::getLocationInWindow)
                return android.graphics.Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
            }
        }
    }

    // `Widget.Simprints.Button` (`materialButtonStyle` of Theme.Simprints): 16dp padding beside the label and the AppCompat 88dp
    // minimum width, so the footprint is as wide as the legacy view and a label wraps where the legacy view wraps it
    @Test
    fun `contained button footprint has the legacy padding beside its label and the legacy minimum width`() {
        val themed = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
        val density = composeTestRule.activity.resources.displayMetrics.density
        val legacy = MaterialButton(themed, null, MaterialR.attr.materialButtonStyle)
        assertThat(legacy.paddingLeft / density).isWithin(0.5f).of(16f)
        assertThat(legacy.paddingRight / density).isWithin(0.5f).of(16f)
        assertThat(legacy.minimumWidth / density).isWithin(0.5f).of(88f)
        val legacyShort = MaterialButton(themed, null, MaterialR.attr.materialButtonStyle).apply {
            text = SHORT_LABEL
            measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        }
        setButton {
            Column {
                SimButton(LONG_LABEL, {}, Modifier.testTag(FOOTPRINT))
                SimButton(SHORT_LABEL, {}, Modifier.testTag(SHORT_TEXT_FOOTPRINT))
            }
        }

        // Long label: the footprint is the label plus the legacy padding on each side
        val footprintPx = widthPx(composeTestRule.onNodeWithTag(FOOTPRINT))
        val labelPx = widthPx(composeTestRule.onNodeWithText(LONG_LABEL.uppercase(), useUnmergedTree = true))
        assertThat((footprintPx - labelPx).toFloat()).isWithin(1f).of((legacy.paddingLeft + legacy.paddingRight).toFloat())
        // Short label: the legacy minimum width and height, as the measured view
        val shortFootprint = composeTestRule.onNodeWithTag(SHORT_TEXT_FOOTPRINT).fetchSemanticsNode().size
        assertThat(shortFootprint.width.toFloat()).isWithin(1f).of(legacyShort.measuredWidth.toFloat())
        assertThat(shortFootprint.height.toFloat()).isWithin(1f).of(legacyShort.measuredHeight.toFloat())
    }

    // A label wraps where the legacy view wraps it: the French "log out" (dashboard Decline, 360dp phone) fits on one line in a
    // 148dp button, as in the legacy MaterialButton of that width; at 120dp both wrap
    @Test
    fun `contained button label wraps at the same width as the legacy view`() {
        val themed = ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
        val density = composeTestRule.activity.resources.displayMetrics.density

        fun legacy(width: Dp) = MaterialButton(themed, null, MaterialR.attr.materialButtonStyle).apply {
            text = FRENCH_LOG_OUT
            measure(
                View.MeasureSpec.makeMeasureSpec((width.value * density).roundToInt(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.UNSPECIFIED,
            )
        }
        var width by mutableStateOf(148.dp)
        setButton { SimButton(FRENCH_LOG_OUT, {}, Modifier.width(width).testTag(FOOTPRINT)) }

        assertThat(labelLines()).isEqualTo(legacy(148.dp).lineCount)
        assertThat(labelLines()).isEqualTo(1)
        width = 120.dp
        composeTestRule.waitForIdle()
        assertThat(labelLines()).isEqualTo(legacy(120.dp).lineCount)
        assertThat(labelLines()).isEqualTo(2)
        // Two lines: the footprint grows with the legacy 4dp padding above and below the label, as the view does
        val footprint = composeTestRule.onNodeWithTag(FOOTPRINT).fetchSemanticsNode().size
        assertThat(footprint.height.toFloat()).isWithin(1f).of(legacy(120.dp).measuredHeight.toFloat())
    }

    private fun labelLines(): Int = dialogText(FRENCH_LOG_OUT.uppercase()).lineCount

    private fun fontSizePx(text: TextLayoutResult): Float {
        val fontSize = text.layoutInput.style.fontSize
        return with(composeTestRule.density) { fontSize.toPx() }
    }

    private fun dialogText(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private fun widthPx(node: SemanticsNodeInteraction): Int = node.fetchSemanticsNode().size.width

    private fun Color.isCloseTo(other: Color): Boolean =
        abs(red - other.red) <= COLOR_TOLERANCE && abs(green - other.green) <= COLOR_TOLERANCE && abs(blue - other.blue) <= COLOR_TOLERANCE

    private fun assertBar(
        height: Dp,
        titleStart: Dp,
    ) {
        val bar = composeTestRule.onNodeWithTag(BAR).getUnclippedBoundsInRoot()
        val title = composeTestRule.onNodeWithText(TITLE).getUnclippedBoundsInRoot()
        assertDp(bar.bottom - bar.top, height)
        assertDp(title.left - bar.left, titleStart)
        // Vertically centred, as the toolbar title
        assertDp((title.top + title.bottom) / 2, (bar.top + bar.bottom) / 2)
    }

    private fun actionBarSizeDp(
        context: android.content.Context,
        attr: Int,
    ): Float {
        val value = TypedValue()
        check(context.theme.resolveAttribute(attr, value, true))
        return TypedValue.complexToDimension(value.data, context.resources.displayMetrics) / context.resources.displayMetrics.density
    }

    private fun height(tag: String) = composeTestRule.onNodeWithTag(tag).getUnclippedBoundsInRoot().let { it.bottom - it.top }

    private fun assertDp(
        actual: Dp,
        expected: Dp,
    ) {
        assertThat(actual.value).isWithin(1f).of(expected.value)
    }

    private companion object {
        const val TITLE = "Sync Information"
        const val BAR = "bar"
        const val MENU_BUTTON = "screen_btn_menu"
        const val FIRST_ITEM = "screen_btn_privacy"
        const val SECOND_ITEM = "screen_btn_settings"
        const val FIRST_LABEL = "Privacy Notice"
        const val SECOND_LABEL = "Settings"
        const val BUTTON = "button"
        const val FOOTPRINT = "footprint"
        const val TEXT_FOOTPRINT = "text_footprint"
        const val CARD_TITLE = "card_title"
        const val LONG_CARD_TITLE = "Maternal and Child Health Programme, Kisumu County, Community Health Volunteers, Phase Two Pilot"
        val CARD_TITLE_WIDTH = 300.dp
        const val SHORT_TEXT_FOOTPRINT = "short_text_footprint"
        const val LONG_LABEL = "Log out without sync"
        const val SHORT_LABEL = "OK"
        const val FRENCH_LOG_OUT = "Déconnexion"
        const val PARAGRAPH =
            "Data synchronisation is essential for ensuring your project has up-to-date records. Failing to synchronise your " +
                "data without a valid reason will impact your colleagues' access to important records and the project's ability " +
                "to report accurately."
        val PARAGRAPH_WIDTH = 361.dp
        const val DIALOG = "dialog"
        const val LONG_DIALOG_TITLE = "A very long dialog title that does not fit on one line of the dialog"
        val LONG_DIALOG_MESSAGE = "Do you want to logout? ".repeat(12)
        val SCROLLING_DIALOG_MESSAGE = "Do you want to logout? ".repeat(200)
        const val DIALOG_TITLE = "Logout"
        const val DIALOG_MESSAGE = "Do you want to logout?"
        const val DIALOG_BUTTON = "dialog_button"
        const val DIALOG_DISMISS_BUTTON = "dialog_dismiss_button"
        const val PROGRESS_BAR = "progress_bar"
        const val PROGRESS = 0.33f
        val PROGRESS_BAR_WIDTH = 300.dp
        const val COLOR_TOLERANCE = 4f / 255f
    }
}
