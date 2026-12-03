package com.simprints.infra.composecommon.text

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.simprints.infra.resources.R as IDR

@RunWith(AndroidJUnit4::class)
class AnnotatedStringResourceTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `plain text stays unstyled`() {
        val result = "Plain".toAnnotatedString()

        assertThat(result.text).isEqualTo("Plain")
        assertThat(result.spanStyles).isEmpty()
    }

    @Test
    fun `converts underline, colour and bold spans`() {
        val text = SpannableString("Sync. More info").apply {
            setSpan(UnderlineSpan(), 6, 15, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(0xFFFF7C00.toInt()), 6, 15, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(StyleSpan(Typeface.BOLD), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        val styles = text.toAnnotatedString().spanStyles

        assertThat(styles.hasStyle(6, 15) { it.textDecoration == TextDecoration.Underline }).isTrue()
        assertThat(styles.hasStyle(6, 15) { it.color == Color(0xFFFF7C00) }).isTrue()
        assertThat(styles.hasStyle(0, 4) { it.fontWeight == FontWeight.Bold }).isTrue()
    }

    @Test
    fun `keeps the styling of a real string resource`() {
        lateinit var result: AnnotatedString
        composeTestRule.setContent { result = annotatedStringResource(IDR.string.sync_info_instruction_records) }
        composeTestRule.waitForIdle()

        val linkStart = result.text.indexOf("More info")
        assertThat(linkStart).isAtLeast(0)
        val end = result.text.length
        assertThat(result.spanStyles.hasStyle(linkStart, end) { it.textDecoration == TextDecoration.Underline }).isTrue()
        assertThat(result.spanStyles.hasStyle(linkStart, end) { it.color == Color(0xFFFF7C00) }).isTrue()
    }

    private fun List<AnnotatedString.Range<SpanStyle>>.hasStyle(
        start: Int,
        end: Int,
        predicate: (SpanStyle) -> Boolean,
    ) = any { it.start == start && it.end == end && predicate(it.item) }
}
