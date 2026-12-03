package com.simprints.infra.camera.usecase

import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.common.truth.*
import io.mockk.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

internal class NormalizeHighResBitmapToPreviewUseCaseTest {
    @MockK
    private lateinit var inputBitmap: Bitmap

    @MockK
    private lateinit var rotatedBitmap: Bitmap

    @MockK
    private lateinit var croppedBitmap: Bitmap

    private lateinit var useCase: NormalizeHighResBitmapToPreviewUseCase

    private val inputWidth = 1920
    private val inputHeight = 1080
    private val previewWidth = 800
    private val previewHeight = 600
    private val rotationDegrees = 90

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)

        mockkStatic(Bitmap::class)
        mockkConstructor(Matrix::class)

        every { inputBitmap.width } returns inputWidth
        every { inputBitmap.height } returns inputHeight
        every { rotatedBitmap.width } returns inputHeight
        every { rotatedBitmap.height } returns inputWidth
        every { anyConstructed<Matrix>().postRotate(any()) } returns true

        useCase = NormalizeHighResBitmapToPreviewUseCase()
    }

    @After
    fun tearDown() {
        unmockkStatic(Bitmap::class)
        unmockkConstructor(Matrix::class)
    }

    @Test
    fun `crops without rotation when no rotation is needed`() = runTest {
        every {
            Bitmap.createBitmap(inputBitmap, any(), any(), any(), any())
        } returns croppedBitmap

        val result = useCase(inputBitmap, 0, previewWidth, previewHeight)

        Truth.assertThat(result).isEqualTo(croppedBitmap)
        verify(exactly = 0) {
            Bitmap.createBitmap(
                inputBitmap,
                0,
                0,
                inputWidth,
                inputHeight,
                any(),
                true,
            )
        }
        // 1920x1080 cropped to 4:3 at native resolution: 1440x1080, centered horizontally
        verify { Bitmap.createBitmap(inputBitmap, 240, 0, 1440, 1080) }
    }

    @Test
    fun `rotates then crops keeping native resolution`() = runTest {
        every {
            Bitmap.createBitmap(inputBitmap, 0, 0, inputWidth, inputHeight, any(), true)
        } returns rotatedBitmap

        every {
            Bitmap.createBitmap(rotatedBitmap, any(), any(), any(), any())
        } returns croppedBitmap

        val result = useCase(inputBitmap, rotationDegrees, previewWidth, previewHeight)

        Truth.assertThat(result).isEqualTo(croppedBitmap)
        verify { Bitmap.createBitmap(inputBitmap, 0, 0, inputWidth, inputHeight, any(), true) }
        // Rotated 1080x1920 cropped to 4:3 at native resolution: 1080x810, centered vertically
        verify { Bitmap.createBitmap(rotatedBitmap, 0, 555, 1080, 810) }
    }
}
