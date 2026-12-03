package com.simprints.feature.dashboard.compose

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import org.robolectric.shadows.ShadowDialog

/**
 * Helpers of the dashboard Compose screen tests that read the test's activity rule: a test implements this interface and overrides
 * [composeTestRule] with its `@get:Rule` property.
 */
interface ComposeTestRuleHelpers {
    val composeTestRule: AndroidComposeTestRule<*, out ComponentActivity>

    /** The bounds of the node tagged [tag], in dp, unclipped by its parents. */
    fun bounds(tag: String): DpRect = composeTestRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    /** A string of the test activity, unformatted. */
    fun string(
        @StringRes id: Int,
    ): String = composeTestRule.activity.getString(id)

    /** A string of the test activity, formatted with [args]. */
    fun string(
        @StringRes id: Int,
        vararg args: Any,
    ): String = composeTestRule.activity.getString(id, *args)
}

/** Asserts that [actual] is [expected] within [tolerance] dp (layout positions are rounded to whole pixels). */
internal fun assertDp(
    actual: Dp,
    expected: Dp,
    tolerance: Float = 0.75f,
) {
    assertThat(actual.value).isWithin(tolerance).of(expected.value)
}

/** Matches a node that exposes its test tags as resource IDs (a dialog or popup window's root, for Appium). */
internal fun exposesTagsAsResourceIds() = SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)

/**
 * Taps above and left of the latest dialog's window (the dimmed screen around it), as the platform reports such a touch: a down
 * and an up event at (-50, -50) of the dialog window (Robolectric).
 */
internal fun touchOutsideDialog() {
    val dialog = checkNotNull(ShadowDialog.getLatestDialog()) { "No dialog shown" }
    val time = SystemClock.uptimeMillis()
    listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
        val event = MotionEvent.obtain(time, time, action, -50f, -50f, 0)
        dialog.dispatchTouchEvent(event)
        event.recycle()
    }
}

/** Asserts that each of [flows] (a route's state, effects and unlock flows) has [expected] collectors. */
internal fun assertCollectors(
    expected: Int,
    vararg flows: MutableSharedFlow<*>,
) {
    flows.forEach { flow -> assertThat(flow.subscriptionCount.value).isEqualTo(expected) }
}
