package com.simprints.feature.externalcredential.screens.scanocr.model

import androidx.annotation.Keep
import com.simprints.core.ExcludedFromGeneratedTestCoverageReports
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Result of the OCR scan for the supported credential document. Its subclasses define the currently-supported document types with their
 * respective non-credential fields.
 *
 * @param ocrScanResult detected blocks for the external credential
 */

@Keep
@Serializable
@SerialName("ScannedMfidDocument")
@ExcludedFromGeneratedTestCoverageReports("Data class")
internal data class ScannedMfidDocument(
    val ocrScanResult: OcrScanResult,
) {
    val type: OcrDocumentType
        get() = when (ocrScanResult) {
            is OcrScanResult.GhanaIdCard -> OcrDocumentType.GhanaIdCard
            is OcrScanResult.GhanaNhisCard -> OcrDocumentType.NhisCard
            is OcrScanResult.FaydaCard -> OcrDocumentType.FaydaCard
        }
}
