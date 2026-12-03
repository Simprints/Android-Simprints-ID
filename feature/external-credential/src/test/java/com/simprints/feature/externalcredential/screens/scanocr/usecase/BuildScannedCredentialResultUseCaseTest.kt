package com.simprints.feature.externalcredential.screens.scanocr.usecase

import android.graphics.Bitmap
import com.google.common.truth.Truth.assertThat
import com.simprints.core.tools.time.TimeHelper
import com.simprints.core.tools.time.Timestamp
import com.simprints.feature.externalcredential.model.BoundingBox
import com.simprints.feature.externalcredential.screens.scanocr.model.OcrDocumentType
import com.simprints.feature.externalcredential.screens.scanocr.model.OcrScanResult
import com.simprints.feature.externalcredential.screens.scanocr.model.ScannedMfidDocument
import com.simprints.feature.externalcredential.screens.scanocr.reader.OcrLine
import com.simprints.feature.externalcredential.screens.search.model.MfidDocument
import com.simprints.infra.credential.store.CredentialImageRepository
import com.simprints.infra.credential.store.model.CredentialScanImageType.FullDocument
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

internal class BuildScannedCredentialResultUseCaseTest {
    @MockK
    private lateinit var buildMfidDocumentUseCase: BuildMfidDocumentUseCase

    @MockK
    private lateinit var createAndSaveZoomedImageUseCase: CreateAndSaveZoomedImageUseCase

    @MockK
    private lateinit var credentialImageRepository: CredentialImageRepository

    @MockK
    private lateinit var timeHelper: TimeHelper

    private lateinit var useCase: BuildScannedCredentialResultUseCase

    private val startTime = Timestamp(100L)
    private val endTime = Timestamp(200L)
    private val documentImagePath = "path/to/document.jpg"
    private val zoomedImagePath = "path/to/zoomed.jpg"
    private val bitmap = mockk<Bitmap>()

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        useCase = BuildScannedCredentialResultUseCase(
            buildMfidDocumentUseCase = buildMfidDocumentUseCase,
            createAndSaveZoomedImageUseCase = createAndSaveZoomedImageUseCase,
            credentialImageRepository = credentialImageRepository,
            timeHelper = timeHelper,
        )
        every { timeHelper.now() } returns endTime
        every { buildMfidDocumentUseCase(any(), any()) } returns mockk<MfidDocument.GhanaNhisCard>(relaxed = true)
        coEvery { credentialImageRepository.saveCredentialScan(any(), any()) } returns documentImagePath
        coEvery { createAndSaveZoomedImageUseCase(any(), any(), any()) } returns zoomedImagePath
    }

    @Test
    fun `delegates document building to buildMfidDocumentUseCase`() = runTest {
        val documents = listOf(nhisScannedDocument())
        useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)
        coVerify(exactly = 1) { buildMfidDocumentUseCase(documents, OcrDocumentType.NhisCard) }
    }

    @Test
    fun `result document is from buildMfidDocumentUseCase`() = runTest {
        val expectedDocument = mockk<MfidDocument.GhanaNhisCard>(relaxed = true)
        every { buildMfidDocumentUseCase(any(), any()) } returns expectedDocument
        val documents = listOf(nhisScannedDocument())

        val result = useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)

        assertThat(result.document).isEqualTo(expectedDocument)
    }

    @Test
    fun `result scan start time matches provided start time`() = runTest {
        val documents = listOf(nhisScannedDocument())
        val result = useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)
        assertThat(result.scanStartTime).isEqualTo(startTime)
    }

    @Test
    fun `result scan end time comes from timeHelper`() = runTest {
        val documents = listOf(nhisScannedDocument())
        val result = useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)
        assertThat(result.scanEndTime).isEqualTo(endTime)
    }

    @Test
    fun `saves the latest bitmap once as the full document image`() = runTest {
        val documents = listOf(nhisScannedDocument(), nhisScannedDocument())

        val result = useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)

        coVerify(exactly = 1) { credentialImageRepository.saveCredentialScan(bitmap, FullDocument) }
        assertThat(result.documentImagePath).isEqualTo(documentImagePath)
    }

    @Test
    fun `zooms the latest bitmap onto the last scanned credential`() = runTest {
        val lastCredential = ocrLine("87654321")
        val documents = listOf(nhisScannedDocument(), nhisScannedDocument(credential = lastCredential))

        val result = useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)

        coVerify(exactly = 1) { createAndSaveZoomedImageUseCase(lastCredential, bitmap, false) }
        assertThat(result.zoomedCredentialImagePath).isEqualTo(zoomedImagePath)
    }

    @Test
    fun `passes barcode flag to zoom for barcode readouts`() = runTest {
        val barcodeCredential = ocrLine("1234567812345678")
        val documents = listOf(
            ScannedMfidDocument(OcrScanResult.FaydaCard(credential = barcodeCredential, isFromBarcode = true)),
        )

        useCase(documents, bitmap, OcrDocumentType.FaydaCard, startTime)

        coVerify(exactly = 1) { createAndSaveZoomedImageUseCase(barcodeCredential, bitmap, true) }
    }

    @Test
    fun `result zoomed image path is null when zoom fails`() = runTest {
        coEvery { createAndSaveZoomedImageUseCase(any(), any(), any()) } returns null
        val documents = listOf(nhisScannedDocument())

        val result = useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)

        assertThat(result.documentImagePath).isEqualTo(documentImagePath)
        assertThat(result.zoomedCredentialImagePath).isNull()
    }

    @Test
    fun `result document image path is null when the save fails`() = runTest {
        coEvery { credentialImageRepository.saveCredentialScan(any(), any()) } throws IOException("disk full")
        val documents = listOf(nhisScannedDocument())

        val result = useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)

        assertThat(result.documentImagePath).isNull()
        assertThat(result.zoomedCredentialImagePath).isEqualTo(zoomedImagePath)
    }

    @Test
    fun `saves nothing when there is no bitmap`() = runTest {
        val documents = listOf(nhisScannedDocument())

        val result = useCase(documents, null, OcrDocumentType.NhisCard, startTime)

        coVerify(exactly = 0) { credentialImageRepository.saveCredentialScan(any(), any()) }
        coVerify(exactly = 0) { createAndSaveZoomedImageUseCase(any(), any(), any()) }
        assertThat(result.documentImagePath).isNull()
        assertThat(result.zoomedCredentialImagePath).isNull()
    }

    @Test
    fun `result credential bounding box taken from last document credential block`() = runTest {
        val expectedBoundingBox = BoundingBox(left = 10, top = 20, right = 300, bottom = 50)
        val documents = listOf(nhisScannedDocument(credential = ocrLine(blockBoundingBox = expectedBoundingBox)))

        val result = useCase(documents, bitmap, OcrDocumentType.NhisCard, startTime)

        assertThat(result.credentialBoundingBox).isEqualTo(expectedBoundingBox)
    }

    private fun ocrLine(
        text: String = "12345678",
        blockBoundingBox: BoundingBox? = null,
    ) = OcrLine(
        id = 0,
        text = text,
        boundingBox = BoundingBox(left = 0, top = 0, right = 100, bottom = 20),
        blockBoundingBox = blockBoundingBox ?: BoundingBox(left = 0, top = 0, right = 100, bottom = 20),
        confidence = 1f,
    )

    private fun nhisScannedDocument(credential: OcrLine = ocrLine()) = ScannedMfidDocument(
        ocrScanResult = OcrScanResult.GhanaNhisCard(credential = credential),
    )
}
