package com.simprints.infra.composecommon.components

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Behaviour of the `SimTopAppBar` overflow popup (a custom `Popup`, not a Material 3 `DropdownMenu`): back and a touch outside
 * close it without picking an entry, as the AppCompat overflow popup; it is announced as a popup; in RTL it opens at the start
 * edge, inside the window.
 */
@RunWith(AndroidJUnit4::class)
class SimTopAppBarOverflowTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private var clicks = 0

    @Test
    fun `back closes the menu without finishing the activity or picking an entry`() {
        openMenu()

        Espresso.pressBackUnconditionally()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ITEM).assertDoesNotExist()
        assertThat(composeTestRule.activity.isFinishing).isFalse()
        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun `a touch outside closes the menu without picking an entry`() {
        openMenu()
        val popupRoot = popupRoot()
        val now = SystemClock.uptimeMillis()

        composeTestRule.runOnUiThread {
            popupRoot.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, -10f, -10f, 0))
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ITEM).assertDoesNotExist()
        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun `menu is a popup for accessibility and its entries are clickable`() {
        openMenu()

        composeTestRule.onNode(isPopup()).assertExists()
        composeTestRule.onNodeWithTag(ITEM).assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).performClick()

        assertThat(clicks).isEqualTo(1)
        composeTestRule.onNodeWithTag(ITEM).assertDoesNotExist()
    }

    @Test
    fun `in RTL the overflow button and the menu are at the start edge, inside the window`() {
        openMenu(rtl = true)

        val bar = composeTestRule.onNodeWithTag(BAR).fetchSemanticsNode()
        val button = composeTestRule.onNodeWithTag(MENU_BUTTON).fetchSemanticsNode()
        val item = composeTestRule.onNodeWithTag(ITEM).fetchSemanticsNode()
        assertThat(button.boundsInWindow.left).isAtMost(1f)
        // Mirrored AppCompat placement: 4dp in from the button's start (left in RTL) edge, so 4dp from the bar's left edge
        val inset = with(composeTestRule.density) { LEGACY_POPUP_INSET.toPx() }
        assertThat(item.positionOnScreen.x - bar.positionOnScreen.x).isWithin(1f).of(inset)
        assertThat(item.positionOnScreen.x).isLessThan(bar.boundsInWindow.width / 2)
    }

    private fun openMenu(rtl: Boolean = false) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                SimTheme {
                    Box {
                        SimTopAppBar(
                            title = "Dashboard",
                            modifier = Modifier.testTag(BAR),
                            overflowActions = listOf(SimMenuAction("Settings", { clicks++ }, testTag = ITEM)),
                            overflowIconTestTag = MENU_BUTTON,
                        )
                    }
                }
            }
        }
        composeTestRule.onNodeWithTag(MENU_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ITEM).assertIsDisplayed()
    }

    // The popup's own window root (Robolectric keeps every window view in WindowManagerGlobal)
    @Suppress("UNCHECKED_CAST")
    private fun popupRoot(): View {
        val globalClass = Class.forName("android.view.WindowManagerGlobal")
        val global = globalClass.getMethod("getInstance").invoke(null)
        val views = globalClass.getDeclaredField("mViews").apply { isAccessible = true }.get(global) as List<View>
        return views.last { it !== composeTestRule.activity.window.decorView }
    }

    private companion object {
        const val BAR = "screen_lbl_toolbar"
        const val MENU_BUTTON = "screen_btn_menu"
        const val ITEM = "screen_btn_settings"

        // `LegacyPopupInset` in SimTopAppBar.kt (AppCompat overflow popup offset)
        val LEGACY_POPUP_INSET = 4.dp
    }
}
