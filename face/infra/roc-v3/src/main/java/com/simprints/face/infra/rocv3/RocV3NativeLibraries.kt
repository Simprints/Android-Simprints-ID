package com.simprints.face.infra.rocv3

import com.simprints.infra.logging.Simber

internal object RocV3NativeLibraries {
    private val loaded by lazy {
        // As both V1 and V3 are using the same library name and we can't rename the library name
        // the version number is used to differentiate between the two
        System.loadLibrary("roc_embedded_3_1")
        System.loadLibrary("_roc_embedded_3_1")
        Simber.d("ROC V3 library loaded")
    }

    fun load() = loaded
}
