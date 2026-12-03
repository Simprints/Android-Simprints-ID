package com.simprints.infra.composecommon.text

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TextAppearanceSpan
import android.text.style.UnderlineSpan
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

/**
 * Loads a styled string resource (`<u>`, `<b>`, `<i>`, `<strike>`, `<font fgcolor>`) as an [AnnotatedString], keeping the styling that
 * `stringResource` drops. Equivalent of `TextView.setText(R.string.x)` for strings such as
 * `<font fgcolor='#FF7C00'><u>More info</u></font>`.
 *
 * Unsupported spans are ignored (the text is kept). Click handling stays with the caller, as with the legacy TextViews.
 */
@Composable
@ReadOnlyComposable
fun annotatedStringResource(
    @StringRes id: Int,
): AnnotatedString {
    // LocalResources is configuration-aware, so a locale change re-reads the resource.
    return LocalResources.current
        .getText(id)
        .toAnnotatedString()
}

internal fun CharSequence.toAnnotatedString(): AnnotatedString {
    if (this !is Spanned) return AnnotatedString(toString())
    val spanned = this
    return buildAnnotatedString {
        append(spanned.toString())
        spanned.getSpans(0, spanned.length, Any::class.java).forEach { span ->
            val style = span.toSpanStyle() ?: return@forEach
            addStyle(style, spanned.getSpanStart(span), spanned.getSpanEnd(span))
        }
    }
}

private fun Any.toSpanStyle(): SpanStyle? = when (this) {
    is UnderlineSpan -> SpanStyle(textDecoration = TextDecoration.Underline)
    is StrikethroughSpan -> SpanStyle(textDecoration = TextDecoration.LineThrough)
    is ForegroundColorSpan -> SpanStyle(color = Color(foregroundColor))
    // `<font fgcolor>` with a colour state list is compiled to a TextAppearanceSpan
    is TextAppearanceSpan -> textColor?.defaultColor?.let { SpanStyle(color = Color(it)) }
    is StyleSpan -> when (style) {
        Typeface.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
        Typeface.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
        Typeface.BOLD_ITALIC -> SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
        else -> null
    }
    else -> null
}
