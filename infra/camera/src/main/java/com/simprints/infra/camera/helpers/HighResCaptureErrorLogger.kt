package com.simprints.infra.camera.helpers

import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import com.simprints.infra.logging.LoggingConstants.CrashReportTag
import com.simprints.infra.logging.Simber

/**
 * CameraX fails pending still captures when the camera is closed or unbound, e.g. when the screen is stopped
 * or destroyed mid-capture ([ImageCapture.ERROR_CAMERA_CLOSED]), or when a capture is requested right after
 * unbinding ([ImageCapture.ERROR_INVALID_CAMERA]). Those are expected lifecycle aborts, so they are logged as
 * info instead of being reported to Crashlytics. Any other capture failure is still reported as an error.
 */
internal fun logHighResCaptureError(throwable: Throwable) {
    if (throwable.isExpectedCaptureAbort()) {
        Simber.i("High-res frame capture aborted", throwable, tag = CrashReportTag.CAMERA)
    } else {
        Simber.e("High-res frame capture failed", throwable, tag = CrashReportTag.CAMERA)
    }
}

private fun Throwable.isExpectedCaptureAbort() = this is ImageCaptureException &&
    (imageCaptureError == ImageCapture.ERROR_CAMERA_CLOSED || imageCaptureError == ImageCapture.ERROR_INVALID_CAMERA)
