package com.simprints.infra.config.store.models

import com.simprints.core.domain.common.FlowType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Staged relaxation of the face auto-capture quality threshold.
 *
 * While a well positioned face stays below the quality threshold, the threshold drops through [steps].
 * The steps are absolute quality scores on the scale of the project's face SDK and version,
 * so they must be updated whenever the project changes either.
 */
data class FaceAutoCaptureQualityRelaxation(
    val mode: Mode,
    /** In the order they apply. The last one is the hard lower bound. */
    val steps: List<Step>,
    /** Minimum number of bad-quality frames before the first step applies. */
    val minFrames: Int,
    /** Flows the relaxation applies to. Null when none are listed: it then applies to every flow. */
    val flows: Set<FlowType>? = null,
) {
    /** A capture whose flow is not known is covered only when no flows are listed. */
    fun appliesTo(flow: FlowType?): Boolean = flows == null || (flow != null && flow in flows)

    /** @param threshold absolute quality score on the SDK's own scale, in force once the dwell time reaches [afterMs] */
    data class Step(
        val afterMs: Long,
        val threshold: Float,
    )

    enum class Mode {
        /** Record what would have happened; the threshold used for capture does not change. */
        LOG,

        /** Capture at the relaxed threshold. */
        ON,
    }

    sealed interface ParseResult {
        /** No value, or mode OFF: the feature is off. */
        data object Off : ParseResult

        /** The value cannot be used: the feature is off. */
        data class Invalid(
            val reason: String,
        ) : ParseResult

        data class Valid(
            val config: FaceAutoCaptureQualityRelaxation,
        ) : ParseResult
    }

    companion object {
        private const val MODE = "mode"
        private const val MODE_OFF = "OFF"
        private const val MODE_LOG = "LOG"
        private const val MODE_ON = "ON"
        private const val STEPS = "steps"
        private const val MIN_FRAMES = "minFrames"
        private const val FLOWS = "flows"
        private const val AFTER_MS = "afterMs"
        private const val THRESHOLD = "threshold"

        /**
         * @param element the custom configuration value, if any
         * @param qualityThreshold the configured threshold, which every step must be below
         */
        fun parse(
            element: JsonElement?,
            qualityThreshold: Float,
        ): ParseResult {
            if (element == null || element is JsonNull) return ParseResult.Off
            val value = element as? JsonObject ?: return ParseResult.Invalid("not an object")

            val mode = when (value[MODE].string()?.uppercase()) {
                // Off without looking further, so the feature can be disabled without deleting the steps
                MODE_OFF -> return ParseResult.Off
                MODE_LOG -> Mode.LOG
                MODE_ON -> Mode.ON
                else -> return ParseResult.Invalid("unknown $MODE")
            }
            val flows = when (val listed = value[FLOWS]) {
                null, is JsonNull -> null
                !is JsonArray -> return ParseResult.Invalid("$FLOWS is not a list")
                else ->
                    listed
                        .map { flow ->
                            val name = flow.string()?.uppercase()
                            FlowType.entries.firstOrNull { it.name == name } ?: return ParseResult.Invalid("unknown value in $FLOWS")
                        }.toSet()
            }
            val minFrames = value[MIN_FRAMES].number()?.intOrNull
                ?: return ParseResult.Invalid("$MIN_FRAMES is missing or not a number")
            val steps = (value[STEPS] as? JsonArray ?: return ParseResult.Invalid("$STEPS is missing or not a list")).map { step ->
                val afterMs = (step as? JsonObject)?.get(AFTER_MS).number()?.longOrNull
                val threshold = (step as? JsonObject)?.get(THRESHOLD).number()?.floatOrNull?.takeIf { it.isFinite() }
                if (afterMs == null || threshold == null) return ParseResult.Invalid("a step has a missing or non-numeric field")
                Step(afterMs, threshold)
            }

            return when {
                flows?.isEmpty() == true -> ParseResult.Invalid("$FLOWS is empty")
                steps.isEmpty() -> ParseResult.Invalid("$STEPS is empty")
                steps.zipWithNext().any { (step, next) -> next.afterMs <= step.afterMs } ->
                    ParseResult.Invalid("$AFTER_MS values are not strictly increasing")

                steps.zipWithNext().any { (step, next) -> next.threshold >= step.threshold } ->
                    ParseResult.Invalid("thresholds are not strictly decreasing")

                steps.any { it.threshold >= qualityThreshold } ->
                    ParseResult.Invalid("a threshold is not below the configured quality threshold")

                else -> ParseResult.Valid(FaceAutoCaptureQualityRelaxation(mode, steps, minFrames.coerceAtLeast(1), flows))
            }
        }

        private fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

        /** A quoted number is not a number. */
        private fun JsonElement?.number(): JsonPrimitive? = (this as? JsonPrimitive)?.takeIf { !it.isString }
    }
}
