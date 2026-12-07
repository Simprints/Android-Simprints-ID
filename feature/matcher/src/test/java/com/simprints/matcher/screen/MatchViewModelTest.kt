package com.simprints.matcher.screen

import android.app.Activity
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.google.common.truth.Truth.*
import com.jraska.livedata.test
import com.simprints.core.domain.capture.BiometricReferenceCapture
import com.simprints.core.domain.capture.BiometricTemplateCapture
import com.simprints.core.domain.common.FlowType
import com.simprints.core.domain.common.Modality
import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.core.domain.comparison.ComparisonResult
import com.simprints.core.tools.time.TimeHelper
import com.simprints.core.tools.time.Timestamp
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.DecisionPolicy
import com.simprints.infra.config.store.models.ModalitySdkType
import com.simprints.infra.enrolment.records.repository.domain.models.BiometricDataSource
import com.simprints.infra.matching.MatchBatchInfo
import com.simprints.infra.matching.MatchParams
import com.simprints.infra.matching.MatchResult
import com.simprints.infra.matching.usecase.EnsureFaceSdkInitializedUseCase
import com.simprints.infra.matching.usecase.FaceMatcherUseCase
import com.simprints.infra.matching.usecase.FingerprintMatcherUseCase
import com.simprints.infra.matching.usecase.MatcherUseCase
import com.simprints.infra.matching.usecase.SaveMatchEventUseCase
import com.simprints.testtools.common.coroutines.TestCoroutineRule
import com.simprints.testtools.common.livedata.getOrAwaitValue
import io.mockk.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
internal class MatchViewModelTest {
    @get:Rule
    val testCoroutineRule = TestCoroutineRule()

    @get:Rule
    val rule = InstantTaskExecutorRule()

    @MockK
    lateinit var faceMatcherUseCase: FaceMatcherUseCase

    @MockK
    lateinit var ensureFaceSdkInitialized: EnsureFaceSdkInitializedUseCase

    @MockK
    lateinit var activity: Activity

    @MockK
    lateinit var fingerprintMatcherUseCase: FingerprintMatcherUseCase

    @MockK
    lateinit var saveMatchEvent: SaveMatchEventUseCase

    @MockK
    lateinit var timeHelper: TimeHelper

    @MockK
    lateinit var configRepository: ConfigRepository

