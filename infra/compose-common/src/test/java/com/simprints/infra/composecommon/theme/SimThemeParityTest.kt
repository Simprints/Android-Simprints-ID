package com.simprints.infra.composecommon.theme

import android.content.Context
import androidx.annotation.ColorRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertWithMessage
import com.simprints.infra.resources.R
import org.junit.Test
import org.junit.runner.RunWith

/** Guards the XML parity of the Compose palette: a colour change in colors.xml must be mirrored in SimPalette. */
@RunWith(AndroidJUnit4::class)
class SimThemeParityTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `palette matches colors xml`() {
        mapOf(
            R.color.simprints_blue to SimPalette.Blue,
            R.color.simprints_blue_light to SimPalette.BlueLight,
            R.color.simprints_blue_dark to SimPalette.BlueDark,
            R.color.simprints_green_light to SimPalette.GreenLight,
            R.color.simprints_green to SimPalette.Green,
            R.color.simprints_green_dark to SimPalette.GreenDark,
            R.color.simprints_red to SimPalette.Red,
            R.color.simprints_red_dark to SimPalette.RedDark,
            R.color.simprints_orange to SimPalette.Orange,
            R.color.simprints_orange_dark to SimPalette.OrangeDark,
            R.color.simprints_yellow to SimPalette.Yellow,
            R.color.simprints_white to SimPalette.White,
            R.color.simprints_off_white to SimPalette.OffWhite,
            R.color.simprints_grey to SimPalette.Grey,
            R.color.simprints_grey_light to SimPalette.GreyLight,
            R.color.simprints_grey_disabled to SimPalette.GreyDisabled,
            R.color.simprints_black to SimPalette.Black,
            R.color.simprints_blue_grey_light to SimPalette.BlueGreyLight,
            R.color.simprints_blue_grey to SimPalette.BlueGrey,
            R.color.translucent to SimPalette.Translucent,
            R.color.simprints_text_white to SimPalette.TextWhite,
            R.color.simprints_text_black to SimPalette.TextBlack,
            R.color.simprints_text_grey to SimPalette.TextGrey,
            R.color.simprints_text_grey_light to SimPalette.TextGreyLight,
            R.color.simprints_text_blue to SimPalette.TextBlue,
            R.color.simprints_text_orange to SimPalette.TextOrange,
        ).forEach { (res, color) -> assertMatches(res, color) }
    }

    private fun assertMatches(
        @ColorRes res: Int,
        color: Color,
    ) {
        val name = context.resources.getResourceEntryName(res)
        assertWithMessage(name)
            .that(Integer.toHexString(color.toArgb()))
            .isEqualTo(Integer.toHexString(ContextCompat.getColor(context, res)))
    }
}
