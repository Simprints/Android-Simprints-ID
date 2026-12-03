package com.simprints.infra.composecommon.components

import android.view.ContextThemeWrapper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
class ComponentGalleryScreenshotTest {
    @Test
    fun `component gallery`() {
        captureRoboImage("src/test/screenshots/component_gallery.png") {
            // The app theme, as the screens run with (theme attributes such as `?android:attr/actionBarSize` come from it)
            val appThemed = ContextThemeWrapper(LocalContext.current, IDR.style.Theme_Simprints)
            CompositionLocalProvider(LocalContext provides appThemed) {
                SimComposeRoot { ComponentGallery() }
            }
        }
    }
}
