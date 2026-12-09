package com.simprints.feature.dashboard.compose

import androidx.window.core.layout.WindowSizeClass
import com.google.common.truth.Truth.assertThat
import org.junit.Test

// The content width of Settings, About, Finger selection and Decline, and the Main screen's one or two columns
class ContentWidthLayoutTest {
    @Test
    fun `layout is constrained only for windows at least expanded wide and medium tall`() {
        assertThat(layoutFor(393, 851)).isEqualTo(ContentWidthLayout.FullWidth)
        assertThat(layoutFor(891, 411)).isEqualTo(ContentWidthLayout.FullWidth)
        assertThat(layoutFor(700, 1000)).isEqualTo(ContentWidthLayout.FullWidth)
        assertThat(layoutFor(840, 479)).isEqualTo(ContentWidthLayout.FullWidth)
        assertThat(layoutFor(1280, 479)).isEqualTo(ContentWidthLayout.FullWidth)
        assertThat(layoutFor(839, 800)).isEqualTo(ContentWidthLayout.FullWidth)
        assertThat(layoutFor(840, 480)).isEqualTo(ContentWidthLayout.Constrained)
        assertThat(layoutFor(1280, 800)).isEqualTo(ContentWidthLayout.Constrained)
    }

    private fun layoutFor(
        widthDp: Int,
        heightDp: Int,
    ) = contentWidthLayoutFor(WindowSizeClass.compute(widthDp.toFloat(), heightDp.toFloat()))
}
