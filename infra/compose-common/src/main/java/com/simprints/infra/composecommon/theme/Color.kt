package com.simprints.infra.composecommon.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Primitive palette. Mirrors infra/resources/src/main/res/values/colors.xml one to one.
// Internal on purpose: screens use semantic tokens (SimTheme.colors / SimTheme.extendedColors), never primitives.
internal object SimPalette {
    val Blue = Color(0xFF00B3D1) // simprints_blue
    val BlueLight = Color(0xFF00B0C1) // simprints_blue_light
    val BlueDark = Color(0xFF009CB6) // simprints_blue_dark
    val GreenLight = Color(0xFF40C057) // simprints_green_light
    val Green = Color(0xFF2B9962) // simprints_green
    val GreenDark = Color(0xFF347046) // simprints_green_dark
    val Red = Color(0xFFCE4141) // simprints_red
    val RedDark = Color(0xFFB8433F) // simprints_red_dark
    val Orange = Color(0xFFFF7C00) // simprints_orange
    val OrangeDark = Color(0xFFCC6300) // simprints_orange_dark
    val Yellow = Color(0xFFBF9900) // simprints_yellow
    val White = Color(0xFFFFFFFF) // simprints_white
    val OffWhite = Color(0xFFEEEEEE) // simprints_off_white
    val Grey = Color(0xFF888888) // simprints_grey
    val GreyLight = Color(0xFFC0C0C0) // simprints_grey_light
    val GreyDisabled = Color(0x22000000) // simprints_grey_disabled
    val Black = Color(0xFF000000) // simprints_black
    val BlueGreyLight = Color(0xFFA9B5C2) // simprints_blue_grey_light
    val BlueGrey = Color(0xFF384553) // simprints_blue_grey
    val Translucent = Color(0x80000000) // translucent

    val TextWhite = Color(0xDEFFFFFF) // simprints_text_white
    val TextBlack = Color(0xDE000000) // simprints_text_black
    val TextGrey = Color(0x99000000) // simprints_text_grey
    val TextGreyLight = Color(0x66000000) // simprints_text_grey_light
    val TextBlue = Color(0xDE00B3D1) // simprints_text_blue
    val TextOrange = Color(0xDEFF7C00) // simprints_text_orange

    // Not in colors.xml: MaterialComponents derives outlines and dividers from colorOnSurface at 12% alpha.
    val Outline = Color(0x1F000000)
}

/**
 * `Theme.Simprints` (Material 2) mapped to Material 3 roles. Every role is set explicitly so that no Material 3
 * baseline (purple) colour can leak into the app. Light theme only.
 */
internal val SimLightColorScheme = lightColorScheme(
    primary = SimPalette.Blue,
    onPrimary = SimPalette.TextWhite,
    primaryContainer = SimPalette.BlueDark,
    onPrimaryContainer = SimPalette.TextWhite,
    inversePrimary = SimPalette.BlueLight,
    secondary = SimPalette.Orange,
    onSecondary = SimPalette.TextWhite,
    secondaryContainer = SimPalette.OrangeDark,
    onSecondaryContainer = SimPalette.TextWhite,
    tertiary = SimPalette.Green,
    onTertiary = SimPalette.TextWhite,
    tertiaryContainer = SimPalette.GreenDark,
    onTertiaryContainer = SimPalette.TextWhite,
    background = SimPalette.White,
    onBackground = SimPalette.TextBlack,
    surface = SimPalette.White,
    onSurface = SimPalette.TextBlack,
    surfaceVariant = SimPalette.OffWhite,
    onSurfaceVariant = SimPalette.TextGrey,
    surfaceTint = SimPalette.White,
    inverseSurface = SimPalette.BlueGrey,
    inverseOnSurface = SimPalette.TextWhite,
    error = SimPalette.RedDark,
    onError = SimPalette.TextWhite,
    errorContainer = SimPalette.Red,
    onErrorContainer = SimPalette.TextWhite,
    outline = SimPalette.Outline,
    outlineVariant = SimPalette.OffWhite,
    scrim = SimPalette.Black,
    surfaceBright = SimPalette.White,
    surfaceDim = SimPalette.OffWhite,
    surfaceContainerLowest = SimPalette.White,
    surfaceContainerLow = SimPalette.White,
    surfaceContainer = SimPalette.White,
    surfaceContainerHigh = SimPalette.White,
    surfaceContainerHighest = SimPalette.White,
)

/**
 * Semantic colours the legacy XML UI uses that have no Material 3 role.
 *
 * In XML, interactive widgets (buttons, progress indicators, switches, radio buttons, focused inputs) are tinted
 * orange through theme overlays, while `colorPrimary` stays blue. Components use [interactive] for that.
 */
@Immutable
data class SimExtendedColors(
    val interactive: Color = SimPalette.Orange,
    val onInteractive: Color = SimPalette.TextWhite,
    val textPrimary: Color = SimPalette.TextBlack,
    val textSecondary: Color = SimPalette.TextGrey,
    val textTertiary: Color = SimPalette.TextGreyLight,
    val textOnDark: Color = SimPalette.TextWhite,
    val textAccent: Color = SimPalette.TextOrange,
    val textLink: Color = SimPalette.TextBlue,
    val success: Color = SimPalette.Green,
    val successStrong: Color = SimPalette.GreenDark,
    val onSuccess: Color = SimPalette.TextWhite,
    val warning: Color = SimPalette.Yellow,
    val danger: Color = SimPalette.Red,
    val dangerStrong: Color = SimPalette.RedDark,
    val onDanger: Color = SimPalette.TextWhite,
    val neutral: Color = SimPalette.OffWhite,
    val onNeutral: Color = SimPalette.TextBlack,
    val divider: Color = SimPalette.OffWhite,
    val dividerStrong: Color = SimPalette.Grey,
    val disabledContainer: Color = SimPalette.GreyDisabled,
    val brandDark: Color = SimPalette.BlueDark,
    val overlay: Color = SimPalette.Translucent,
)

val LocalSimExtendedColors = staticCompositionLocalOf { SimExtendedColors() }