    private lateinit var cb1: CapturingSlot<(Int) -> Unit>
    private lateinit var viewModel: MatchViewModel

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)

        cb1 = slot()

        every { timeHelper.now() } returns Timestamp(0L)
        coEvery { ensureFaceSdkInitialized(any(), any()) } returns true

        viewModel = MatchViewModel(
            faceMatcherUseCase,
            ensureFaceSdkInitialized,
            fingerprintMatcherUseCase,
            saveMatchEvent,
            configRepository,
            timeHelper,
        )
    }

    @Test
    fun `when setup is called, then view model becomes initialized`() = runTest {
        val responseItems = listOf(
            ComparisonResult("1", 90f),
        )

        every { faceMatcherUseCase.invoke(any(), any()) } returns flow {
            emit(MatcherUseCase.MatcherState.LoadingStarted(responseItems.size))
            emit(MatcherUseCase.MatcherState.CandidateLoaded)
            emit(
                MatcherUseCase.MatcherState.Success(
                    comparisonResults = responseItems,
                    totalCandidates = responseItems.size,
                    matcherName = "MatcherName",
                    matchBatches = emptyList(),
                ),
            )
        }
        coJustRun { saveMatchEvent.invoke(any(), any(), any(), any(), any(), any(), any()) }

        assertThat(viewModel.isInitialized).isFalse()

        viewModel.matchState.test()
        viewModel.setupMatch(
            MatchParams(
                probeReference = BiometricReferenceCapture(
                    referenceId = "referenceId",
                    modality = Modality.FACE,
                    format = "ROCv1",
                    templates = listOf(getFaceCapture()),
                ),
                bioSdk = ModalitySdkType.RANK_ONE,
                flowType = FlowType.ENROL,
                queryForCandidates = mockk {},
                biometricDataSource = BiometricDataSource.Simprints,
            ),
            activity,
        )

        assertThat(viewModel.isInitialized).isTrue()
    }

    @Test
    fun `Handles no permission call`() = runTest {
        val states = viewModel.matchState.test()
        viewModel.noPermission(true)
        assertThat(states.value()).isEqualTo(MatchViewModel.MatchState.NoPermission(true))
    }

    @Test
    fun `Handle face match request correctly`() = runTest {
        coEvery {
            configRepository
                .getProjectConfiguration()
                .face
                ?.rankOne
                ?.decisionPolicy
        } returns DecisionPolicy(20, 35, 50)

        val responseItems = listOf(
            ComparisonResult("1", 90f),
            ComparisonResult("1", 80f),
            ComparisonResult("1", 55f),
            ComparisonResult("1", 40f),
            ComparisonResult("1", 36f),
            ComparisonResult("1", 20f),
            ComparisonResult("1", 10f),
        )
        val batches = listOf(
            MatchBatchInfo(
                loadingStartTime = Timestamp(0L),
                loadingEndTime = Timestamp(1000L),
                comparingStartTime = Timestamp(2000L),
                comparingEndTime = Timestamp(3000L),
                count = 3,
            ),
            MatchBatchInfo(
                loadingStartTime = Timestamp(4000L),
                loadingEndTime = Timestamp(5000L),
                comparingStartTime = Timestamp(6000L),
                comparingEndTime = Timestamp(7000L),
                count = 4,
            ),
        )

        every { faceMatcherUseCase.invoke(any(), any()) } returns flow {
            emit(MatcherUseCase.MatcherState.LoadingStarted(responseItems.size))
            emit(MatcherUseCase.MatcherState.CandidateLoaded)
            emit(
                MatcherUseCase.MatcherState.Success(
                    comparisonResults = responseItems,
                    totalCandidates = responseItems.size,
                    matcherName = MATCHER_NAME,
                    matchBatches = batches,
                ),
            )
        }
        coJustRun { saveMatchEvent.invoke(any(), any(), any(), any(), any(), any(), any()) }

        val states = viewModel.matchState.test()
        viewModel.setupMatch(
            MatchParams(
                probeReference = BiometricReferenceCapture(
                    referenceId = "referenceId",
                    modality = Modality.FACE,
                    format = "ROCv1",
                    templates = listOf(getFaceCapture()),
                ),
                bioSdk = ModalitySdkType.RANK_ONE,
                flowType = FlowType.ENROL,
                queryForCandidates = mockk {},
                biometricDataSource = BiometricDataSource.Simprints,
            ),
            activity,
        )
        // Waiting for the ::delay in viewModel::setupMatch
        advanceUntilIdle()

        assertThat(states.valueHistory()).isEqualTo(
            listOf(
                MatchViewModel.MatchState.NotStarted,
                MatchViewModel.MatchState.LoadingCandidates(responseItems.size, 0),
                MatchViewModel.MatchState.LoadingCandidates(responseItems.size, 1),
                MatchViewModel.MatchState.Finished(7, 7, 3, 2, 1),
            ),
        )
        assertThat(viewModel.matchResponse.getOrAwaitValue().peekContent()).isEqualTo(
            MatchResult(responseItems, ModalitySdkType.RANK_ONE),
        )

        verify {
            saveMatchEvent.invoke(
                any(),
                any(),
                any(),
                eq(7),
                eq(MATCHER_NAME),
                any(),
                withArg { list -> assertThat(list.size).isEqualTo(batches.size) },
            )
        }
    }

    @Test
    fun `Handle fingerprint match request correctly`() = runTest {
        coEvery {
            configRepository
                .getProjectConfiguration()
                .fingerprint
                ?.secugenSimMatcher
                ?.decisionPolicy
        } returns DecisionPolicy(200, 350, 500)

        val responseItems = listOf(
            ComparisonResult("1", 900f),
            ComparisonResult("1", 800f),
            ComparisonResult("1", 550f),
            ComparisonResult("1", 400f),
            ComparisonResult("1", 360f),
            ComparisonResult("1", 200f),
            ComparisonResult("1", 100f),
        )
        val batches = listOf(
            MatchBatchInfo(
                loadingStartTime = Timestamp(0L),
                loadingEndTime = Timestamp(1000L),
                comparingStartTime = Timestamp(2000L),
                comparingEndTime = Timestamp(3000L),
                count = 3,
            ),
            MatchBatchInfo(
                loadingStartTime = Timestamp(4000L),
                loadingEndTime = Timestamp(5000L),
                comparingStartTime = Timestamp(6000L),
                comparingEndTime = Timestamp(7000L),
                count = 4,
            ),
        )

        every { fingerprintMatcherUseCase.invoke(any(), any()) } returns flow {
            emit(MatcherUseCase.MatcherState.LoadingStarted(responseItems.size))
            emit(MatcherUseCase.MatcherState.CandidateLoaded)
            emit(
                MatcherUseCase.MatcherState.Success(
                    comparisonResults = responseItems,
                    totalCandidates = responseItems.size,
                    matcherName = MATCHER_NAME,
                    matchBatches = batches,
                ),
            )
        }

        coJustRun { saveMatchEvent.invoke(any(), any(), any(), any(), any(), any(), any()) }

        val states = viewModel.matchState.test()

        viewModel.setupMatch(
            MatchParams(
                probeReference = BiometricReferenceCapture(
                    referenceId = "referenceId",
                    modality = Modality.FINGERPRINT,
                    format = "Secugen",
                    templates = listOf(getFingerprintTemplate()),
                ),
                bioSdk = ModalitySdkType.SECUGEN_SIM_MATCHER,
                flowType = FlowType.ENROL,
                queryForCandidates = mockk {},
                biometricDataSource = BiometricDataSource.Simprints,
            ),
            activity,
        )
        // Waiting for the ::delay in viewModel::setupMatch
        advanceUntilIdle()

        assertThat(states.valueHistory()).isEqualTo(
            listOf(
                MatchViewModel.MatchState.NotStarted,
                MatchViewModel.MatchState.LoadingCandidates(responseItems.size, 0),
                MatchViewModel.MatchState.LoadingCandidates(responseItems.size, 1),
                MatchViewModel.MatchState.Finished(7, 7, 3, 2, 1),
            ),
        )
        assertThat(viewModel.matchResponse.getOrAwaitValue().peekContent()).isEqualTo(
            MatchResult(responseItems, ModalitySdkType.SECUGEN_SIM_MATCHER),
        )

        verify {
            saveMatchEvent.invoke(
                any(),
                any(),
                any(),
                eq(7),
                eq(MATCHER_NAME),
                any(),
                withArg { list -> assertThat(list.size).isEqualTo(batches.size) },
            )
        }
    }

    @Test
    fun `Handle missing decision policy`() = runTest {
        coEvery {
            configRepository
                .getProjectConfiguration()
                .face
                ?.rankOne
                ?.decisionPolicy
        } returns null

        val responseItems = listOf(
            ComparisonResult("1", 90f),
            ComparisonResult("1", 10f),
        )
        every { faceMatcherUseCase.invoke(any(), any()) } returns flow {
            emit(MatcherUseCase.MatcherState.LoadingStarted(responseItems.size))
            emit(
                MatcherUseCase.MatcherState.Success(
                    comparisonResults = responseItems,
                    totalCandidates = responseItems.size,
                    matcherName = MATCHER_NAME,
                    matchBatches = emptyList(),
                ),
            )
        }

        val states = viewModel.matchState.test()
        viewModel.setupMatch(
            MatchParams(
                probeReference = BiometricReferenceCapture(
                    referenceId = "referenceId",
                    modality = Modality.FACE,
                    format = "ROC",
                    templates = listOf(getFaceCapture()),
                ),
                bioSdk = ModalitySdkType.RANK_ONE,
                flowType = FlowType.ENROL,
                queryForCandidates = mockk {},
                biometricDataSource = BiometricDataSource.Simprints,
            ),
            activity,
        )
        // Waiting for the ::delay in viewModel::setupMatch
        advanceUntilIdle()

        assertThat(states.valueHistory()).isEqualTo(
            listOf(
                MatchViewModel.MatchState.NotStarted,
                MatchViewModel.MatchState.LoadingCandidates(responseItems.size, 0),
                MatchViewModel.MatchState.Finished(2, 2, 1, 0, 0),
            ),
        )
    }

    @Test
    fun `setupMatch does not continue when isMatcherRunning is true`() = runTest {
        // Seting up a matcher runs in background
        every { faceMatcherUseCase.invoke(any(), any()) } returns flow {
            emit(MatcherUseCase.MatcherState.LoadingStarted(1))
            emit(MatcherUseCase.MatcherState.CandidateLoaded)
            emit(
                MatcherUseCase.MatcherState.Success(
                    comparisonResults = listOf(ComparisonResult("1", 90f)),
                    totalCandidates = 1,
                    matcherName = MATCHER_NAME,
                    matchBatches = emptyList(),
                ),
            )
        }
        coJustRun { saveMatchEvent.invoke(any(), any(), any(), any(), any(), any(), any()) }

        val states = viewModel.matchState.test()
        val matchParams = MatchParams(
            probeReference = BiometricReferenceCapture(
                referenceId = "referenceId",
                modality = Modality.FACE,
                format = "ROC",
                templates = listOf(getFaceCapture()),
            ),
            bioSdk = ModalitySdkType.RANK_ONE,
            flowType = FlowType.ENROL,
            queryForCandidates = mockk {},
            biometricDataSource = BiometricDataSource.Simprints,
        )

        viewModel.setupMatch(matchParams, activity)
        assertThat(viewModel.isMatcherRunning).isTrue()
        viewModel.setupMatch(matchParams, activity)
        advanceUntilIdle()

        verify(exactly = 1) {
            faceMatcherUseCase.invoke(any(), any())
        }
        // Checking that no new states were emitted. History = (NotStarted, LoadingCandidates LoadingCandidates, Finished)
        assertThat(states.valueHistory()).hasSize(4)
    }

    @Test
    fun `initialises face SDK before face matching`() = runTest {
        every { faceMatcherUseCase.invoke(any(), any()) } returns flow {}

        viewModel.setupMatch(createMatchParams(Modality.FACE, ModalitySdkType.RANK_ONE), activity)
        advanceUntilIdle()

        coVerifyOrder {
            ensureFaceSdkInitialized.invoke(activity, ModalitySdkType.RANK_ONE)
            faceMatcherUseCase.invoke(any(), any())
        }
    }

    @Test
    fun `reports face SDK init failure and does not match when face SDK cannot be initialised`() = runTest {
        coEvery { ensureFaceSdkInitialized(any(), any()) } returns false
        val initFailed = viewModel.faceSdkInitFailed.test()

        viewModel.setupMatch(createMatchParams(Modality.FACE, ModalitySdkType.RANK_ONE), activity)
        advanceUntilIdle()

        assertThat(initFailed.valueHistory()).hasSize(1)
        verify(exactly = 0) { faceMatcherUseCase.invoke(any(), any()) }
        assertThat(viewModel.isMatcherRunning).isTrue()
    }

    @Test
    fun `reports face SDK init failure when matcher reports SDK not initialised`() = runTest {
        every { faceMatcherUseCase.invoke(any(), any()) } returns flow {
            emit(MatcherUseCase.MatcherState.SdkNotInitialized)
        }
        val initFailed = viewModel.faceSdkInitFailed.test()
        val responses = viewModel.matchResponse.test()

        viewModel.setupMatch(createMatchParams(Modality.FACE, ModalitySdkType.RANK_ONE), activity)
        advanceUntilIdle()

        assertThat(initFailed.valueHistory()).hasSize(1)
        assertThat(responses.valueHistory()).isEmpty()
        coVerify(exactly = 0) { saveMatchEvent.invoke(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `does not initialise face SDK for fingerprint matching`() = runTest {
        every { fingerprintMatcherUseCase.invoke(any(), any()) } returns flow {}

        viewModel.setupMatch(createMatchParams(Modality.FINGERPRINT, ModalitySdkType.SECUGEN_SIM_MATCHER), activity)
        advanceUntilIdle()

        coVerify(exactly = 0) { ensureFaceSdkInitialized.invoke(any(), any()) }
        verify { fingerprintMatcherUseCase.invoke(any(), any()) }
    }

    private fun createMatchParams(
        modality: Modality,
        bioSdk: ModalitySdkType,
    ) = MatchParams(
        probeReference = BiometricReferenceCapture(
            referenceId = "referenceId",
            modality = modality,
            format = "format",
            templates = listOf(if (modality == Modality.FACE) getFaceCapture() else getFingerprintTemplate()),
        ),
        bioSdk = bioSdk,
        flowType = FlowType.ENROL,
        queryForCandidates = mockk {},
        biometricDataSource = BiometricDataSource.Simprints,
    )

    private fun getFaceCapture(): BiometricTemplateCapture = BiometricTemplateCapture(
        captureEventId = UUID.randomUUID().toString(),
        template = Random.nextBytes(20),
    )

    private fun getFingerprintTemplate(): BiometricTemplateCapture = BiometricTemplateCapture(
        captureEventId = UUID.randomUUID().toString(),
        template = Random.nextBytes(20),
        identifier = TemplateIdentifier.LEFT_3RD_FINGER,
    )

    companion object {
        const val MATCHER_NAME = "any matcher"
    }
}
