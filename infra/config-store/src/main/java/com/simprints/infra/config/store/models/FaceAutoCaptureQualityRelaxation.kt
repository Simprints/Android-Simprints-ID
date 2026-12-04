package com.simprints.infra.config.store.models

import com.simprints.core.domain.common.FlowType
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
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
@Serializable
data class FaceAutoCaptureQualityRelaxation(
    val mode: Mode,
    /** In the order they apply. The last one is the hard lower bound. */
    val steps: List<Step>,
    /** Minimum number of bad-quality frames before the first step applies. */
    @Serializable(with = JsonIntSerializer::class)
    val minFrames: Int,
    /** Flows the relaxation applies to. Null when none are listed: it then applies to every flow. */
    val flows: Set<FlowType>? = null,
) {
    /** A capture whose flow is not known is covered only when no flows are listed. */
    fun appliesTo(flow: FlowType?): Boolean = flows == null || (flow != null && flow in flows)

    /** @param threshold absolute quality score on the SDK's own scale, in force once the dwell time reaches [afterMs] */
    @Serializable
    data class Step(
        @Serializable(with = JsonLongSerializer::class)
        val afterMs: Long,
        @Serializable(with = JsonFloatSerializer::class)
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

        @OptIn(ExperimentalSerializationApi::class)
        private val json = Json {
            ignoreUnknownKeys = true
            decodeEnumsCaseInsensitive = true
        }

        /**
         * @param element the custom configuration value, if any
         * @param qualityThreshold the configured threshold, which every step must be below
         */
        fun parse(
            element: JsonElement?,
            qualityThreshold: Float,
        ): ParseResult {
            if (element == null || element is JsonNull) return ParseResult.Off
            // Off without decoding the rest, so the feature can be disabled without deleting or fixing the steps
            val mode = ((element as? JsonObject)?.get(MODE) as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (mode.equals(MODE_OFF, ignoreCase = true)) return ParseResult.Off

            val config = try {
                json.decodeFromJsonElement(serializer(), element)
            } catch (e: SerializationException) {
                return ParseResult.Invalid(e.message ?: "cannot be decoded")
            } catch (e: IllegalArgumentException) {
                return ParseResult.Invalid(e.message ?: "cannot be decoded")
            }
            val steps = config.steps

            return when {
                config.flows?.isEmpty() == true -> ParseResult.Invalid("flows is empty")
                steps.isEmpty() -> ParseResult.Invalid("steps is empty")
                steps.any { !it.threshold.isFinite() } -> ParseResult.Invalid("a threshold is not a finite number")
                steps.zipWithNext().any { (step, next) -> next.afterMs <= step.afterMs } ->
                    ParseResult.Invalid("afterMs values are not strictly increasing")

                steps.zipWithNext().any { (step, next) -> next.threshold >= step.threshold } ->
                    ParseResult.Invalid("thresholds are not strictly decreasing")

                steps.any { it.threshold >= qualityThreshold } ->
                    ParseResult.Invalid("a threshold is not below the configured quality threshold")

                else -> ParseResult.Valid(config.copy(minFrames = config.minFrames.coerceAtLeast(1)))
            }
        }
    }
}

/** Reads a JSON number and refuses a quoted one, which kotlinx.serialization would otherwise accept. */
private abstract class JsonNumberSerializer<T : Number>(
    name: String,
    kind: PrimitiveKind,
    private val read: (JsonPrimitive) -> T?,
) : KSerializer<T> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("FaceAutoCaptureQualityRelaxation.$name", kind)

    override fun deserialize(decoder: Decoder): T {
        val element = (decoder as JsonDecoder).decodeJsonElement()
        return (element as? JsonPrimitive)?.takeIf { !it.isString }?.let(read)
            ?: throw SerializationException("expected a number, found $element")
    }

    override fun serialize(
        encoder: Encoder,
        value: T,
    ) = (encoder as JsonEncoder).encodeJsonElement(JsonPrimitive(value))
}

private object JsonIntSerializer : JsonNumberSerializer<Int>("Int", PrimitiveKind.INT, JsonPrimitive::intOrNull)

private object JsonLongSerializer : JsonNumberSerializer<Long>("Long", PrimitiveKind.LONG, JsonPrimitive::longOrNull)

private object JsonFloatSerializer : JsonNumberSerializer<Float>("Float", PrimitiveKind.FLOAT, JsonPrimitive::floatOrNull)
