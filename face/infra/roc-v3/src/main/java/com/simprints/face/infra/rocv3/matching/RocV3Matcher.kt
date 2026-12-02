package com.simprints.face.infra.rocv3.matching

import ai.roc.rocsdk.embedded.SWIGTYPE_p_unsigned_char
import ai.roc.rocsdk.embedded.roc
import ai.roc.rocsdk.embedded.rocConstants.ROC_FACE_FAST_FV_SIZE
import com.simprints.core.ExcludedFromGeneratedTestCoverageReports
import com.simprints.core.domain.capture.BiometricReferenceCapture
import com.simprints.core.domain.reference.CandidateRecord
import com.simprints.face.infra.basebiosdk.matching.FaceMatcher
import com.simprints.face.infra.rocv3.RocV3NativeLibraries

@ExcludedFromGeneratedTestCoverageReports(
    reason = "This function uses roc class that has native functions and can't be mocked",
)
class RocV3Matcher(
    override val probeReference: BiometricReferenceCapture,
) : FaceMatcher(probeReference) {
    init {
        // Matching can run without face capture initialising the SDK in this process (e.g. after process death restore)
        if (probeReference.templates.isNotEmpty()) RocV3NativeLibraries.load()
    }

    var nativeProbeTemplates: List<SWIGTYPE_p_unsigned_char> = probeReference.templates
        .map { it.template }
        .map { probe ->
            val probeTemplate: SWIGTYPE_p_unsigned_char = roc.new_uint8_t_array(ROC_FACE_FAST_FV_SIZE.toInt())
            roc.memmove(roc.roc_cast(probeTemplate), probe)
            probeTemplate
        }

    override suspend fun getHighestComparisonScoreForCandidate(candidate: CandidateRecord): Float = nativeProbeTemplates
        .flatMap { probeTemplate ->
            candidate.references.flatMap { it.templates }.map { face ->
                getSimilarityScoreForCandidate(probeTemplate, face.template)
            }
        }.max()

    private fun getSimilarityScoreForCandidate(
        probeTemplate: SWIGTYPE_p_unsigned_char,
        candidateTemplate: ByteArray,
    ): Float {
        val matchTemplate = roc.new_uint8_t_array(ROC_FACE_FAST_FV_SIZE.toInt())
        roc.memmove(roc.roc_cast(matchTemplate), candidateTemplate)

        val similarity = roc.roc_embedded_compare_templates(
            probeTemplate,
            ROC_FACE_FAST_FV_SIZE,
            matchTemplate,
            ROC_FACE_FAST_FV_SIZE,
        )
        roc.delete_uint8_t_array(matchTemplate)

        return similarity * 100f
    }

    override fun close() {
        nativeProbeTemplates.forEach { roc.delete_uint8_t_array(it) }
    }
}
