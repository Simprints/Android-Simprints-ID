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
 * Step thresholds are absolute scores on the face SDK's scale, so they must change with the SDK or its version.
 */
@Serializable
data class FaceAutoCaptureQualityRelaxation(
    val mode: Mode,
    val steps: List<Step>,
    @Serializable(with = JsonIntSerializer::class)
    val minFrames: Int,
    /** Null means every flow. */
    val flows: Set<FlowType>? = null,
) {
    fun appliesTo(flow: FlowType?): Boolean = flows == null || (flow != null && flow in flows)

    @Serializable
    data class Step(
        @Serializable(with = JsonLongSerializer::class)
        val afterMs: Long,
        @Serializable(with = JsonFloatSerializer::class)
        val threshold: Float,
    )

    enum class Mode {
        LOG,
        ON,
    }

    sealed interface ParseResult {
        data object Off : ParseResult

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

        fun parse(
            element: JsonElement?,
            qualityThreshold: Float,
        ): ParseResult {
            if (element == null || element is JsonNull) return ParseResult.Off
            // Checked before decoding so OFF works even when the rest is invalid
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

/** Refuses quoted numbers, which kotlinx.serialization would otherwise accept. */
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
