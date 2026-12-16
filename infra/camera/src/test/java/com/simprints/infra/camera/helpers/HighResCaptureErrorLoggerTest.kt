package com.simprints.infra.camera.helpers

import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import com.simprints.infra.logging.LoggingConstants.CrashReportTag
import com.simprints.infra.logging.Simber
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test

internal class HighResCaptureErrorLoggerTest {
    @Before
    fun setUp() {
        mockkObject(Simber)
        // Simber.i is @JvmStatic, which mockkObject alone can't verify
        mockkStatic(Simber::class)
    }

    @After
    fun tearDown() {
        unmockkStatic(Simber::class)
        unmockkObject(Simber)
    }

    @Test
    fun `logs camera closed abort as info`() {
        val exception = ImageCaptureException(ImageCapture.ERROR_CAMERA_CLOSED, "Camera is closed.", null)

        logHighResCaptureError(exception)

        verify { Simber.i(any<String>(), eq(exception), any<String>()) }
        verify(exactly = 0) { Simber.e(any(), exception, CrashReportTag.CAMERA) }
    }

    @Test
    fun `logs invalid camera abort as info`() {
        val exception = ImageCaptureException(ImageCapture.ERROR_INVALID_CAMERA, "Not bound to a valid Camera", null)

        logHighResCaptureError(exception)

        verify { Simber.i(any<String>(), eq(exception), any<String>()) }
        verify(exactly = 0) { Simber.e(any(), exception, CrashReportTag.CAMERA) }
    }

    @Test
    fun `reports other capture errors as errors`() {
        listOf(
            ImageCapture.ERROR_UNKNOWN,
            ImageCapture.ERROR_FILE_IO,
            ImageCapture.ERROR_CAPTURE_FAILED,
        ).forEach { code ->
            val exception = ImageCaptureException(code, "Capture failed", null)

            logHighResCaptureError(exception)

            verify { Simber.e(any(), exception, CrashReportTag.CAMERA) }
        }
    }

    @Test
    fun `reports non-capture exceptions as errors`() {
        val exception = IllegalStateException("Unexpected")

        logHighResCaptureError(exception)

        verify { Simber.e(any(), exception, CrashReportTag.CAMERA) }
    }
}
