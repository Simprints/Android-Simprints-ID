package com.simprints.infra.composecommon.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.simprints.infra.resources.R

// Same downloadable font as infra/resources/src/main/res/font/muli.xml (Google Play services font provider).
private val fontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)
private val muli = GoogleFont("Muli")

/**
 * Muli, with the platform sans-serif as fallback while the font downloads, when Play services is missing,
 * and in Robolectric tests. XML styles only use the regular weight plus `android:textStyle="bold"`.
 */
val MuliFamily = FontFamily(
    Font(googleFont = muli, fontProvider = fontProvider, weight = FontWeight.Normal),
    Font(googleFont = muli, fontProvider = fontProvider, weight = FontWeight.SemiBold),
)

// TextView (android:includeFontPadding defaults to true), so text takes the same height as on the legacy screens.
// Lines break as in a TextView (android:breakStrategy defaults to high_quality): `LineBreak.Paragraph`. Compose's default
// (`LineBreak.Simple`, greedy) ends some lines of a wrapped paragraph one word later than the legacy screens.
private fun muliStyle(
    size: Int,
    letterSpacing: TextUnit,
) = TextStyle(
    fontFamily = MuliFamily,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    letterSpacing = letterSpacing,
    platformStyle = PlatformTextStyle(includeFontPadding = true),
    lineBreak = LineBreak.Paragraph,
)

/**
 * `TextAppearance.Simprints.*` mapped to Material 3 slots. Bold XML variants (`Text.*.Bold`) are expressed at the
 * call site with `.copy(fontWeight = FontWeight.Bold)` or `SimTheme.typography.<slot>.bold()`.
 */
internal val SimTypography = Typography(
    displayLarge = muliStyle(96, (-1.5).sp), // Headline1
    displayMedium = muliStyle(60, (-0.5).sp), // Headline2
    displaySmall = muliStyle(48, 0.sp), // Headline3
    headlineLarge = muliStyle(34, 0.25.sp), // Headline4
    headlineMedium = muliStyle(24, 0.sp), // Headline5
    headlineSmall = muliStyle(20, 0.25.sp), // Headline6
    titleLarge = muliStyle(16, 0.15.sp), // Subtitle1
    titleMedium = muliStyle(14, 0.1.sp), // Subtitle2
    titleSmall = muliStyle(14, 0.1.sp), // Subtitle2 (no XML equivalent)
    bodyLarge = muliStyle(16, 0.5.sp), // Body1
    bodyMedium = muliStyle(14, 0.25.sp), // Body2
    bodySmall = muliStyle(12, 0.4.sp), // Caption
    labelLarge = muliStyle(14, 1.25.sp), // Button (all caps applied by SimButton)
    labelMedium = muliStyle(12, 0.4.sp), // Caption (no XML equivalent)
    labelSmall = muliStyle(10, 1.6666667.sp), // Overline (textAllCaps=false in XML)
)

/** Equivalent of the XML `Text.*.Bold` styles. */
fun TextStyle.bold(): TextStyle = copy(fontWeight = FontWeight.SemiBold)
