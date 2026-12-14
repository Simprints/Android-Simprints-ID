package com.simprints.infra.events.event.cosync.v1

import kotlinx.serialization.KSerializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Serializer for [CoSyncEnrolmentRecordEvent] that also accepts legacy `type` values.
 *
 * Pre-2023 SID versions wrote enrolment records with `"type": "ENROLMENT_RECORD_CREATION"`
 * (the old `EventType` enum name), and such records still exist in CommCare cases.
 * The rest of that legacy shape is compatible with the V1 models (extra fields are ignored).
 *
 * Deserialization selects the subclass from the already-parsed JSON tree, so no extra
 * parsing or copying is done. Serialization delegates to the generated sealed serializer
 * so the written discriminator stays `"EnrolmentRecordCreation"`.
 */
internal object CoSyncEnrolmentRecordEventSerializer : KSerializer<CoSyncEnrolmentRecordEvent> {
    private const val FIELD_TYPE = "type"
    private const val LEGACY_ENROLMENT_RECORD_CREATION = "ENROLMENT_RECORD_CREATION"

    private val sealedSerializer = CoSyncEnrolmentRecordEvent.serializer()

    override val descriptor = sealedSerializer.descriptor

    override fun serialize(
        encoder: Encoder,
        value: CoSyncEnrolmentRecordEvent,
    ) = encoder.encodeSerializableValue(sealedSerializer, value)

    override fun deserialize(decoder: Decoder): CoSyncEnrolmentRecordEvent {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeSerializableValue(sealedSerializer)
        val element = jsonDecoder.decodeJsonElement()
        val type = element.jsonObject[FIELD_TYPE]?.jsonPrimitive?.contentOrNull

        return when (type) {
            LEGACY_ENROLMENT_RECORD_CREATION -> jsonDecoder.json.decodeFromJsonElement(
                CoSyncEnrolmentRecordCreationEvent.serializer(),
                element,
            )

            else -> jsonDecoder.json.decodeFromJsonElement(sealedSerializer, element)
        }
    }
}
