package com.simprints.face.infra.basebiosdk.initialization

import android.app.Activity

interface FaceBioSdkInitializer {
    /**
     * Whether the biometric sdk has been successfully initialised in the current process.
     * Resets on process death, so callers that may run after a process restore must check it.
     */
    val isInitialized: Boolean

    /**
     * Try to initalize the biometric sdk with the license. Calling it again after a successful initialisation is a no-op.
     *
     * @param activity some bio SDKs needs the activity to do the initialization, make sure to not capture the activity reference while implementing this method to avoid memory leaks.
     * @param license the license string
     * @return true if the sdk is initialized successfully
     */
    fun tryInitWithLicense(
        activity: Activity,
        license: String,
    ): Boolean
}
