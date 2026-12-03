package com.simprints.face.capture.screens

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.google.common.truth.Truth.*
import com.simprints.core.tools.time.Timestamp
import com.simprints.face.capture.models.FaceDetection
import com.simprints.face.capture.usecases.BitmapToByteArrayUseCase
import com.simprints.face.capture.usecases.SaveFaceSampleUseCase
import com.simprints.face.capture.usecases.ShouldShowInstructionsScreenUseCase
import com.simprints.face.capture.usecases.SimpleCaptureEventReporter
import com.simprints.face.infra.basebiosdk.initialization.FaceBioSdkInitializer
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.FaceConfiguration.ImageSavingStrategy
import com.simprints.infra.config.store.models.ModalitySdkType
import com.simprints.infra.license.LicenseRepository
import com.simprints.infra.license.LicenseStatus
import com.simprints.infra.license.SaveLicenseCheckEventUseCase
import com.simprints.infra.license.models.License
import com.simprints.infra.license.models.LicenseState
import com.simprints.infra.license.models.LicenseVersion
import com.simprints.infra.license.models.Vendor
import com.simprints.testtools.common.coroutines.TestCoroutineRule
import com.simprints.testtools.common.livedata.assertEventNotReceived
import com.simprints.testtools.common.livedata.assertEventReceived
import com.simprints.testtools.common.livedata.getOrAwaitValue
import io.mockk.*
import io.mockk.impl.annotations.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class FaceCaptureViewModelTest {
    @get:Rule
    val rule = InstantTaskExecutorRule()

    @get:Rule
    val testCoroutineRule = TestCoroutineRule()

    @MockK
    private lateinit var authStore: AuthStore

    @MockK
    private lateinit var configRepository: ConfigRepository

    @MockK
    private lateinit var faceImageUseCase: SaveFaceSampleUseCase

    @MockK
    private lateinit var eventReporter: SimpleCaptureEventReporter

    @MockK
    private lateinit var bitmapToByteArrayUseCase: BitmapToByteArrayUseCase

    @RelaxedMockK
    private lateinit var faceBioSdkInitializer: FaceBioSdkInitializer

    @MockK
    private lateinit var licenseRepository: LicenseRepository

    @MockK
    private lateinit var saveLicenseCheckEvent: SaveLicenseCheckEventUseCase

    @MockK
    private lateinit var shouldShowInstructionsScreen: ShouldShowInstructionsScreenUseCase

    private lateinit var viewModel: FaceCaptureViewModel
    private lateinit var captureAttemptTracker: CaptureAttemptTracker

    private val faceDetections = listOf<FaceDetection>(
        mockk(relaxed = true) {
            every { id } returns "FAKE_ID"
            every { bitmap } returns mockk {}
        },
    )

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        coEvery { faceImageUseCase.invoke(any(), any()) } returns null
        every { bitmapToByteArrayUseCase.invoke(any()) } returns byteArrayOf()
        every { authStore.signedInProjectId } returns "projectId"
        captureAttemptTracker = CaptureAttemptTracker()

        viewModel = createViewModel(testCoroutineRule.testCoroutineDispatcher)
    }

    private fun createViewModel(bgDispatcher: CoroutineDispatcher) = FaceCaptureViewModel(
        authStore,
        configRepository,
        faceImageUseCase,
        eventReporter,
        bitmapToByteArrayUseCase,
        licenseRepository,
        mockk {
            coEvery { this@mockk(any()).initializer } returns faceBioSdkInitializer
        },
        saveLicenseCheckEvent,
        shouldShowInstructionsScreen,
        "deviceId",
        captureAttemptTracker,
        bgDispatcher,
    )

    @Test
    fun `Save face detections should not be called when image saving strategy set to NEVER`() {
        coEvery {
            configRepository
                .getProjectConfiguration()
                .face
                ?.getSdkConfiguration(any())
                ?.imageSavingStrategy
        } returns ImageSavingStrategy.NEVER

        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)
        viewModel.captureFinished(faceDetections)
        viewModel.flowFinished()
        coVerify(exactly = 0) { faceImageUseCase.invoke(any(), any()) }
    }

    @Test
    fun `Save face detections should be called when image saving strategy set to ONLY_GOOD_SCAN`() {
        coEvery {
            configRepository
                .getProjectConfiguration()
                .face
                ?.getSdkConfiguration(any())
                ?.imageSavingStrategy
        } returns ImageSavingStrategy.ONLY_GOOD_SCAN

        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)
        viewModel.captureFinished(faceDetections)
        viewModel.flowFinished()
        coVerify(atLeast = 1) { faceImageUseCase.invoke(any(), any()) }
    }

    @Test
    fun `Save face detections should not block the calling thread`() {
        coEvery {
            configRepository
                .getProjectConfiguration()
                .face
                ?.getSdkConfiguration(any())
                ?.imageSavingStrategy
        } returns ImageSavingStrategy.ONLY_GOOD_SCAN
        // Work sent to this dispatcher waits in its queue until the scheduler is advanced
        val bgDispatcher = StandardTestDispatcher(testCoroutineRule.testCoroutineDispatcher.scheduler)
        viewModel = createViewModel(bgDispatcher)

        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)
        viewModel.captureFinished(faceDetections)
        viewModel.flowFinished()

        // Neither the bitmap conversion nor the file save may run on the calling (main) thread
        verify(exactly = 0) { bitmapToByteArrayUseCase.invoke(any()) }
        coVerify(exactly = 0) { faceImageUseCase.invoke(any(), any()) }

        bgDispatcher.scheduler.advanceUntilIdle()

        verify(exactly = 1) { bitmapToByteArrayUseCase.invoke(any()) }
        coVerify(exactly = 1) { faceImageUseCase.invoke(any(), any()) }
        assertThat(viewModel.finishFlowEvent.getOrAwaitValue()).isNotNull()
    }

    @Test
    fun `Recapture is ignored while the confirmed capture is being saved`() {
        coEvery {
            configRepository
                .getProjectConfiguration()
                .face
                ?.getSdkConfiguration(any())
                ?.imageSavingStrategy
        } returns ImageSavingStrategy.ONLY_GOOD_SCAN
        val saveGate = CompletableDeferred<Unit>()
        coEvery { faceImageUseCase.invoke(any(), any()) } coAnswers {
            saveGate.await()
            null
        }

        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)
        viewModel.captureFinished(faceDetections)
        viewModel.flowFinished()
        assertThat(viewModel.isFinalizing.value).isTrue()

        viewModel.recapture()
        viewModel.recaptureEvent.assertEventNotReceived()
        assertThat(viewModel.getSampleDetection()).isNotNull()

        saveGate.complete(Unit)

        assertThat(viewModel.isFinalizing.value).isFalse()
        viewModel.recaptureEvent.assertEventNotReceived()
        val result = viewModel.finishFlowEvent.getOrAwaitValue().peekContent()
        assertThat(result.templates.map { it.captureEventId }).containsExactly("FAKE_ID")
    }

    @Test
    fun `Flow finished is ignored while the capture is already being finalized`() {
        coEvery {
            configRepository
                .getProjectConfiguration()
                .face
                ?.getSdkConfiguration(any())
                ?.imageSavingStrategy
        } returns ImageSavingStrategy.ONLY_GOOD_SCAN
        val saveGate = CompletableDeferred<Unit>()
        coEvery { faceImageUseCase.invoke(any(), any()) } coAnswers {
            saveGate.await()
            null
        }

        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)
        viewModel.captureFinished(faceDetections)
        viewModel.flowFinished()
        viewModel.flowFinished()
        saveGate.complete(Unit)

        coVerify(exactly = 1) { faceImageUseCase.invoke(any(), any()) }
        coVerify(exactly = 1) { eventReporter.addBiometricReferenceCreationEvents(any(), any()) }
    }

    @Test
    fun `Save biometric reference creation when flow finishes`() {
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)
        viewModel.captureFinished(faceDetections)
        viewModel.flowFinished()
        coVerify(atLeast = 1) {
            eventReporter.addBiometricReferenceCreationEvents(any(), any())
        }
    }

    @Test
    fun `restart capture when flow finishes and no face detected`() {
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)
        viewModel.flowFinished()
        assertThat(viewModel.recaptureEvent.getOrAwaitValue()).isNotNull()
    }

    @Test
    fun `Recapture requests clears capture list`() {
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)
        viewModel.captureFinished(faceDetections)
        viewModel.recapture()

        assertThat(viewModel.recaptureEvent.getOrAwaitValue()).isNotNull()
        assertThat(viewModel.getSampleDetection()).isNull()
    }

    @Test
    fun `Recapture does not increment attempt number, since it is incremented when the next capture starts`() {
        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(0)

        viewModel.recapture()
        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(0)

        viewModel.recapture()
        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(0)
    }

    @Test
    fun `onNewCaptureAttemptStarted increments the attempt counter from the second call onwards`() {
        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(0)

        captureAttemptTracker.onNewCaptureAttemptStarted()
        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(0)

        captureAttemptTracker.onNewCaptureAttemptStarted()
        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(1)
    }

    @Test
    fun `Attempt number survives ViewModel recreation when the same CaptureAttemptTracker is retained`() {
        captureAttemptTracker.onNewCaptureAttemptStarted()
        captureAttemptTracker.onNewCaptureAttemptStarted()
        captureAttemptTracker.onNewCaptureAttemptStarted()
        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(2)

        val restoredViewModel = FaceCaptureViewModel(
            authStore,
            configRepository,
            faceImageUseCase,
            eventReporter,
            bitmapToByteArrayUseCase,
            licenseRepository,
            mockk {
                coEvery { this@mockk(any()).initializer } returns faceBioSdkInitializer
            },
            saveLicenseCheckEvent,
            shouldShowInstructionsScreen,
            "deviceId",
            captureAttemptTracker,
            testCoroutineRule.testCoroutineDispatcher,
        )

        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(2)
    }

    @Test
    fun `Attempt number and init flag reset when a capture step starts for a different SDK`() {
        val license = "license"
        coEvery {
            licenseRepository.getCachedLicense(Vendor.RankOne)
        } returns License("2133-12-30T17:32:28Z", license, LicenseVersion("1.0"))
        every { faceBioSdkInitializer.tryInitWithLicense(any(), license) } returns true
        coJustRun { saveLicenseCheckEvent(any(), any()) }

        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.RANK_ONE)
        captureAttemptTracker.onNewCaptureAttemptStarted()
        captureAttemptTracker.onNewCaptureAttemptStarted()
        captureAttemptTracker.onNewCaptureAttemptStarted()
        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(2)
        assertThat(viewModel.initialised).isTrue()

        // A new capture step is started for a different SDK within the same (Activity-scoped) ViewModel
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)

        assertThat(captureAttemptTracker.attemptNumber).isEqualTo(0)
    }

    @Test
    fun `Requests exit form on back press`() {
        viewModel.handleBackButton()

        assertThat(viewModel.exitFormEvent.getOrAwaitValue()).isNotNull()
    }

    @Test
    fun `Requests error on back press`() {
        viewModel.submitError(Exception())

        assertThat(viewModel.unexpectedErrorEvent.getOrAwaitValue()).isNotNull()
    }

    @Test
    fun `Saves event on complete onboarding`() {
        viewModel.addOnboardingComplete(Timestamp(0L))

        verify { eventReporter.addOnboardingCompleteEvent(any()) }
    }

    @Test
    fun `Saves event on capture confirmation`() {
        viewModel.addCaptureConfirmationAction(Timestamp(0L), true)

        verify { eventReporter.addCaptureConfirmationEvent(any(), any()) }
    }

    @Test
    fun `test initFaceBioSdk should not check licence for SIM_FACE`() {
        // Given
        every { faceBioSdkInitializer.tryInitWithLicense(any(), any()) } returns true

        // When
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.SIM_FACE)

        // Then
        coVerify(exactly = 1) { faceBioSdkInitializer.tryInitWithLicense(any(), eq("")) }
        coVerify(exactly = 0) {
            licenseRepository.getCachedLicense(any())
            saveLicenseCheckEvent(any(), any())
        }
    }

    @Test
    fun `test initFaceBioSdk should initialize faceBioSdk only once`() {
        // Given
        val license = "license"
        every { faceBioSdkInitializer.tryInitWithLicense(any(), license) } returns true
        coEvery {
            licenseRepository.getCachedLicense(Vendor.RankOne)
        } returns License("2133-12-30T17:32:28Z", license, LicenseVersion("1.0"))
        val licenseStatusSlot = slot<LicenseStatus>()
        coJustRun { saveLicenseCheckEvent(Vendor.RankOne, capture(licenseStatusSlot)) }

        // When
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.RANK_ONE)
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.RANK_ONE)
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.RANK_ONE)

        // Then
        coVerify(exactly = 1) { faceBioSdkInitializer.tryInitWithLicense(any(), license) }
        assertThat(licenseStatusSlot.captured).isEqualTo(LicenseStatus.VALID)
    }

    @Test
    fun `test initFaceBioSdk should post invalid license when faceBioSdkInitializer always returns false`() {
        // Given
        val license = "license"
        coEvery {
            licenseRepository.getCachedLicense(Vendor.RankOne)
        } returns License("2133-12-30T17:32:28Z", license, LicenseVersion("1.0"))
        val licenseStatusSlot = slot<LicenseStatus>()
        coJustRun { saveLicenseCheckEvent(Vendor.RankOne, capture(licenseStatusSlot)) }
        // Downloading not expired licence
        coEvery {
            licenseRepository.redownloadLicence(any(), any(), any(), any())
        } returns flowOf(
            LicenseState.Started,
            LicenseState.Downloading,
            LicenseState.FinishedWithSuccess(License("2133-12-30T17:32:28Z", license, LicenseVersion("1.0"))),
        )
        coEvery { faceBioSdkInitializer.tryInitWithLicense(any(), license) } returns false

        // When
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.RANK_ONE)
        // Then
        viewModel.invalidLicense.assertEventReceived()
        coVerify { licenseRepository.redownloadLicence(any(), any(), any(), any()) }
        coVerify { licenseRepository.deleteCachedLicense(Vendor.RankOne) }
        assertThat(licenseStatusSlot.captured).isEqualTo(LicenseStatus.ERROR)
    }

    @Test
    fun `test initFaceBioSdk should try re-downloading licence when expired`() {
        // Given
        val license = "license"
        coEvery {
            licenseRepository.getCachedLicense(Vendor.RankOne)
        } returns License("2011-12-30T17:32:28Z", license, LicenseVersion("1.0"))
        coEvery {
            licenseRepository.redownloadLicence(any(), any(), any(), any())
        } returns flowOf(
            LicenseState.Started,
            LicenseState.Downloading,
            LicenseState.FinishedWithSuccess(
                License("2133-12-30T17:32:28Z", license, LicenseVersion("1.0")),
            ),
        )
        every { faceBioSdkInitializer.tryInitWithLicense(any(), license) } returns true
        val licenseStatusSlot = slot<LicenseStatus>()
        coJustRun { saveLicenseCheckEvent(Vendor.RankOne, capture(licenseStatusSlot)) }

        // When
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.RANK_ONE)

        // Then
        viewModel.invalidLicense.assertEventNotReceived()
        coVerify { licenseRepository.redownloadLicence(any(), any(), Vendor.RankOne, any()) }
        coVerify { faceBioSdkInitializer.tryInitWithLicense(any(), license) }
        assertThat(licenseStatusSlot.captured).isEqualTo(LicenseStatus.VALID)
    }

    @Test
    fun `test initFaceBioSdk should try re-downloading licence when initially invalid`() {
        // Given
        val license = "license"
        coEvery {
            licenseRepository.getCachedLicense(Vendor.RankOne)
        } returns License("2133-12-30T17:32:28Z", license, LicenseVersion("1.0"))
        coEvery {
            licenseRepository.redownloadLicence(any(), any(), any(), any())
        } returns flowOf(
            LicenseState.Started,
            LicenseState.Downloading,
            LicenseState.FinishedWithSuccess(
                License("2133-12-30T17:32:28Z", license, LicenseVersion("1.0")),
            ),
        )
        every { faceBioSdkInitializer.tryInitWithLicense(any(), license) } returnsMany listOf(false, true)

        val licenseStatusSlot = slot<LicenseStatus>()
        coJustRun { saveLicenseCheckEvent(Vendor.RankOne, capture(licenseStatusSlot)) }

        // When
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.RANK_ONE)

        // Then
        viewModel.invalidLicense.assertEventNotReceived()
        coVerify { licenseRepository.redownloadLicence(any(), any(), Vendor.RankOne, any()) }
        coVerify(exactly = 2) { faceBioSdkInitializer.tryInitWithLicense(any(), license) }
        assertThat(licenseStatusSlot.captured).isEqualTo(LicenseStatus.VALID)
    }

    @Test
    fun `preparation instructions screen should be set to showing according to its use case`() {
        // Given
        coEvery { shouldShowInstructionsScreen() } returns true

        // When
        val isShowing = viewModel.shouldShowInstructionsScreen()

        // Then
        assertThat(isShowing).isTrue()
    }

    @Test
    fun `test initFaceBioSdk should return error when licednce re-download fails`() {
        // Given
        val license = "license"
        coEvery {
            licenseRepository.getCachedLicense(Vendor.RankOne)
        } returns License("2011-12-30T17:32:28Z", license, LicenseVersion("1.0"))
        coEvery {
            licenseRepository.redownloadLicence(any(), any(), any(), any())
        } returns flowOf(
            LicenseState.Started,
            LicenseState.Downloading,
            LicenseState.FinishedWithError("error"),
        )

        val licenseStatusSlot = slot<LicenseStatus>()
        coJustRun { saveLicenseCheckEvent(Vendor.RankOne, capture(licenseStatusSlot)) }

        // When
        viewModel.initFaceBioSdk(mockk(), ModalitySdkType.RANK_ONE)

        // Then
        viewModel.invalidLicense.assertEventReceived()
        coVerify { licenseRepository.deleteCachedLicense(Vendor.RankOne) }
        assertThat(licenseStatusSlot.captured).isEqualTo(LicenseStatus.MISSING)
    }
}
