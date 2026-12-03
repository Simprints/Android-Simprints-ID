package com.simprints.feature.externalcredential.screens.scanocr.usecase

import android.graphics.Bitmap
import com.simprints.core.tools.time.TimeHelper
import com.simprints.core.tools.time.Timestamp
import com.simprints.feature.externalcredential.screens.scanocr.model.OcrDocumentType
import com.simprints.feature.externalcredential.screens.scanocr.model.OcrScanResult
import com.simprints.feature.externalcredential.screens.scanocr.model.ScannedMfidDocument
import com.simprints.feature.externalcredential.screens.search.model.ScannedCredentialResult
import com.simprints.infra.credential.store.CredentialImageRepository
import com.simprints.infra.credential.store.model.CredentialScanImageType.FullDocument
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.MULTI_FACTOR_ID
import com.simprints.infra.logging.Simber
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

internal class BuildScannedCredentialResultUseCase @Inject constructor(
    private val buildMfidDocumentUseCase: BuildMfidDocumentUseCase,
    private val createAndSaveZoomedImageUseCase: CreateAndSaveZoomedImageUseCase,
    private val credentialImageRepository: CredentialImageRepository,
    private val timeHelper: TimeHelper,
) {
    /**
     * @param latestBitmap the full-res bitmap the last of [scannedDocuments] was read from, null when there is none to save
     */
    suspend operator fun invoke(
        scannedDocuments: List<ScannedMfidDocument>,
        latestBitmap: Bitmap?,
        documentType: OcrDocumentType,
        startTime: Timestamp,
    ): ScannedCredentialResult {
        val document = buildMfidDocumentUseCase(scannedDocuments, documentType)

        // Saving only the image and OCR data closest to what the user has seen on the camera preview. This allows for natural look when
        // transitioning to the next screen, as the image looks closest to the last frame the user saw
        val latestScanResult = scannedDocuments.last().ocrScanResult
        val isBarcode = (latestScanResult as? OcrScanResult.FaydaCard)?.isFromBarcode == true
        val documentImagePath = latestBitmap?.let { saveFullDocument(it) }
        val zoomedCredentialImagePath = latestBitmap?.let { createAndSaveZoomedImageUseCase(latestScanResult.credential, it, isBarcode) }

        return ScannedCredentialResult(
            document = document,
            documentImagePath = documentImagePath,
            zoomedCredentialImagePath = zoomedCredentialImagePath,
            credentialBoundingBox = latestScanResult.credential.blockBoundingBox,
            scanStartTime = startTime,
            scanEndTime = timeHelper.now(),
        )
    }

    private suspend fun saveFullDocument(bitmap: Bitmap): String? = try {
        credentialImageRepository.saveCredentialScan(bitmap, imageType = FullDocument)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Simber.e("Unable to save the full document image", e, MULTI_FACTOR_ID)
        null
    }
}
