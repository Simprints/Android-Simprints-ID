package com.simprints.feature.orchestrator.cache

import android.content.SharedPreferences
import androidx.test.ext.junit.runners.*
import com.google.common.truth.Truth.*
import com.simprints.core.domain.capture.BiometricReferenceCapture
import com.simprints.core.domain.capture.BiometricTemplateCapture
import com.simprints.core.domain.common.AgeGroup
import com.simprints.core.domain.common.FlowType
import com.simprints.core.domain.common.Modality
import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.core.domain.comparison.ComparisonResult
import com.simprints.core.domain.response.AppErrorReason
import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.core.domain.tokenization.asTokenizableEncrypted
import com.simprints.core.domain.tokenization.asTokenizableRaw
import com.simprints.core.tools.time.Timestamp
import com.simprints.face.capture.FaceCaptureParams
import com.simprints.feature.alert.AlertResult
import com.simprints.feature.consent.ConsentParams
import com.simprints.feature.consent.ConsentResult
import com.simprints.feature.consent.ConsentType
import com.simprints.feature.enrollast.EnrolLastBiometricParams
import com.simprints.feature.enrollast.EnrolLastBiometricStepResult
import com.simprints.feature.exitform.ExitFormOption
import com.simprints.feature.exitform.ExitFormResult
import com.simprints.feature.externalcredential.ExternalCredentialSearchResult
import com.simprints.feature.externalcredential.model.BoundingBox
import com.simprints.feature.externalcredential.model.CredentialMatch
import com.simprints.feature.externalcredential.model.ExternalCredentialParams
import com.simprints.feature.externalcredential.screens.search.model.MfidDocument
import com.simprints.feature.externalcredential.screens.search.model.ScannedCredentialResult
import com.simprints.feature.fetchsubject.FetchSubjectParams
import com.simprints.feature.fetchsubject.FetchSubjectResult
import com.simprints.feature.login.LoginError
import com.simprints.feature.login.LoginParams
import com.simprints.feature.login.LoginResult
import com.simprints.feature.orchestrator.steps.Step
import com.simprints.feature.orchestrator.steps.StepId
import com.simprints.feature.orchestrator.steps.StepStatus
import com.simprints.feature.orchestrator.tools.OrchestrationJsonHelper
import com.simprints.feature.selectagegroup.SelectSubjectAgeGroupResult
import com.simprints.feature.selectsubject.SelectSubjectParams
import com.simprints.feature.selectsubject.SelectSubjectResult
import com.simprints.feature.setup.SetupResult
import com.simprints.feature.validatepool.ValidateSubjectPoolFragmentParams
import com.simprints.feature.validatepool.ValidateSubjectPoolFragmentParams.ValidationMode
import com.simprints.feature.validatepool.ValidateSubjectPoolResult
import com.simprints.fingerprint.capture.FingerprintCaptureParams
import com.simprints.infra.config.store.models.ModalitySdkType
import com.simprints.infra.enrolment.records.repository.domain.models.BiometricDataSource
import com.simprints.infra.enrolment.records.repository.domain.models.EnrolmentRecordQuery
import com.simprints.infra.events.sampledata.SampleDefaults.GUID1
import com.simprints.infra.matching.MatchParams
import com.simprints.infra.matching.MatchResult
import com.simprints.infra.security.SecurityManager
import io.mockk.*
import io.mockk.impl.annotations.MockK
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable

@RunWith(AndroidJUnit4::class)
class OrchestratorCacheIntegrationTest {
    @MockK
    private lateinit var securityManager: SecurityManager

    @MockK
    private lateinit var prefs: SharedPreferences

    private var jsonHelper = OrchestrationJsonHelper()

