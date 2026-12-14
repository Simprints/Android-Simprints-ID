package com.simprints.infra.events.event.cosync

import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.core.domain.externalcredential.ExternalCredential
import com.simprints.core.domain.externalcredential.ExternalCredentialType
import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.infra.events.event.cosync.v1.CoSyncEnrolmentRecordCreationEvent
import com.simprints.infra.events.event.cosync.v1.CoSyncEnrolmentRecordCreationPayload
import com.simprints.infra.events.event.cosync.v1.CoSyncExternalCredential
import com.simprints.infra.events.event.cosync.v1.CoSyncExternalCredentialType
import com.simprints.infra.events.event.cosync.v1.CoSyncFaceReference
import com.simprints.infra.events.event.cosync.v1.CoSyncFaceTemplate
import com.simprints.infra.events.event.cosync.v1.CoSyncFingerprintReference
import com.simprints.infra.events.event.cosync.v1.CoSyncFingerprintTemplate
import com.simprints.infra.events.event.cosync.v1.CoSyncTemplateIdentifier
import com.simprints.infra.events.event.cosync.v1.CoSyncTokenizableString
import com.simprints.infra.events.event.cosync.v1.toCoSync
import com.simprints.infra.events.event.cosync.v1.toDomain
import com.simprints.infra.events.event.domain.models.EnrolmentRecordCreationEvent
import com.simprints.infra.events.event.domain.models.EnrolmentRecordDeletionEvent
import com.simprints.infra.events.event.domain.models.FaceReference
import com.simprints.infra.events.event.domain.models.FaceTemplate
import com.simprints.infra.events.event.domain.models.FingerprintReference
import com.simprints.infra.events.event.domain.models.FingerprintTemplate
import com.simprints.infra.serialization.SimJson
import kotlinx.serialization.SerializationException
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CoSyncEnrolmentRecordEventsVersioningTest {
    // region Schema version routing

    @Test
    fun `deserialize old JSON without schemaVersion defaults to V1`() {
        val json = buildCoSyncJson(schemaVersion = null)

        val result = SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>(json)

        assertIs<CoSyncEnrolmentRecordEventsV1>(result)
        val domainEvents = result.toDomainEvents()
        assertEquals(1, domainEvents.size)
        assertIs<EnrolmentRecordCreationEvent>(domainEvents.first())
    }

    @Test
    fun `deserialize V1 JSON with schemaVersion parses correctly`() {
        val json = buildCoSyncJson()

        val result = SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>(json)

        assertIs<CoSyncEnrolmentRecordEventsV1>(result)
        assertEquals(CoSyncEnrolmentRecordEventsV1.SCHEMA_VERSION, result.schemaVersion)
        assertEquals(1, result.events.size)
    }

    @Test
    fun `minor version increment deserializes as same major version`() {
        val json = buildCoSyncJson(schemaVersion = "1.3")

        val result = SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>(json)

        assertIs<CoSyncEnrolmentRecordEventsV1>(result)
        assertEquals("1.3", result.schemaVersion)
    }

    @Test
    fun `unknown schemaVersion throws exception`() {
        val json = """{"schemaVersion": "99.0", "events": []}"""

        val exception = assertFailsWith<IllegalArgumentException> {
            SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>(json)
        }
        assertTrue(exception.message!!.contains("99.0"))
    }

    // endregion

    // region Serialization

    @Test
    fun `serialization includes schemaVersion field`() {
        val wrapper = buildSimpleV1Event()

        val json = SimJson.encodeToString<CoSyncEnrolmentRecordEvents>(wrapper)

        assertTrue(json.contains("\"schemaVersion\":\"1.0\""))
    }

    // endregion

    // region Roundtrip

    @Test
    fun `roundtrip preserves basic event data`() {
        val original = CoSyncEnrolmentRecordEventsV1(
            events = listOf(
                CoSyncEnrolmentRecordCreationEvent(
                    id = "event-1",
                    payload = CoSyncEnrolmentRecordCreationPayload(
                        subjectId = "subject-1",
                        projectId = "project-1",
                        moduleId = CoSyncTokenizableString.Raw("module-1"),
                        attendantId = CoSyncTokenizableString.Tokenized("encrypted-attendant"),
                    ),
                ),
            ),
        )

        val event = encodeAndDecodeDomainEvent(original)

        assertEquals("event-1", event.id)
        assertEquals("subject-1", event.payload.subjectId)
        assertEquals("project-1", event.payload.projectId)
        assertEquals(TokenizableString.Raw("module-1"), event.payload.moduleId)
        assertEquals(TokenizableString.Tokenized("encrypted-attendant"), event.payload.attendantId)
    }

    @Test
    fun `roundtrip with face biometric reference preserves data`() {
        val original = CoSyncEnrolmentRecordEventsV1(
            events = listOf(
                CoSyncEnrolmentRecordCreationEvent(
                    id = "event-1",
                    payload = CoSyncEnrolmentRecordCreationPayload(
                        subjectId = "subject-1",
                        projectId = "project-1",
                        moduleId = CoSyncTokenizableString.Raw("module-1"),
                        attendantId = CoSyncTokenizableString.Raw("attendant-1"),
                        biometricReferences = listOf(
                            CoSyncFaceReference(
                                id = "ref-1",
                                templates = listOf(CoSyncFaceTemplate(template = "dGVtcGxhdGU=")),
                                format = "NEC_5",
                            ),
                        ),
                    ),
                ),
            ),
        )

        val event = encodeAndDecodeDomainEvent(original)
        val ref = assertIs<FaceReference>(event.payload.biometricReferences.single())
        assertEquals("ref-1", ref.id)
        assertEquals("NEC_5", ref.format)
        assertEquals("dGVtcGxhdGU=", ref.templates.first().template)
    }

    @Test
    fun `roundtrip with fingerprint biometric reference preserves data`() {
        val original = CoSyncEnrolmentRecordEventsV1(
            events = listOf(
                CoSyncEnrolmentRecordCreationEvent(
                    id = "event-1",
                    payload = CoSyncEnrolmentRecordCreationPayload(
                        subjectId = "subject-1",
                        projectId = "project-1",
                        moduleId = CoSyncTokenizableString.Raw("module-1"),
                        attendantId = CoSyncTokenizableString.Raw("attendant-1"),
                        biometricReferences = listOf(
                            CoSyncFingerprintReference(
                                id = "ref-2",
                                templates = listOf(
                                    CoSyncFingerprintTemplate(
                                        template = "ZmluZ2VycHJpbnQ=",
                                        finger = CoSyncTemplateIdentifier.LEFT_INDEX_FINGER,
                                    ),
                                ),
                                format = "ISO_19794_2",
                            ),
                        ),
                    ),
                ),
            ),
        )

        val event = encodeAndDecodeDomainEvent(original)
        val ref = assertIs<FingerprintReference>(event.payload.biometricReferences.single())
        assertEquals("ref-2", ref.id)
        assertEquals("ISO_19794_2", ref.format)
        assertEquals("ZmluZ2VycHJpbnQ=", ref.templates.first().template)
        assertEquals(TemplateIdentifier.LEFT_INDEX_FINGER, ref.templates.first().finger)
    }

    @Test
    fun `roundtrip with external credentials preserves data`() {
        val original = CoSyncEnrolmentRecordEventsV1(
            events = listOf(
                CoSyncEnrolmentRecordCreationEvent(
                    id = "event-1",
                    payload = CoSyncEnrolmentRecordCreationPayload(
                        subjectId = "subject-1",
                        projectId = "project-1",
                        moduleId = CoSyncTokenizableString.Raw("module-1"),
                        attendantId = CoSyncTokenizableString.Raw("attendant-1"),
                        externalCredentials = listOf(
                            CoSyncExternalCredential(
                                id = "cred-1",
                                value = CoSyncTokenizableString.Tokenized("encrypted-value"),
                                subjectId = "subject-1",
                                type = CoSyncExternalCredentialType.NHISCard,
                            ),
                        ),
                    ),
                ),
            ),
        )

        val event = encodeAndDecodeDomainEvent(original)
        val cred = event.payload.externalCredentials.single()
        assertEquals("cred-1", cred.id)
        assertEquals(TokenizableString.Tokenized("encrypted-value"), cred.value)
        assertEquals("subject-1", cred.subjectId)
    }

    // endregion

    // region JSON deserialization - nested types

    @Test
    fun `deserialize JSON with face biometric reference`() {
        val json = buildCoSyncJson(
            biometricReferences = """[{
                "type": "FACE_REFERENCE",
                "id": "ref-1",
                "templates": [{"template": "dGVtcGxhdGU="}],
                "format": "NEC_5"
            }]""",
        )

        val event = decodeDomainEvent(json)
        val ref = assertIs<FaceReference>(event.payload.biometricReferences.single())
        assertEquals("dGVtcGxhdGU=", ref.templates.first().template)
    }

    @Test
    fun `deserialize JSON with fingerprint biometric reference`() {
        val json = buildCoSyncJson(
            biometricReferences = """[{
                "type": "FINGERPRINT_REFERENCE",
                "id": "ref-2",
                "templates": [{"template": "ZmluZ2VycHJpbnQ=", "finger": "LEFT_INDEX_FINGER"}],
                "format": "ISO_19794_2"
            }]""",
        )

        val event = decodeDomainEvent(json)
        val ref = assertIs<FingerprintReference>(event.payload.biometricReferences.single())
        assertEquals("ZmluZ2VycHJpbnQ=", ref.templates.first().template)
    }

    @Test
    fun `deserialize JSON with external credentials`() {
        val json = buildCoSyncJson(
            externalCredentials = """[{
                "id": "cred-1",
                "value": {"className": "TokenizableString.Tokenized", "value": "encrypted-value"},
                "subjectId": "subject-1",
                "type": "NHISCard"
            }]""",
        )

        val event = decodeDomainEvent(json)
        val cred = event.payload.externalCredentials.single()
        assertEquals("cred-1", cred.id)
        assertEquals(TokenizableString.Tokenized("encrypted-value"), cred.value)
    }

    // endregion

    // region TokenizableString backward compatibility

    @Test
    fun `deserialize event with plain string TokenizableString`() {
        val json = buildCoSyncJson(
            moduleId = "\"module-1\"",
            attendantId = "\"attendant-1\"",
        )

        val event = decodeDomainEvent(json)
        assertEquals(TokenizableString.Raw("module-1"), event.payload.moduleId)
        assertEquals(TokenizableString.Raw("attendant-1"), event.payload.attendantId)
    }

    @Test
    fun `deserialize event with object TokenizableString with className`() {
        val json = buildCoSyncJson(
            moduleId = """{"className": "TokenizableString.Tokenized", "value": "encrypted-module"}""",
            attendantId = """{"className": "TokenizableString.Raw", "value": "raw-attendant"}""",
        )

        val event = decodeDomainEvent(json)
        assertEquals(TokenizableString.Tokenized("encrypted-module"), event.payload.moduleId)
        assertEquals(TokenizableString.Raw("raw-attendant"), event.payload.attendantId)
    }

    @Test
    fun `deserialize event with object TokenizableString without className`() {
        val json = buildCoSyncJson(
            moduleId = """{"value": "encrypted-module"}""",
            attendantId = """{"value": "raw-attendant"}""",
        )

        val event = decodeDomainEvent(json)
        // Missing className defaults to Raw
        assertEquals(TokenizableString.Raw("encrypted-module"), event.payload.moduleId)
        assertEquals(TokenizableString.Raw("raw-attendant"), event.payload.attendantId)
    }

    // endregion

    // region Domain to CoSync converter roundtrip

    @Test
    fun `domain event converts to CoSync and back preserving all fields`() {
        val domain = EnrolmentRecordCreationEvent(
            subjectId = "subject-1",
            projectId = "project-1",
            moduleId = TokenizableString.Tokenized("encrypted-module"),
            attendantId = TokenizableString.Raw("attendant-1"),
            biometricReferences = listOf(
                FaceReference(
                    id = "face-ref-1",
                    templates = listOf(FaceTemplate(template = "dGVtcGxhdGU=")),
                    format = "NEC_5",
                    metadata = mapOf("key" to "value"),
                ),
                FingerprintReference(
                    id = "fp-ref-1",
                    templates = listOf(
                        FingerprintTemplate(
                            template = "ZmluZ2VycHJpbnQ=",
                            finger = TemplateIdentifier.LEFT_INDEX_FINGER,
                        ),
                    ),
                    format = "ISO_19794_2",
                ),
            ),
            externalCredentials = listOf(
                ExternalCredential(
                    id = "cred-1",
                    value = TokenizableString.Tokenized("encrypted-value"),
                    subjectId = "subject-1",
                    type = ExternalCredentialType.NHISCard,
                ),
            ),
        )

        val coSync = domain.toCoSync()
        val wrapper = CoSyncEnrolmentRecordEventsV1(events = listOf(coSync))
        val result = encodeAndDecodeDomainEvent(wrapper)

        assertEquals(domain.payload.subjectId, result.payload.subjectId)
        assertEquals(domain.payload.projectId, result.payload.projectId)
        assertEquals(domain.payload.moduleId, result.payload.moduleId)
        assertEquals(domain.payload.attendantId, result.payload.attendantId)

        val faceRef = assertIs<FaceReference>(result.payload.biometricReferences[0])
        assertEquals("face-ref-1", faceRef.id)
        assertEquals("NEC_5", faceRef.format)
        assertEquals("dGVtcGxhdGU=", faceRef.templates.first().template)
        assertEquals(mapOf("key" to "value"), faceRef.metadata)

        val fpRef = assertIs<FingerprintReference>(result.payload.biometricReferences[1])
        assertEquals("fp-ref-1", fpRef.id)
        assertEquals("ISO_19794_2", fpRef.format)
        assertEquals(TemplateIdentifier.LEFT_INDEX_FINGER, fpRef.templates.first().finger)

        val cred = result.payload.externalCredentials.single()
        assertEquals("cred-1", cred.id)
        assertEquals(TokenizableString.Tokenized("encrypted-value"), cred.value)
        assertEquals(ExternalCredentialType.NHISCard, cred.type)
    }

    // endregion

    // region Pinned JSON contract

    @Test
    fun `V1 serialization matches pinned JSON contract`() {
        val wrapper = CoSyncEnrolmentRecordEventsV1(
            events = listOf(
                CoSyncEnrolmentRecordCreationEvent(
                    id = "event-1",
                    payload = CoSyncEnrolmentRecordCreationPayload(
                        subjectId = "subject-1",
                        projectId = "project-1",
                        moduleId = CoSyncTokenizableString.Tokenized("encrypted-module"),
                        attendantId = CoSyncTokenizableString.Raw("attendant-1"),
                        biometricReferences = listOf(
                            CoSyncFaceReference(
                                id = "ref-1",
                                templates = listOf(CoSyncFaceTemplate(template = "dGVtcGxhdGU=")),
                                format = "NEC_5",
                            ),
                        ),
                    ),
                ),
            ),
        )

        val json = SimJson.encodeToString<CoSyncEnrolmentRecordEvents>(wrapper)

        // If this test fails, someone changed the serialization format — update pinned JSON deliberately
        val parsed = SimJson.parseToJsonElement(json)
        val pinned = SimJson.parseToJsonElement(pinnedV1Json)
        assertEquals(pinned, parsed)
    }

    @Test
    fun `pinned JSON deserializes to correct domain event`() {
        val event = decodeDomainEvent(pinnedV1Json)

        assertEquals("event-1", event.id)
        assertEquals("subject-1", event.payload.subjectId)
        assertEquals("project-1", event.payload.projectId)
        assertEquals(TokenizableString.Tokenized("encrypted-module"), event.payload.moduleId)
        assertEquals(TokenizableString.Raw("attendant-1"), event.payload.attendantId)

        val ref = assertIs<FaceReference>(event.payload.biometricReferences.single())
        assertEquals("ref-1", ref.id)
        assertEquals("NEC_5", ref.format)
        assertEquals("dGVtcGxhdGU=", ref.templates.first().template)
    }

    // endregion

    // region Edge cases

    @Test
    fun `toCoSync throws for unsupported event type`() {
        val deletionEvent = EnrolmentRecordDeletionEvent(
            subjectId = "subject-1",
            projectId = "project-1",
            moduleId = "module-1",
            attendantId = "attendant-1",
        )

        assertFailsWith<IllegalArgumentException> {
            deletionEvent.toCoSync()
        }
    }

    @Test
    fun `CoSyncExternalCredential toDomain throws for Raw value`() {
        val credential = CoSyncExternalCredential(
            id = "cred-1",
            value = CoSyncTokenizableString.Raw("plain-value"),
            subjectId = "subject-1",
            type = CoSyncExternalCredentialType.NHISCard,
        )

        assertFailsWith<IllegalStateException> {
            credential.toDomain()
        }
    }

    // endregion

    // region CLOUD-734 subjectActions schemas

    // Shapes of `subjectActions` found in eCHIS CommCare data (CLOUD-734), with fake values.
    // Shapes already covered above:
    // - className + Tokenized (c9e7d90b, da60916e): `deserialize event with object TokenizableString with className`
    // - value without className (365a438a, 6bddff15): `deserialize event with object TokenizableString without className`
    // - plain strings (c92e2229, 6bdc9534): `deserialize event with plain string TokenizableString`
    // - legacy ENROLMENT_RECORD_CREATION (748f3e8a, d92cc368, 6bdcb8d4, 6bff9967): `deserialize pre-2023 JSON with ENROLMENT_RECORD_CREATION type`

    @Test
    fun `deserialize TokenizableString with extra a field`() {
        // e.g. c200af70, 4a5bc4e6, 7512f510
        val event = decodeDomainEvent(
            buildCoSyncJson(
                schemaVersion = null,
                moduleId = """{"a": "module-1", "value": "module-1"}""",
                attendantId = """{"a": "attendant-1", "value": "attendant-1"}""",
                biometricReferences = fingerprintReferenceJson,
            ),
        )

        assertEquals(TokenizableString.Raw("module-1"), event.payload.moduleId)
        assertEquals(TokenizableString.Raw("attendant-1"), event.payload.attendantId)
        assertEquals(2, assertIs<FingerprintReference>(event.payload.biometricReferences.single()).templates.size)
    }

    @Test
    fun `deserialize TokenizableString with extra stability field`() {
        // e.g. d5df1bed, 5b4d73aa, 6bfc1dcf
        val event = decodeDomainEvent(
            buildCoSyncJson(
                schemaVersion = null,
                moduleId = """{"stability": 0, "value": "module-1"}""",
                attendantId = """{"stability": 0, "value": "attendant-1"}""",
                biometricReferences = fingerprintReferenceJson,
            ),
        )

        assertEquals(TokenizableString.Raw("module-1"), event.payload.moduleId)
        assertEquals(TokenizableString.Raw("attendant-1"), event.payload.attendantId)
        assertEquals(2, assertIs<FingerprintReference>(event.payload.biometricReferences.single()).templates.size)
    }

    @Test
    fun `deserialize TokenizableString with extra a and stability fields`() {
        // e.g. 5b2fe209, 9119a2a3, be609875
        val event = decodeDomainEvent(
            buildCoSyncJson(
                schemaVersion = null,
                moduleId = """{"a": "module-1", "stability": 0, "value": "module-1"}""",
                attendantId = """{"a": "attendant-1", "stability": 0, "value": "attendant-1"}""",
                biometricReferences = fingerprintReferenceJson,
            ),
        )

        assertEquals(TokenizableString.Raw("module-1"), event.payload.moduleId)
        assertEquals(TokenizableString.Raw("attendant-1"), event.payload.attendantId)
        assertEquals(2, assertIs<FingerprintReference>(event.payload.biometricReferences.single()).templates.size)
    }

    @Test
    fun `deserialize fingerprint templates without quality`() {
        // e.g. 9f1c9ac7, 6befbd74
        val event = decodeDomainEvent(
            buildCoSyncJson(
                schemaVersion = null,
                biometricReferences =
                    """
                    [{"type": "FINGERPRINT_REFERENCE", "id": "ref-1", "format": "ISO_19794_2",
                      "templates": [{"template": "dGVtcGxhdGUx", "finger": "LEFT_THUMB"}]}]
                    """.trimIndent(),
            ),
        )

        val reference = assertIs<FingerprintReference>(event.payload.biometricReferences.single())
        assertEquals(
            listOf(FingerprintTemplate(template = "dGVtcGxhdGUx", finger = TemplateIdentifier.LEFT_THUMB)),
            reference.templates,
        )
    }

    @Test
    fun `deserialize fingerprint reference with null templates throws exception`() {
        // e.g. 6a349920 - no biometric data, cannot be recovered
        val json = buildCoSyncJson(
            schemaVersion = null,
            biometricReferences = """[{"type": "FINGERPRINT_REFERENCE", "id": "ref-1", "format": "ISO_19794_2", "templates": null}]""",
        )

        assertFailsWith<SerializationException> {
            SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>(json)
        }
    }

    @Test
    fun `deserialize null events throws exception`() {
        // e.g. 6be39bc0 - empty case, cannot be recovered
        assertFailsWith<SerializationException> {
            SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>("""{"events": null}""")
        }
    }

    // endregion

    // region Legacy event type compatibility

    @Test
    fun `deserialize pre-2023 JSON with ENROLMENT_RECORD_CREATION type`() {
        val event = decodeDomainEvent(legacyEnrolmentRecordCreationJson)

        assertEquals("event-1", event.id)
        assertEquals("subject-1", event.payload.subjectId)
        assertEquals("project-1", event.payload.projectId)
        assertEquals(TokenizableString.Raw("module-1"), event.payload.moduleId)
        assertEquals(TokenizableString.Raw("attendant-1"), event.payload.attendantId)
        val reference = assertIs<FingerprintReference>(event.payload.biometricReferences.single())
        assertEquals("ref-1", reference.id)
        assertEquals("ISO_19794_2", reference.format)
        assertEquals(
            listOf(
                FingerprintTemplate(template = "dGVtcGxhdGUx", finger = TemplateIdentifier.LEFT_THUMB),
                FingerprintTemplate(template = "dGVtcGxhdGUy", finger = TemplateIdentifier.RIGHT_INDEX_FINGER),
            ),
            reference.templates,
        )
    }

    @Test
    fun `serialization after legacy deserialization writes current type`() {
        val decoded = SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>(legacyEnrolmentRecordCreationJson)

        val json = SimJson.encodeToString<CoSyncEnrolmentRecordEvents>(decoded)

        assertTrue(json.contains("\"type\":\"EnrolmentRecordCreation\""))
        assertTrue(!json.contains("ENROLMENT_RECORD_CREATION"))
    }

    @Test
    fun `unknown event type throws exception`() {
        val json = buildCoSyncJson().replace("\"EnrolmentRecordCreation\"", "\"UnknownEventType\"")

        assertFailsWith<SerializationException> {
            SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>(json)
        }
    }

    // endregion

    // region Helpers

    private val fingerprintReferenceJson =
        """
        [{"type": "FINGERPRINT_REFERENCE", "id": "ref-1", "format": "ISO_19794_2", "templates": [
          {"quality": 80, "template": "dGVtcGxhdGUx", "finger": "LEFT_THUMB"},
          {"quality": 75, "template": "dGVtcGxhdGUy", "finger": "RIGHT_INDEX_FINGER"}
        ]}]
        """.trimIndent()

    /**
     * Shape written by pre-2023 SID versions (EventType enum names, labels and event metadata),
     * still present in some CommCare cases. Values are fake.
     */
    private val legacyEnrolmentRecordCreationJson =
        """
        {"events":[{"id":"event-1","labels":{"projectId":"project-1","moduleIds":["module-1"],"attendantId":"attendant-1","mode":["FINGERPRINT"]},"payload":{"createdAt":1611584017198,"eventVersion":0,"subjectId":"subject-1","projectId":"project-1","moduleId":"module-1","attendantId":"attendant-1","biometricReferences":[{"id":"ref-1","templates":[{"quality":80,"template":"dGVtcGxhdGUx","finger":"LEFT_THUMB"},{"quality":75,"template":"dGVtcGxhdGUy","finger":"RIGHT_INDEX_FINGER"}],"format":"ISO_19794_2","type":"FINGERPRINT_REFERENCE"}],"type":"ENROLMENT_RECORD_CREATION","endedAt":0},"type":"ENROLMENT_RECORD_CREATION"}]}
        """.trimIndent()

    /**
     * Pinned JSON contract for V1 serialization format.
     * If this needs updating, the protocol has changed — verify backward compatibility.
     */
    private val pinnedV1Json =
        """
        {"schemaVersion":"1.0","events":[{"type":"EnrolmentRecordCreation","id":"event-1","payload":{"subjectId":"subject-1","projectId":"project-1","moduleId":{"className":"TokenizableString.Tokenized","value":"encrypted-module"},"attendantId":{"className":"TokenizableString.Raw","value":"attendant-1"},"biometricReferences":[{"type":"FACE_REFERENCE","id":"ref-1","templates":[{"template":"dGVtcGxhdGU="}],"format":"NEC_5"}],"externalCredentials":[]}}]}
        """.trimIndent()

    private fun buildCoSyncJson(
        schemaVersion: String? = "1.0",
        moduleId: String = "\"module-1\"",
        attendantId: String = "\"attendant-1\"",
        biometricReferences: String = "[]",
        externalCredentials: String? = null,
    ): String {
        val versionLine = schemaVersion?.let { """"schemaVersion": "$it",""" } ?: ""
        val credentialsLine = externalCredentials?.let { """"externalCredentials": $it,""" } ?: ""
        return """
            {
                $versionLine
                "events": [
                    {
                        "type": "EnrolmentRecordCreation",
                        "id": "event-1",
                        "payload": {
                            "subjectId": "subject-1",
                            "projectId": "project-1",
                            "moduleId": $moduleId,
                            "attendantId": $attendantId,
                            $credentialsLine
                            "biometricReferences": $biometricReferences
                        }
                    }
                ]
            }
            """.trimIndent()
    }

    private fun buildSimpleV1Event() = CoSyncEnrolmentRecordEventsV1(
        events = listOf(
            CoSyncEnrolmentRecordCreationEvent(
                id = "event-1",
                payload = CoSyncEnrolmentRecordCreationPayload(
                    subjectId = "subject-1",
                    projectId = "project-1",
                    moduleId = CoSyncTokenizableString.Raw("module-1"),
                    attendantId = CoSyncTokenizableString.Raw("attendant-1"),
                ),
            ),
        ),
    )

    private fun decodeDomainEvent(json: String): EnrolmentRecordCreationEvent {
        val result = SimJson.decodeFromString<CoSyncEnrolmentRecordEvents>(json)
        val events = result.toDomainEvents()
        assertEquals(1, events.size)
        return assertIs<EnrolmentRecordCreationEvent>(events.first())
    }

    private fun encodeAndDecodeDomainEvent(original: CoSyncEnrolmentRecordEvents): EnrolmentRecordCreationEvent {
        val json = SimJson.encodeToString<CoSyncEnrolmentRecordEvents>(original)
        return decodeDomainEvent(json)
    }

    // endregion
}
