package com.simprints.infra.composecommon.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.simprints.infra.composecommon.theme.SimTheme

/** Colours of a filled or text button; mirrors the `Widget.Simprints.Button*` theme overlays. */
@Immutable
data class SimButtonStyle(
    val containerColor: Color,
    val contentColor: Color,
)

/** Filled button variants (`Widget.Simprints.Button`, `.Blue`, `.Red`, `.Green`, `.White`). */
object SimButtonStyles {
    val Default: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = SimButtonStyle(SimTheme.extendedColors.interactive, SimTheme.extendedColors.onInteractive)

    val Blue: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = SimButtonStyle(SimTheme.colors.primary, SimTheme.colors.onPrimary)

    val Red: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = SimButtonStyle(SimTheme.extendedColors.dangerStrong, SimTheme.extendedColors.onDanger)

    val Green: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = SimButtonStyle(SimTheme.extendedColors.successStrong, SimTheme.extendedColors.onSuccess)

    val White: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = SimButtonStyle(SimTheme.extendedColors.neutral, SimTheme.extendedColors.onNeutral)
}

/** Text button variants (`Widget.Simprints.Button.TextButton`, `.Grey`, `.Blue`, `.Red`, `.Red.Dark`, `.White`). */
object SimTextButtonStyles {
    val Default: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = textStyle(SimTheme.extendedColors.interactive)

    val Grey: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = textStyle(SimTheme.extendedColors.textSecondary)

    val Blue: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = textStyle(SimTheme.extendedColors.textLink)

    val Red: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = textStyle(SimTheme.extendedColors.danger)

    val RedDark: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = textStyle(SimTheme.extendedColors.dangerStrong)

    val White: SimButtonStyle
        @Composable @ReadOnlyComposable
        get() = textStyle(SimTheme.extendedColors.textOnDark)

    private fun textStyle(color: Color) = SimButtonStyle(containerColor = Color.Transparent, contentColor = color)
}

/**
 * Contained button: small shape, all-caps label (Material 2 button text appearance), and the `MaterialButton` metrics of
 * `Widget.Simprints.Button`: a 56dp minimum footprint (`android:minHeight`) with the container drawn inside 6dp top and bottom
 * insets (`insetTop`/`insetBottom`, `mtrl_btn_inset`), so it is drawn 44dp tall. As the legacy view's bounds include the insets,
 * the whole footprint is the button: touches in the insets click it directly, and its accessibility and Appium bounds are the
 * footprint. Horizontally it has the legacy contained button metrics: 16dp padding on each side of the label
 * (`mtrl_btn_padding_left/right`, 4dp above and below, `mtrl_btn_padding_top/bottom`) and the AppCompat 88dp minimum width
 * (`Base.Widget.AppCompat.Button` `android:minWidth`), so a label wraps where the legacy view wraps it.
 */
@Composable
fun SimButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: SimButtonStyle = SimButtonStyles.Default,
) {
    LegacyMaterialButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        // `Base.Widget.AppCompat.Button` (`Widget.MaterialComponents.Button` does not override it), as the text buttons
        minWidth = SimTextButtonDefaults.MinWidth,
        colors = ButtonDefaults.buttonColors(
            containerColor = style.containerColor,
            contentColor = style.contentColor,
        ),
        // Material 2 contained button elevation
        elevation = 2.dp,
        pressedElevation = 8.dp,
        contentPadding = LegacyButtonContentPadding,
    )
}

/**
 * Text button: all-caps label, and the same vertical metrics as [SimButton] (`Widget.Simprints.Button.TextButton` inherits the
 * 6dp insets), so the pressed state is drawn 44dp tall inside the 56dp footprint, which is the touch and accessibility target.
 * Horizontally it has the legacy text button metrics: 8dp padding on each side of the label
 * (`mtrl_btn_text_btn_padding_left/right`, 4dp above and below, `mtrl_btn_padding_top/bottom`) and the legacy 88dp minimum width
 * ([SimTextButtonDefaults.MinWidth]), so the footprint is as wide as the legacy view's bounds.
 */
@Composable
fun SimTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: SimButtonStyle = SimTextButtonStyles.Default,
) {
    LegacyMaterialButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        minWidth = SimTextButtonDefaults.MinWidth,
        colors = ButtonDefaults.textButtonColors(
            containerColor = style.containerColor,
            contentColor = style.contentColor,
        ),
        elevation = 0.dp,
        pressedElevation = 0.dp,
        contentPadding = LegacyTextButtonContentPadding,
    )
}

// `mtrl_btn_inset`: MaterialButton draws its background inside these top and bottom insets.
internal val LegacyButtonInset = 6.dp

// `Widget.MaterialComponents.Button` padding: `mtrl_btn_padding_left/right` 16dp, `mtrl_btn_padding_top/bottom` 4dp
internal val LegacyButtonContentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)

// `Widget.MaterialComponents.Button.TextButton` padding: `mtrl_btn_text_btn_padding_left/right` 8dp, `mtrl_btn_padding_top/bottom`
// 4dp
internal val LegacyTextButtonContentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)

/** Legacy minimum width (`android:minWidth`) of [SimTextButton] and [SimButton]. */
internal object SimTextButtonDefaults {
    /**
     * `Base.Widget.AppCompat.Button` (`Widget.MaterialComponents.Button` does not override it): every
     * `Widget.Simprints.Button.TextButton`, including the buttons of `MaterialAlertDialogBuilder` dialogs, and every contained
     * `Widget.Simprints.Button` ([SimButton]).
     */
    val MinWidth: Dp = 88.dp
}

/**
 * A `MaterialButton`: the footprint (at least 56dp tall) is the clickable, focusable `Role.Button` node, so it is a direct touch
 * target and one accessibility node, as the legacy view. The container, its shadow and the ripple are drawn inside the 6dp
 * insets from the same interaction source, so a press anywhere in the footprint shows on the drawn button. The Material 3
 * minimum interactive size does not apply (no Material clickable), the footprint already exceeds 48dp.
 */
@Composable
private fun LegacyMaterialButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    minWidth: Dp,
    colors: ButtonColors,
    elevation: Dp,
    pressedElevation: Dp,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = SimTheme.spacing.buttonMinHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        propagateMinConstraints = true,
    ) {
        Surface(
            modifier = Modifier.padding(vertical = LegacyButtonInset),
            shape = SimTheme.shapes.small,
            color = if (enabled) colors.containerColor else colors.disabledContainerColor,
            contentColor = contentColor,
            shadowElevation = when {
                !enabled -> 0.dp
                isPressed -> pressedElevation
                else -> elevation
            },
        ) {
            Row(
                modifier = Modifier
                    // Inside the surface's shape clip, so the ripple has the button's shape
                    .indication(interactionSource, ripple())
                    .defaultMinSize(minWidth = minWidth, minHeight = ButtonDefaults.MinHeight)
                    .padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = text.uppercase(), color = contentColor, style = SimTheme.typography.labelLarge)
            }
        }
    }
}