    private lateinit var cache: OrchestratorCache

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        every { securityManager.buildEncryptedSharedPreferences(any()) } returns prefs
        val storage = mutableMapOf<String, String?>()
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { prefs.edit() } returns editor
        every { editor.putString(any(), any()) } answers {
            storage[it.invocation.args[0] as String] = it.invocation.args[1] as String?
            editor
        }
        every { editor.remove(any()) } answers {
            storage.remove(it.invocation.args[0] as String)
            editor
        }

        every { prefs.getString(any(), any()) } answers {
            storage[it.invocation.args[0] as String] ?: it.invocation.args[1] as String?
        }
        cache = OrchestratorCache(securityManager, jsonHelper)
    }

    @Test
    fun `Stores and restores common steps via cache`() {
        val expected = createCommonTestSteps()

        cache.steps = expected
        val actual = cache.steps

        assertThat(actual).hasSize(expected.size)
        for (i in expected.indices) {
            compareStubs(expected[i], actual[i])
        }
    }

    @Test
    fun `Stores and restores fingerprint modality steps`() {
        val expected = createFingerprintTestSteps()

        cache.steps = expected
        val actual = cache.steps

        assertThat(actual).hasSize(expected.size)
        for (i in expected.indices) {
            compareStubs(expected[i], actual[i])
        }
    }

    @Test
    fun `Stores and restores face modality steps`() {
        val expected = createFaceTestSteps()

        cache.steps = expected
        val actual = cache.steps

        assertThat(actual).hasSize(expected.size)
        for (i in expected.indices) {
            compareStubs(expected[i], actual[i])
        }
    }

    @Test
    fun `Restores a face capture step cached before the flow type was recorded`() {
        val flowTypeJson = ",\"flowType\":\"IDENTIFY\""
        cache.steps = createFaceTestSteps().take(1)
        val cachedJson = prefs.getString(KEY_STEPS, null)!!
        // The step must have been cached with its flow type for its removal to mean anything
        assertThat(cachedJson).contains(flowTypeJson)
        prefs.edit().putString(KEY_STEPS, cachedJson.replace(flowTypeJson, ""))

        val actual = cache.steps

        assertThat(actual.single().params).isEqualTo(FaceCaptureParams(3, ModalitySdkType.RANK_ONE, flowType = null))
    }

    @Test
    fun `Steps are fully java serializable for Android state saving`() {
        val allSteps = createCommonTestSteps() +
            createFingerprintTestSteps() +
            createFaceTestSteps() +
            createExceptionTestSteps()

        val expected = ArrayList(allSteps)
        val restored = expected.roundTripSerialize()

        assertThat(restored).hasSize(expected.size)
        for (i in expected.indices) {
            compareStubs(expected[i], restored[i])
        }
    }

    @Test
    fun `Stores and restores exception steps`() {
        val expected = createExceptionTestSteps()

        cache.steps = expected
        val actual = cache.steps

        assertThat(actual).hasSize(expected.size)
        for (i in expected.indices) {
            compareStubs(expected[i], actual[i])
        }
    }

    @Test
    fun `Persistence survives cache re-instantiation`() {
        val step = Step(
            id = StepId.SETUP,
            navigationActionId = 1,
            destinationId = 2,
            status = StepStatus.COMPLETED,
            result = SetupResult(true),
        )
        cache.steps = listOf(step)
        cache.ageGroup = AgeGroup(20, 30)

        val secondaryCache = OrchestratorCache(securityManager, jsonHelper)

        assertThat(secondaryCache.steps).hasSize(1)
        assertThat(secondaryCache.steps[0].id).isEqualTo(StepId.SETUP)
        assertThat(secondaryCache.ageGroup).isEqualTo(AgeGroup(20, 30))
    }

    @Test
    fun `Stores and restores complex MatchParams with BiometricDataSource`() {
        val expected = listOf(
            Step(
                id = StepId.FINGERPRINT_MATCHER,
                navigationActionId = 10,
                destinationId = 11,
                params = MatchParams(
                    flowType = FlowType.IDENTIFY,
                    queryForCandidates = EnrolmentRecordQuery(),
                    biometricDataSource = BiometricDataSource.Simprints,
                    bioSdk = ModalitySdkType.NEC,
                    probeReference = BiometricReferenceCapture(
                        referenceId = "complex_id",
                        modality = Modality.FINGERPRINT,
                        format = "ANSI",
                        templates = listOf(
                            BiometricTemplateCapture(
                                captureEventId = "captureEvent1",
                                identifier = TemplateIdentifier.LEFT_THUMB,
                                template = byteArrayOf(1, 2, 3),
                            ),
                            BiometricTemplateCapture(
                                captureEventId = "captureEvent2",
                                template = byteArrayOf(1, 2, 3),
                            ),
                        ),
                    ),
                ),
                status = StepStatus.COMPLETED,
                result = MatchResult(emptyList(), ModalitySdkType.NEC),
            ),
        )

        cache.steps = expected
        val actual = cache.steps
        compareStubs(expected[0], actual[0])
    }

    private fun compareStubs(
        expected: Step,
        actual: Step,
    ) {
        assertThat(actual.id).isEqualTo(expected.id)
        assertThat(actual.navigationActionId).isEqualTo(expected.navigationActionId)
        assertThat(actual.destinationId).isEqualTo(expected.destinationId)
        assertThat(actual.status).isEqualTo(expected.status)
        assertThat(actual.result).isEqualTo(expected.result)
        assertThat(actual.params).isEqualTo(expected.params)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Serializable> T.roundTripSerialize(): T {
        val outputStream = ByteArrayOutputStream()
        ObjectOutputStream(outputStream).use { it.writeObject(this) }

        val inputStream = ByteArrayInputStream(outputStream.toByteArray())
        return ObjectInputStream(inputStream).use { it.readObject() as T }
    }

    private fun createCommonTestSteps(): List<Step> = listOf(
        Step(
            id = StepId.SETUP,
            navigationActionId = 5,
            destinationId = 6,
            params = null,
            status = StepStatus.IN_PROGRESS,
            result = SetupResult(true),
        ),
        Step(
            id = StepId.FETCH_GUID,
            navigationActionId = 5,
            destinationId = 6,
            params = FetchSubjectParams("projectId", "subjectId", ""),
            status = StepStatus.COMPLETED,
            result = FetchSubjectResult(false),
        ),
        Step(
            id = StepId.CONSENT,
            navigationActionId = 5,
            destinationId = 6,
            params = ConsentParams(consentType = ConsentType.ENROL),
            status = StepStatus.COMPLETED,
            result = ConsentResult(true),
        ),
        Step(
            id = StepId.ENROL_LAST_BIOMETRIC,
            navigationActionId = 5,
            destinationId = 6,
            params = EnrolLastBiometricParams(
                projectId = "projectId",
                userId = TokenizableString.Raw("value"),
                moduleId = TokenizableString.Raw("value"),
                steps = listOf(
                    EnrolLastBiometricStepResult.CaptureResult(
                        BiometricReferenceCapture(
                            referenceId = "referenceId",
                            modality = Modality.FINGERPRINT,
                            format = "format",
                            templates = listOf(
                                BiometricTemplateCapture(
                                    captureEventId = GUID1,
                                    identifier = TemplateIdentifier.LEFT_THUMB,
                                    template = byteArrayOf(1, 2, 3),
                                ),
                            ),
                        ),
                    ),
                    EnrolLastBiometricStepResult.MatchResult(
                        listOf(ComparisonResult("subjectId", 0.5f)),
                        ModalitySdkType.SECUGEN_SIM_MATCHER,
                    ),
                    EnrolLastBiometricStepResult.MatchResult(
                        listOf(ComparisonResult("subjectId", 0.5f)),
                        ModalitySdkType.RANK_ONE,
                    ),
                    EnrolLastBiometricStepResult.EnrolLastBiometricsResult("subjectId"),
                ),
                credentialSearchResult = null,
            ),
            status = StepStatus.COMPLETED,
            result = ValidateSubjectPoolResult(true),
        ),
        Step(
            id = StepId.CONFIRM_IDENTITY,
            navigationActionId = 5,
            destinationId = 6,
            params = SelectSubjectParams("projectId", "subjectId", null),
            status = StepStatus.COMPLETED,
            result = SelectSubjectResult(true, credentialSearchResult = null),
        ),
        Step(
            id = StepId.VALIDATE_ID_POOL,
            navigationActionId = 5,
            destinationId = 6,
            params = ValidateSubjectPoolFragmentParams(EnrolmentRecordQuery(), ValidationMode.IDENTIFICATION),
            status = StepStatus.COMPLETED,
            result = ValidateSubjectPoolResult(true),
        ),
        Step(
            id = StepId.SELECT_SUBJECT_AGE,
            navigationActionId = 5,
            destinationId = 6,
            params = null,
            status = StepStatus.COMPLETED,
            result = SelectSubjectAgeGroupResult(AgeGroup(10, null)),
        ),
        Step(
            id = StepId.EXTERNAL_CREDENTIAL,
            navigationActionId = 5,
            destinationId = 6,
            params = ExternalCredentialParams(
                subjectId = "subjectId",
                flowType = FlowType.IDENTIFY,
                ageGroup = AgeGroup(1, 2),
                probeReferences = listOf(
                    BiometricReferenceCapture(
                        referenceId = "referenceId1",
                        modality = Modality.FINGERPRINT,
                        format = "format",
                        templates = listOf(
                            BiometricTemplateCapture(
                                captureEventId = "captureEvent1",
                                identifier = TemplateIdentifier.LEFT_THUMB,
                                template = byteArrayOf(1, 2, 3),
                            ),
                        ),
                    ),
                    BiometricReferenceCapture(
                        referenceId = "referenceId1",
                        modality = Modality.FACE,
                        format = "format2",
                        templates = listOf(
                            BiometricTemplateCapture(
                                captureEventId = "captureEvent2",
                                template = byteArrayOf(2, 3, 4),
                            ),
                        ),
                    ),
                ),
            ),
            status = StepStatus.COMPLETED,
            result = ExternalCredentialSearchResult.Complete(
                flowType = FlowType.IDENTIFY,
                scannedCredentialResult = ScannedCredentialResult(
                    credentialScanId = "scanId",
                    document = MfidDocument.GhanaIdCard(credential = "credential".asTokenizableRaw()),
                    documentImagePath = "image/path.jpg",
                    zoomedCredentialImagePath = "image/path.jpg",
                    credentialBoundingBox = BoundingBox(0, 1, 2, 3),
                    scanStartTime = Timestamp(1L),
                    scanEndTime = Timestamp(2L),
                ),
                confirmedCredential = "credential".asTokenizableRaw(),
                matchResults = listOf(
                    CredentialMatch(
                        credential = "credential".asTokenizableEncrypted(),
                        comparisonResult = ComparisonResult("subjectId", 0.5f),
                        verificationThreshold = 55f,
                        bioSdk = ModalitySdkType.RANK_ONE,
                        probeReferenceId = "probeReferenceId",
                        matcherName = "rankOne",
                    ),
                ),
            ),
        ),
    )

    private fun createFingerprintTestSteps(): List<Step> = listOf(
        Step(
            id = StepId.FINGERPRINT_CAPTURE,
            navigationActionId = 3,
            destinationId = 4,
            params = FingerprintCaptureParams(
                flowType = FlowType.ENROL,
                fingerprintsToCapture = listOf(TemplateIdentifier.LEFT_4TH_FINGER),
                fingerprintSDK = ModalitySdkType.SECUGEN_SIM_MATCHER,
            ),
            status = StepStatus.COMPLETED,
            result = BiometricReferenceCapture(
                "",
                modality = Modality.FINGERPRINT,
                format = "format",
                templates = listOf(
                    BiometricTemplateCapture(
                        captureEventId = GUID1,
                        identifier = TemplateIdentifier.LEFT_THUMB,
                        template = byteArrayOf(1, 2, 3),
                    ),
                ),
            ),
        ),
        Step(
            id = StepId.FINGERPRINT_MATCHER,
            navigationActionId = 3,
            destinationId = 4,
            params = MatchParams(
                flowType = FlowType.IDENTIFY,
                queryForCandidates = EnrolmentRecordQuery(),
                biometricDataSource = BiometricDataSource.CommCare("name"),
                bioSdk = ModalitySdkType.NEC,
                probeReference = BiometricReferenceCapture(
                    referenceId = GUID1,
                    modality = Modality.FINGERPRINT,
                    format = "format",
                    templates = listOf(
                        BiometricTemplateCapture(
                            captureEventId = "captureEvent1",
                            identifier = TemplateIdentifier.LEFT_THUMB,
                            template = byteArrayOf(1, 2, 3),
                        ),
                    ),
                ),
            ),
            status = StepStatus.COMPLETED,
            result = MatchResult(
                listOf(ComparisonResult("subjectId", 0.5f)),
                ModalitySdkType.SECUGEN_SIM_MATCHER,
            ),
        ),
    )

    private fun createFaceTestSteps(): List<Step> = listOf(
        Step(
            id = StepId.FACE_CAPTURE,
            navigationActionId = 5,
            destinationId = 6,
            params = FaceCaptureParams(3, ModalitySdkType.RANK_ONE, FlowType.IDENTIFY),
            status = StepStatus.COMPLETED,
            result = BiometricReferenceCapture(
                "",
                modality = Modality.FACE,
                format = "ROC",
                templates = listOf(
                    BiometricTemplateCapture(
                        captureEventId = GUID1,
                        template = byteArrayOf(1, 2, 3),
                    ),
                ),
            ),
        ),
        Step(
            id = StepId.FACE_MATCHER,
            navigationActionId = 3,
            destinationId = 4,
            params = MatchParams(
                flowType = FlowType.IDENTIFY,
                queryForCandidates = EnrolmentRecordQuery(),
                biometricDataSource = BiometricDataSource.Simprints,
                bioSdk = ModalitySdkType.RANK_ONE,
                probeReference = BiometricReferenceCapture(
                    referenceId = GUID1,
                    modality = Modality.FACE,
                    format = "format",
                    templates = listOf(
                        BiometricTemplateCapture(
                            captureEventId = "captureEvent1",
                            template = byteArrayOf(1, 2, 3),
                        ),
                    ),
                ),
            ),
            status = StepStatus.COMPLETED,
            result = MatchResult(
                listOf(ComparisonResult("subjectId", 0.5f)),
                ModalitySdkType.RANK_ONE,
            ),
        ),
    )

    private fun createExceptionTestSteps(): List<Step> = listOf(
        Step(
            id = 1,
            navigationActionId = 5,
            destinationId = 6,
            params = LoginParams("projectId", TokenizableString.Tokenized("value")),
            status = StepStatus.NOT_STARTED,
            result = LoginResult(false, LoginError.LoginNotCompleted),
        ),
        Step(
            id = 2,
            navigationActionId = 5,
            destinationId = 6,
            status = StepStatus.NOT_STARTED,
            result = AlertResult("key", AppErrorReason.UNEXPECTED_ERROR),
        ),
        Step(
            id = 3,
            navigationActionId = 5,
            destinationId = 6,
            status = StepStatus.NOT_STARTED,
            result = ExitFormResult(true, ExitFormOption.DataConcerns),
        ),
    )

    private companion object {
        // The key OrchestratorCache stores the steps under
        const val KEY_STEPS = "steps"
    }
}
