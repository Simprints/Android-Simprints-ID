package com.simprints.infra.composecommon.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Bundle
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import kotlin.math.abs
import android.graphics.Color as AndroidColor
import com.simprints.infra.resources.R as IDR

/**
 * The switch of `SimSwitchPreference` is the legacy `SwitchCompat` of `SwitchPreferenceCompat` (`preference_widget_switch_compat`
 * under Theme.Simprints, dashboard PR-7): its position and size in the row against a real AndroidX row, its checked and enabled state,
 * and that it is drawn only (the row takes the taps, focus and accessibility, as the legacy row whose switch is neither clickable nor
 * focusable).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
class SimSwitchPreferenceTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private var checked by mutableStateOf(false)
    private var enabled by mutableStateOf(true)
    private val changes = mutableListOf<Boolean>()

    @Test
    fun `switch has the legacy widget's position and size in the row`() {
        val legacy = showLegacy()
        setRow()

        val row = composeTestRule.onNodeWithTag(ROW).fetchSemanticsNode().boundsInRoot
        val switch = composeSwitch().boundsInWindow()
        assertThat(row.height).isWithin(1f + SUMMARY_LINES).of(legacy.row.height().toFloat())
        assertThat(switch.width()).isEqualTo(legacy.switch.width())
        assertThat(switch.height()).isEqualTo(legacy.switch.height())
        assertThat(row.right - switch.right).isWithin(1f).of((legacy.row.right - legacy.switch.right).toFloat())
        assertThat(switch.exactCenterY() - row.center.y).isWithin(1f).of(legacy.switch.exactCenterY() - legacy.row.exactCenterY())
        // The texts end where the widget frame starts (its 16dp start padding): the wrapped summary is as wide as the legacy one
        val summary = composeTestRule.onNodeWithText(SUMMARY, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(summary.right - row.left).isWithin(1f).of((legacy.summary.right - legacy.row.left).toFloat())
    }

    // Tablets: the row's themed end padding (24dp from sw600dp) places the switch as the legacy widget frame
    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun `switch has the legacy widget's position and size in the row on a tablet`() {
        `switch has the legacy widget's position and size in the row`()
    }

    // The thumb and track are drawn as the legacy row draws them, tints included, off and on (also when the host is not an AppCompat
    // activity, as here)
    @Test
    fun `switch pixels are the legacy switch's, off and on`() {
        listOf(false, true).forEach { isOn ->
            val legacy = legacySwitchPixels(isOn)
            checked = isOn
            if (!isOn) setRow()
            composeTestRule.waitForIdle()
            // Let the switch's toggle animation (a View animator, 250ms) finish
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            composeTestRule.waitForIdle()
            val switch = composeSwitch().boundsInWindow()
            val row = composeTestRule.onNodeWithTag(ROW).fetchSemanticsNode().boundsInRoot
            val image = composeTestRule.onNodeWithTag(ROW).captureToImage().asAndroidBitmap()
            val left = switch.left - row.left.toInt()
            val top = switch.top - row.top.toInt()
            // Each legacy pixel against the closest of the Compose pixels within 1px (the row's top is not on a whole pixel)
            var maxDelta = 0
            (0 until legacy.width).forEach { x ->
                (0 until legacy.height).forEach { y ->
                    val a = legacy.getPixel(x, y)
                    val closest = (-1..1).flatMap { dx -> (-1..1).map { dy -> dx to dy } }.minOf { (dx, dy) ->
                        val b = image.getPixel((left + x + dx).coerceIn(0, image.width - 1), (top + y + dy).coerceIn(0, image.height - 1))
                        maxOf(
                            abs(AndroidColor.red(a) - AndroidColor.red(b)),
                            abs(AndroidColor.green(a) - AndroidColor.green(b)),
                            abs(AndroidColor.blue(a) - AndroidColor.blue(b)),
                        )
                    }
                    maxDelta = maxOf(maxDelta, closest)
                }
            }
            // The legacy switch is drawn on a software canvas here and the Compose one through the window's renderer: the scaled thumb
            // and track 9-patches are filtered slightly differently at their edges (measured up to 17); the flat areas match to 1
            assertWithMessage("on=$isOn").that(maxDelta).isAtMost(MAX_RENDERING_DELTA)
        }
    }

    // AppCompat tints the switch drawables only once its drawable manager is set up (an AppCompat activity does it). A sandbox of
    // its own (no other test runs at this API level), so nothing AppCompat ran before; and a host theme that is not Theme.Simprints (a
    // preview or another host): the switch still has the legacy look, as the component sets both up itself
    @Test
    @Config(sdk = [36])
    fun `switch is tinted when no AppCompat activity ran before`() {
        setRow(appTheme = false)

        val switch = composeSwitch().boundsInWindow()
        val row = composeTestRule.onNodeWithTag(ROW).fetchSemanticsNode().boundsInRoot
        val image = composeTestRule.onNodeWithTag(ROW).captureToImage().asAndroidBitmap()
        val y = (switch.exactCenterY() - row.top).toInt()
        val density = composeTestRule.density.density
        // Unchecked: the thumb `switch_thumb_normal_material_light` at the start, the track 30% black after it
        val thumb = image.getPixel((switch.left - row.left + 16 * density).toInt(), y)
        val track = image.getPixel((switch.left - row.left + 32 * density).toInt(), y)
        assertThat(AndroidColor.red(thumb)).isWithin(3).of(237)
        assertThat(AndroidColor.red(track)).isWithin(3).of(178)
    }

    @Test
    fun `switch is the legacy SwitchCompat drawn only, with the state of the row`() {
        setRow()

        val switch = composeSwitch()
        assertThat(switch.isChecked).isFalse()
        assertThat(switch.isEnabled).isTrue()
        assertThat(switch.isClickable).isFalse()
        assertThat(switch.isFocusable).isFalse()
        assertThat(switch.background).isNull()
        assertThat(switch.importantForAccessibility).isEqualTo(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)

        checked = true
        enabled = false
        composeTestRule.waitForIdle()
        assertThat(switch.isChecked).isTrue()
        assertThat(switch.isEnabled).isFalse()
    }

    // A tap on the switch is a tap on the row: one change, with the new value; the row is the one toggleable node
    @Test
    fun `a tap on the switch toggles the row once`() {
        setRow()
        val switch = composeSwitch().boundsInWindow()
        val row = composeTestRule.onNodeWithTag(ROW).fetchSemanticsNode().boundsInRoot

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            click(
                androidx.compose.ui.geometry
                    .Offset(switch.exactCenterX() - row.left, switch.exactCenterY() - row.top),
            )
        }
        composeTestRule.waitForIdle()

        assertThat(changes).containsExactly(true)
        composeTestRule.onNodeWithTag(ROW).assertIsOn()
        composeTestRule.onNodeWithTag(ROW).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        composeTestRule
            .onNode(hasAnyAncestor(hasTestTag(ROW)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))
            .assertDoesNotExist()
    }

    @Test
    fun `a disabled row does not toggle`() {
        enabled = false
        setRow()

        composeTestRule.onNodeWithTag(ROW).performTouchInput { click() }
        composeTestRule.waitForIdle()

        assertThat(changes).isEmpty()
        composeTestRule.onNodeWithTag(ROW).assertIsOff()
    }

    private fun setRow(appTheme: Boolean = true) {
        composeTestRule.setContent {
            // The app theme, as the screens run with (the side padding is `?android:attr/listPreferredItemPaddingStart` of the theme);
            // without it, the test activity's own (non-AppCompat) theme
            val context = LocalContext.current
            val host = if (appTheme) ContextThemeWrapper(context, IDR.style.Theme_Simprints) else context
            CompositionLocalProvider(LocalContext provides host) {
                SimTheme {
                    Column(modifier = Modifier.background(SimTheme.colors.background)) {
                        SimSwitchPreference(
                            title = TITLE,
                            summary = SUMMARY,
                            checked = checked,
                            enabled = enabled,
                            onCheckedChange = {
                                changes += it
                                checked = it
                            },
                            modifier = Modifier.testTag(ROW),
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun composeSwitch(): SwitchCompat = checkNotNull(
        composeTestRule.activity.window.decorView
            .findSwitch(),
    )

    private fun showLegacy(): LegacyRow {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(IDR.style.Theme_Simprints)
        controller.setup()
        try {
            val fragment = LegacySwitchPreference()
            controller
                .get()
                .supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
            shadowOf(Looper.getMainLooper()).idle()
            val row = fragment.listView.getChildAt(0)
            return LegacyRow(
                row = row.boundsInWindow(),
                switch = checkNotNull(row.findSwitch()).boundsInWindow(),
                summary = row.findViewById<View>(android.R.id.summary).boundsInWindow(),
            )
        } finally {
            controller.pause().stop().destroy()
        }
    }

    // The legacy row's switch, settled (no toggle animation), drawn on the white background
    private fun legacySwitchPixels(isOn: Boolean): Bitmap {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(IDR.style.Theme_Simprints)
        controller.setup()
        try {
            val fragment = LegacySwitchPreference()
            controller
                .get()
                .supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
            shadowOf(Looper.getMainLooper()).idle()
            (fragment.preferenceScreen.getPreference(0) as SwitchPreferenceCompat).isChecked = isOn
            shadowOf(Looper.getMainLooper()).idle()
            val switch = checkNotNull(fragment.listView.getChildAt(0).findSwitch())
            switch.jumpDrawablesToCurrentState()
            return Bitmap.createBitmap(switch.width, switch.height, Bitmap.Config.ARGB_8888).also { bitmap ->
                val canvas = Canvas(bitmap)
                canvas.drawColor(AndroidColor.WHITE)
                switch.draw(canvas)
            }
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private class LegacyRow(
        val row: Rect,
        val switch: Rect,
        val summary: Rect,
    )

    class LegacySwitchPreference : PreferenceFragmentCompat() {
        override fun onCreatePreferences(
            savedInstanceState: Bundle?,
            rootKey: String?,
        ) {
            val context = preferenceManager.context
            preferenceScreen = preferenceManager.createPreferenceScreen(context).apply {
                addPreference(
                    SwitchPreferenceCompat(context).apply {
                        isPersistent = false
                        title = TITLE
                        summary = SUMMARY
                    },
                )
            }
        }
    }

    private companion object {
        const val ROW = "row_switch"
        const val TITLE = "Audio Alert"
        const val SUMMARY = "Audio alerts for scan completion, prompting the user to remove the subject’s finger from the scanner."
        const val SUMMARY_LINES = 3
        const val MAX_RENDERING_DELTA = 24

        fun View.findSwitch(): SwitchCompat? = when (this) {
            is SwitchCompat -> this
            is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).findSwitch() }
            else -> null
        }

        fun View.boundsInWindow(): Rect {
            val location = IntArray(2).also(::getLocationInWindow)
            return Rect(location[0], location[1], location[0] + width, location[1] + height)
        }
    }
}
