package com.simprints.infra.composecommon.components

import android.content.pm.ApplicationInfo
import android.graphics.Rect
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.CheckedTextView
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import androidx.appcompat.R as AppCompatR
import androidx.compose.ui.geometry.Rect as ComposeRect
import com.simprints.infra.resources.R as IDR

/**
 * `SimSingleChoiceDialog` against the real `MaterialAlertDialogBuilder.setSingleChoiceItems` dialog under Theme.Simprints (dashboard
 * PR-7, the Settings language dialog): the Material Components window and card (full width minus the 24dp insets, dim 0.32, at most
 * the window's height minus the insets), the list padding with and without a title or buttons, the option rows
 * (`mtrl_alert_select_dialog_singlechoice`: 48dp minimum, the radio button 20dp in, the text 72dp in, Body1 at 60% of
 * `colorOnSurface`), the AppCompat radio button (`btn_radio_on_mtrl`), the selection and the dismiss button, in portrait, landscape
 * and RTL; and the list starting at the selected option, as `ListView.setSelection`.
 *
 * The legacy dialog is built on an AppCompat activity, whose layout inflater turns the item layout's `CheckedTextView` into
 * `AppCompatCheckedTextView` with its `drawableStartCompat` radio button, as in the app.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
class SimSingleChoiceDialogTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `single choice dialog without a title or buttons has the legacy box, rows and dim`() {
        assertMatchesLegacy(title = null, dismiss = null)
    }

    @Test
    fun `single choice dialog with a title has the legacy title and list padding`() {
        assertMatchesLegacy(title = TITLE, dismiss = null)
    }

    @Test
    fun `single choice dialog with a dismiss button has the legacy button bar`() {
        assertMatchesLegacy(title = null, dismiss = DISMISS)
    }

    @Test
    fun `single choice dialog with a title and a dismiss button has the legacy layout`() {
        assertMatchesLegacy(title = TITLE, dismiss = DISMISS)
    }

    @Test
    @Config(qualifiers = "w851dp-h393dp-land-xxhdpi")
    fun `single choice dialog has the legacy box in landscape`() {
        assertMatchesLegacy(title = null, dismiss = null)
    }

    // An option that does not fit on one line wraps; its row is as tall as its text and the radio button is centred on it
    @Test
    fun `a long option wraps over as many lines as the legacy row`() {
        assertMatchesLegacy(title = null, dismiss = null, options = listOf(LONG_OPTION, "B"), selected = -1)
    }

    // More options than fit: the card is at most the window's height minus the 80dp insets and the list scrolls
    @Test
    fun `many options scroll inside a card as tall as the legacy one`() {
        assertMatchesLegacy(title = null, dismiss = null, options = MANY_OPTIONS, selected = 0, compareRows = 5)
    }

    // RTL: the radio button and the text start at the right, mirrored as the legacy `CheckedTextView` with its start drawable
    @Test
    @Config(qualifiers = "ar-ldrtl-w393dp-h851dp-port-xxhdpi")
    fun `single choice dialog mirrors the legacy rows in RTL`() {
        // The app declares `android:supportsRtl="true"` (`:id` manifest); the test application does not
        composeTestRule.activity.applicationInfo.flags = composeTestRule.activity.applicationInfo.flags or ApplicationInfo.FLAG_SUPPORTS_RTL
        assertMatchesLegacy(title = null, dismiss = DISMISS, expectRtl = true)
    }

    // `ListView.setSelection(checkedItem)`: a long list opens at the selected option
    @Test
    fun `a long list starts at the selected option`() {
        setDialog(options = MANY_OPTIONS, selected = 20)

        composeTestRule.onNodeWithTag(option(20)).assertIsDisplayed().assertIsSelected()
        composeTestRule.onNodeWithTag(option(0)).assertDoesNotExist()
    }

    // `btn_radio_on_mtrl` / `btn_radio_off_mtrl` in 32dp: a 2dp ring of radius 9dp, a 5dp dot when checked; orange
    // (`colorControlActivated`) when checked, 54% black (`colorControlNormal`) otherwise
    @Test
    fun `radio buttons are the legacy AppCompat radio buttons`() {
        setDialog(options = OPTIONS, selected = 0)

        val density = composeTestRule.density.density
        val orange = Color(0xFFFF7C00)
        val grey = Color.Black.copy(alpha = 0.54f).compositeOver(Color.White)
        listOf(0 to orange, 1 to grey).forEach { (index, colour) ->
            val row = composeTestRule.onNodeWithTag(option(index)).captureToImage().toPixelMap()
            // The radio button's centre: 20dp + 16dp from the start, in the middle of the row
            val cx = (36 * density).toInt()
            val cy = row.height / 2
            // The middle of the 2dp ring (radius 9dp) is fully covered: the exact colour
            val ring = row[cx + (9 * density).toInt(), cy]
            assertThat(ring.isCloseTo(colour, tolerance = 3)).isTrue()
            assertThat(row[cx + (6.5f * density).toInt(), cy]).isEqualTo(Color.White)
            assertThat(row[cx + (11 * density).toInt(), cy]).isEqualTo(Color.White)
            if (index == 0) {
                assertThat(row[cx, cy].isCloseTo(orange, tolerance = 2)).isTrue()
                assertThat(row[cx + (4 * density).toInt(), cy].isCloseTo(orange, tolerance = 2)).isTrue()
            } else {
                assertThat(row[cx, cy]).isEqualTo(Color.White)
            }
        }
    }

    @Test
    fun `options report their selection and a pick reports its index`() {
        var picked = -1
        setDialog(options = OPTIONS, selected = 1, onSelect = { picked = it })

        composeTestRule.onNodeWithTag(option(1)).assertIsSelected()
        composeTestRule.onNodeWithTag(option(0)).assertIsNotSelected()
        composeTestRule.onNodeWithTag(option(2)).performClick()

        assertThat(picked).isEqualTo(2)
    }

    // As the legacy `Window.setTitle`: the pane is announced by its title, or as a dialog without one
    @Test
    fun `pane title is the title, or Dialog without one`() {
        setDialog(options = OPTIONS, selected = 0, title = null)
        composeTestRule.onNodeWithTag(DIALOG).assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Dialog"))
    }

    @Test
    fun `pane title is the title when there is one`() {
        setDialog(options = OPTIONS, selected = 0, title = TITLE)
        composeTestRule.onNodeWithTag(DIALOG).assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, TITLE))
    }

    @Test
    fun `dismiss button reports the dismissal`() {
        var dismissed = 0
        setDialog(options = OPTIONS, selected = 0, dismiss = DISMISS, onDismissRequest = { dismissed++ })

        composeTestRule.onNodeWithTag(DISMISS_BUTTON).performClick()

        assertThat(dismissed).isEqualTo(1)
    }

    private fun assertMatchesLegacy(
        title: String?,
        dismiss: String?,
        options: List<String> = OPTIONS,
        selected: Int = 0,
        expectRtl: Boolean = false,
        compareRows: Int = options.size,
    ) {
        val legacy = showLegacy(title = title, dismiss = dismiss, options = options, selected = selected)
        check(legacy.isRtl == expectRtl) { "Legacy dialog layout direction is not the expected one" }
        setDialog(
            options = options,
            selected = selected,
            title = title,
            dismiss = dismiss,
            layoutDirection = if (expectRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        )

        val card = composeTestRule.onNodeWithTag(DIALOG).fetchSemanticsNode().boundsInRoot
        assertThat(card.width).isWithin(1f).of(legacy.card.width().toFloat())
        assertThat(card.height).isWithin(1f).of(legacy.card.height().toFloat())
        (0 until compareRows).forEach { index ->
            val row = composeTestRule.onNodeWithTag(option(index)).fetchSemanticsNode().boundsInRoot
            val legacyRow = legacy.rows[index]
            assertThat(row.top - card.top).isWithin(1f).of((legacyRow.top - legacy.card.top).toFloat())
            assertThat(row.height).isWithin(1f).of(legacyRow.height().toFloat())
            assertThat(row.left - card.left).isWithin(1f).of((legacyRow.left - legacy.card.left).toFloat())
            assertThat(row.width).isWithin(1f).of(legacyRow.width().toFloat())
            // The text starts after the radio button: 20dp + 32dp + 20dp from the start edge
            val text = composeTestRule.onNodeWithText(options[index], useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            if (expectRtl) {
                assertThat(card.right - text.right).isWithin(1f).of((legacy.card.right - legacy.textStarts[index]).toFloat())
            } else {
                assertThat(text.left - card.left).isWithin(1f).of((legacy.textStarts[index] - legacy.card.left).toFloat())
            }
            val layout = textLayout(options[index])
            assertThat(layout.lineCount).isEqualTo(legacy.lineCounts[index])
            assertThat(fontSizePx(layout)).isWithin(0.5f).of(legacy.textSize)
            assertThat(
                layout.layoutInput.style.color
                    .toArgb(),
            ).isEqualTo(legacy.textColor)
        }
        if (title != null) {
            val titleNode = composeTestRule.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
            val legacyTitle = checkNotNull(legacy.title)
            assertThat(titleNode.top - card.top).isWithin(1f).of((legacyTitle.top - legacy.card.top).toFloat())
            assertThat(titleNode.left - card.left).isWithin(1f).of((legacyTitle.left - legacy.card.left).toFloat())
        }
        if (dismiss != null) {
            val button = composeTestRule.onNodeWithTag(DISMISS_BUTTON).fetchSemanticsNode().boundsInRoot
            val legacyButton = checkNotNull(legacy.dismiss)
            assertThat(button.width).isWithin(1f).of(legacyButton.width().toFloat())
            assertThat(button.bottom - card.top).isWithin(1f).of((legacyButton.bottom - legacy.card.top).toFloat())
            assertThat(button.left - card.left).isWithin(1f).of((legacyButton.left - legacy.card.left).toFloat())
        }
        val window = checkNotNull(ShadowDialog.getLatestDialog()).window!!
        assertThat(window.attributes.dimAmount).isEqualTo(legacy.dim)
    }

    private fun setDialog(
        options: List<String>,
        selected: Int,
        title: String? = null,
        dismiss: String? = null,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        onSelect: (Int) -> Unit = {},
        onDismissRequest: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            // In the app an RTL screen's composition is RTL, and the dialog takes its layout direction
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                SimTheme {
                    SimSingleChoiceDialog(
                        title = title,
                        options = options,
                        selectedIndex = selected,
                        onSelect = onSelect,
                        onDismissRequest = onDismissRequest,
                        modifier = Modifier.testTag(DIALOG),
                        dismissText = dismiss,
                        optionTestTag = ::option,
                        dismissTestTag = DISMISS_BUTTON,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    // The legacy dialog on an AppCompat activity under Theme.Simprints; its card, rows, texts and buttons in window pixels
    private fun showLegacy(
        title: String?,
        dismiss: String?,
        options: List<String>,
        selected: Int,
    ): LegacyDialog {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(IDR.style.Theme_Simprints)
        controller.setup()
        try {
            val dialog = MaterialAlertDialogBuilder(ContextThemeWrapper(controller.get(), IDR.style.Theme_Simprints))
                .apply { if (title != null) setTitle(title) }
                .setSingleChoiceItems(options.toTypedArray(), selected) { _, _ -> }
                .apply { if (dismiss != null) setNegativeButton(dismiss) { _, _ -> } }
                .show()
            shadowOf(Looper.getMainLooper()).idle()
            return LegacyDialog(dialog).also { dialog.dismiss() }
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private class LegacyDialog(
        dialog: AlertDialog,
    ) {
        val card = checkNotNull(dialog.boundsOf(dialog.findViewById(AppCompatR.id.parentPanel)))
        val title = dialog.boundsOf(dialog.findViewById(AppCompatR.id.alertTitle))
        val dismiss = dialog.boundsOf(dialog.findViewById(android.R.id.button2))
        private val items = (0 until dialog.listView.childCount).map { dialog.listView.getChildAt(it) as CheckedTextView }
        val rows = items.map { checkNotNull(dialog.boundsOf(it)) }
        val isRtl = items.first().layoutDirection == View.LAYOUT_DIRECTION_RTL
        val textStarts = items.map { item ->
            val bounds = checkNotNull(dialog.boundsOf(item))
            val drawable = checkNotNull(item.compoundDrawablesRelative[0]) { "The legacy row has no radio button" }
            val start = item.paddingStart + drawable.intrinsicWidth + item.compoundDrawablePadding
            if (isRtl) bounds.right - start else bounds.left + start
        }
        val lineCounts = items.map { it.lineCount }
        val textSize = items.first().textSize
        val textColor = items.first().currentTextColor
        val dim = dialog.window!!.attributes.dimAmount

        private companion object {
            fun android.app.Dialog.boundsOf(view: View?): Rect? {
                if (view == null || !view.isShown) return null
                val location = IntArray(2).also(view::getLocationInWindow)
                return Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
            }
        }
    }

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule
            .onNodeWithText(text, useUnmergedTree = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return results.single()
    }

    private fun fontSizePx(text: TextLayoutResult): Float = with(composeTestRule.density) {
        text.layoutInput.style.fontSize
            .toPx()
    }

    private fun Color.isCloseTo(
        other: Color,
        tolerance: Int,
    ): Boolean = listOf(red - other.red, green - other.green, blue - other.blue).all { kotlin.math.abs(it) * 255 <= tolerance }

    @Suppress("unused")
    private fun ComposeRect.describe() = "($left, $top - $right, $bottom)"

    private companion object {
        const val DIALOG = "screen_lbl_dialog"
        const val DISMISS_BUTTON = "screen_btn_cancel"
        const val TITLE = "Language"
        const val DISMISS = "Cancel"
        const val LONG_OPTION = "A very long language name that does not fit on a single line of the dialog at all"
        val OPTIONS = listOf("English", "Amharic", "French", "Afan Oromo")
        val MANY_OPTIONS = List(30) { "Language $it" }

        fun option(index: Int) = "screen_item_$index"
    }
}
