package com.simprints.infra.camera.postprocess

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.*
import com.google.common.truth.Truth.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class MlKitBarcodeDependencyTest {
    @Test
    fun `Manifest requests ML Kit barcode module install at app install time`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val metaData = context.packageManager
            .getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
            .metaData

        // Without this the unbundled barcode model is downloaded lazily on the first scan,
        // and every frame fails until the download completes.
        assertThat(metaData?.getString("com.google.mlkit.vision.DEPENDENCIES")).contains("barcode")
    }
}
