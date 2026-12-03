package com.simprints.infra.composecommon.components

import android.graphics.Rect
import android.os.Bundle
import android.os.Looper
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/**
 * The preference components against real AndroidX Preference 1.2 rows in a `PreferenceFragmentCompat` under Theme.Simprints (the
 * dashboard Settings screen, PR-7): row heights, the title and summary positions, the reserved icon frame (from sw360dp), the category
 * spacing, text sizes, letter spacing and colours, line counts, and the divider AndroidX draws above a category that follows a
 * preference.
 *
 * Robolectric renders 14sp text with its fallback font 1px shorter per line in Compose than in a `TextView` (the accepted dashboard
 * Q4 category), so heights and positions below a 14sp line allow 1px per such line.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
class SimPreferenceMetricsTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `preference rows and categories have the legacy metrics`() {
        assertMatchesLegacy(expectedTextStartDp = 72f)
    }

    // Below sw360dp AndroidX does not reserve the icon frame (`config_materialPreferenceIconSpaceReserved`): texts start 16dp in
    @Test
    @Config(qualifiers = "w320dp-h640dp-port-xxhdpi")
    fun `rows on a small screen do not reserve the icon frame`() {
        assertMatchesLegacy(expectedTextStartDp = 16f)
    }

    // Title 16sp and summary 14sp without letter spacing, in `simprints_text_black` and `?android:attr/textColorSecondary` (54%
    // black); the category title 14sp without letter spacing in `simprints_text_orange`
    @Test
    fun `texts have the legacy sizes, letter spacing and colours`() {
        val legacy = showLegacy()
        setRows()

        listOf(
            TITLE to legacy.texts.getValue(TITLE),
            SUMMARY to legacy.texts.getValue(SUMMARY),
            CATEGORY to legacy.texts.getValue(CATEGORY),
        ).forEach { (text, view) ->
            val layout = textLayout(text)
            assertThat(
                with(composeTestRule.density) {
                    layout.layoutInput.style.fontSize
                        .toPx()
                },
            ).isWithin(0.5f).of(view.textSize)
            assertThat(layout.layoutInput.style.letterSpacing.value).isEqualTo(view.letterSpacing)
            assertThat(
                layout.layoutInput.style.color
                    .toArgb(),
            ).isEqualTo(view.currentTextColor)
        }
    }

    // `preference_list_divider_material`: 1dp (whole pixels: 3 at 2.75 px/dp, as the drawable's intrinsic height) of 12% black above a
    // category that follows a preference, drawn inside its top margin; none above the first category
    @Test
    @Config(qualifiers = "w393dp-h851dp-port-440dpi")
    fun `a divider is drawn above a category that follows a preference only`() {
        setRows()

        val outline = Color.Black.copy(alpha = 0.12f).compositeOver(Color.White)
        val second = composeTestRule.onNodeWithTag(ROW_SECOND_CATEGORY).captureToImage().toPixelMap()
        val first = composeTestRule.onNodeWithTag(ROW_CATEGORY).captureToImage().toPixelMap()
        (0 until 3).forEach { y -> assertThat(second[second.width / 2, y]).isEqualTo(outline) }
        assertThat(second[second.width / 2, 3]).isEqualTo(Color.White)
        assertThat(first[first.width / 2, 0]).isEqualTo(Color.White)
    }

    // From sw600dp `?android:attr/listPreferredItemPaddingStart` / `End` are 24dp: texts start 24dp + 56dp in
    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun `rows on a tablet have the themed side padding`() {
        assertMatchesLegacy(expectedTextStartDp = 80f)
    }

    // `PreferenceCategory` marks its row as an accessibility heading
    @Test
    fun `categories are headings`() {
        setRows()

        composeTestRule.onNodeWithTag(ROW_CATEGORY).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeTestRule.onNodeWithTag(ROW_PLAIN).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Heading))
    }

    private fun assertMatchesLegacy(expectedTextStartDp: Float) {
        val legacy = showLegacy()
        setRows()
        val density = composeTestRule.density.density

        // Row heights; a 14sp line is 1px shorter in Compose (Q4)
        ROWS.forEachIndexed { index, (tag, body2Lines) ->
            val row = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            val legacyHeight = legacy.rows[index].height() + legacy.marginsTop[index]
            assertThat(row.height).isWithin(1f + body2Lines).of(legacyHeight.toFloat())
        }
        // Texts: start, and offset from the top of their row (the category's top margin included)
        legacy.texts.forEach { (text, view) ->
            val node = composeTestRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val rowIndex = legacy.rowOf.getValue(text)
            val rowTop = composeTestRule
                .onNodeWithTag(ROWS[rowIndex].first)
                .fetchSemanticsNode()
                .boundsInRoot.top
            val legacyBounds = legacy.textBounds.getValue(text)
            val legacyRowTop = legacy.rows[rowIndex].top - legacy.marginsTop[rowIndex]
            assertThat(textStart(text, node.left)).isWithin(1f).of(legacyBounds.left.toFloat())
            assertThat(textStart(text, node.left) / density).isWithin(0.5f).of(expectedTextStartDp)
            // Nothing 14sp is above a text inside its own row (the title is 16sp)
            assertThat(textTop(text, node.top) - rowTop).isWithin(1f).of((legacyBounds.top - legacyRowTop).toFloat())
            assertThat(textLayout(text).lineCount).isEqualTo(view.lineCount)
        }
    }

    private fun setRows() {
        composeTestRule.setContent {
            // The app theme, as the screens run with (the side padding is `?android:attr/listPreferredItemPaddingStart` of the theme)
            val appThemed = ContextThemeWrapper(LocalContext.current, IDR.style.Theme_Simprints)
            CompositionLocalProvider(LocalContext provides appThemed) { Rows() }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun Rows() {
        SimTheme {
            Column(modifier = Modifier.fillMaxWidth().background(SimTheme.colors.background)) {
                SimPreferenceCategory(CATEGORY, modifier = Modifier.testTag(ROW_CATEGORY))
                SimPreferenceItem(title = TITLE, summary = SUMMARY, onClick = {}, modifier = Modifier.testTag(ROW_PLAIN))
                SimPreferenceItem(title = LONG_TITLE, summary = LONG_SUMMARY, onClick = {}, modifier = Modifier.testTag(ROW_LONG))
                SimPreferenceCategory(SECOND_CATEGORY, dividerAbove = true, modifier = Modifier.testTag(ROW_SECOND_CATEGORY))
                SimPreferenceItem(title = SHORT_TITLE, onClick = {}, modifier = Modifier.testTag(ROW_SHORT))
            }
        }
    }

    // Compose text nodes of the categories include their padding; the text itself starts and ends inside it
    private fun textStart(
        text: String,
        nodeLeft: Float,
    ): Float = if (text in CATEGORIES) nodeLeft + categoryTextOffset().first else nodeLeft

    private fun textTop(
        text: String,
        nodeTop: Float,
    ): Float = if (text in CATEGORIES) nodeTop + categoryTextOffset().second else nodeTop

    // Start padding and top margin + padding of a category's text inside its node
    private fun categoryTextOffset(): Pair<Float, Float> {
        val node = composeTestRule.onNodeWithText(CATEGORY, useUnmergedTree = true).fetchSemanticsNode()
        val layout = textLayout(CATEGORY)
        val horizontal = node.size.width - layout.size.width
        val vertical = node.size.height - layout.size.height
        // The text fills the width minus the start and the themed end padding; above it the 16dp margin and the 8dp padding
        val density = composeTestRule.density.density
        val value = TypedValue()
        ContextThemeWrapper(composeTestRule.activity, IDR.style.Theme_Simprints)
            .theme
            .resolveAttribute(android.R.attr.listPreferredItemPaddingEnd, value, true)
        val endPadding = TypedValue.complexToFloat(value.data) * density
        return (horizontal - endPadding) to (vertical - 8 * density)
    }

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule
            .onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return results.single()
    }

    private fun showLegacy(): LegacyRows {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(IDR.style.Theme_Simprints)
        controller.setup()
        try {
            val fragment = LegacyPreferences()
            controller
                .get()
                .supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
            shadowOf(Looper.getMainLooper()).idle()
            return LegacyRows(fragment.listView)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    // The legacy rows (in window pixels), their texts and the category top margins
    private class LegacyRows(
        list: RecyclerView,
    ) {
        private val views = (0 until list.childCount).map { list.getChildAt(it) }
        val rows = views.map { it.boundsInWindow() }
        val marginsTop = views.map { (it.layoutParams as RecyclerView.LayoutParams).topMargin }
        val texts = mutableMapOf<String, TextView>()
        val rowOf = mutableMapOf<String, Int>()

        // Read while the legacy activity is shown (a detached view has no window location)
        val textBounds = mutableMapOf<String, Rect>()

        init {
            views.forEachIndexed { index, row ->
                listOf(android.R.id.title, android.R.id.summary)
                    .mapNotNull { row.findViewById<TextView>(it)?.takeIf { view -> view.isShown && view.text.isNotEmpty() } }
                    .forEach { view ->
                        texts[view.text.toString()] = view
                        rowOf[view.text.toString()] = index
                        textBounds[view.text.toString()] = view.boundsInWindow()
                    }
            }
        }
    }

    class LegacyPreferences : PreferenceFragmentCompat() {
        override fun onCreatePreferences(
            savedInstanceState: Bundle?,
            rootKey: String?,
        ) {
            val context = preferenceManager.context
            val screen = preferenceManager.createPreferenceScreen(context)
            preferenceScreen = screen
            val category = PreferenceCategory(context).apply { title = CATEGORY }
            screen.addPreference(category)
            category.addPreference(
                Preference(context).apply {
                    title = TITLE
                    summary = SUMMARY
                },
            )
            category.addPreference(
                Preference(context).apply {
                    title = LONG_TITLE
                    summary = LONG_SUMMARY
                },
            )
            val second = PreferenceCategory(context).apply { title = SECOND_CATEGORY }
            screen.addPreference(second)
            second.addPreference(Preference(context).apply { title = SHORT_TITLE })
        }
    }

    private companion object {
        const val CATEGORY = "GENERAL"
        const val SECOND_CATEGORY = "APP DETAILS"
        val CATEGORIES = setOf(CATEGORY, SECOND_CATEGORY)
        const val TITLE = "Sync Information"
        const val SUMMARY = "Further details on sync"
        const val LONG_TITLE = "A preference title long enough to wrap over two lines of the row"
        const val LONG_SUMMARY = "Refresh device and project configuration\nLast updated: 5 minutes ago"
        const val SHORT_TITLE = "About"

        const val ROW_CATEGORY = "row_category"
        const val ROW_PLAIN = "row_plain"
        const val ROW_LONG = "row_long"
        const val ROW_SECOND_CATEGORY = "row_second_category"
        const val ROW_SHORT = "row_short"

        // Row tag and its number of 14sp lines (categories: one; summaries: their lines)
        val ROWS = listOf(ROW_CATEGORY to 1, ROW_PLAIN to 1, ROW_LONG to 3, ROW_SECOND_CATEGORY to 1, ROW_SHORT to 0)

        fun View.boundsInWindow(): Rect {
            val location = IntArray(2).also(::getLocationInWindow)
            return Rect(location[0], location[1], location[0] + width, location[1] + height)
        }
    }
}
