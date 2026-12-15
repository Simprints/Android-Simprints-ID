package com.simprints.infra.eventsync.sync.up.tasks

import com.google.common.truth.Truth.*
import com.simprints.core.tools.time.TimeHelper
import com.simprints.core.tools.time.Timestamp
import com.simprints.core.tools.utils.randomUUID
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.authstore.exceptions.RemoteDbNotSignedInException
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.Project
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.config.store.models.ProjectWithConfig
import com.simprints.infra.config.store.models.SynchronizationConfiguration
import com.simprints.infra.config.store.models.UpSynchronizationConfiguration
import com.simprints.infra.events.EventRepository
import com.simprints.infra.events.event.domain.models.Event
import com.simprints.infra.events.event.domain.models.EventUpSyncRequestEvent
import com.simprints.infra.events.event.domain.models.scope.EventScope
import com.simprints.infra.eventsync.event.remote.models.session.ApiEventScope
import com.simprints.infra.events.event.domain.models.scope.EventScopeType
import com.simprints.infra.events.sampledata.SampleDefaults.DEFAULT_PROJECT_ID
import com.simprints.infra.events.sampledata.SampleDefaults.GUID1
import com.simprints.infra.events.sampledata.SampleDefaults.GUID2
import com.simprints.infra.events.sampledata.SampleDefaults.GUID3
import com.simprints.infra.events.sampledata.SampleDefaults.GUID4
import com.simprints.infra.events.sampledata.createAlertScreenEvent
import com.simprints.infra.events.sampledata.createAuthenticationEvent
import com.simprints.infra.events.sampledata.createBiometricReferenceCreationEvent
import com.simprints.infra.events.sampledata.createEnrolmentEventV2
import com.simprints.infra.events.sampledata.createEnrolmentEventV4
import com.simprints.infra.events.sampledata.createEventWithSessionId
import com.simprints.infra.events.sampledata.createFaceCaptureBiometricsEvent
import com.simprints.infra.events.sampledata.createFingerprintCaptureBiometricsEvent
import com.simprints.infra.events.sampledata.createPersonCreationEvent
import com.simprints.infra.events.sampledata.createSessionScope
import com.simprints.infra.eventsync.SampleSyncScopes
import com.simprints.infra.eventsync.event.remote.EventRemoteDataSource
import com.simprints.infra.eventsync.event.remote.exceptions.TooManyRequestsException
import com.simprints.infra.eventsync.event.usecases.MapDomainEventScopeToApiUseCase
import com.simprints.infra.eventsync.exceptions.TryToUploadEventsForNotSignedProject
import com.simprints.infra.eventsync.status.up.EventUpSyncScopeRepository
import com.simprints.infra.eventsync.status.up.domain.EventUpSyncOperation
import com.simprints.infra.eventsync.status.up.domain.EventUpSyncOperation.UpSyncState
import com.simprints.infra.network.exceptions.BackendMaintenanceException
import com.simprints.infra.network.exceptions.NetworkConnectionException
import com.simprints.infra.network.exceptions.SyncCloudIntegrationException
import io.mockk.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

internal class EventUpSyncTaskTest {
    private val operation = SampleSyncScopes.projectUpSyncScope.operation

    private lateinit var eventUpSyncTask: EventUpSyncTask

    @MockK
    private lateinit var eventUpSyncScopeRepository: EventUpSyncScopeRepository

    @MockK
    lateinit var authStore: AuthStore

    @MockK
    lateinit var eventRepo: EventRepository

    @MockK
    lateinit var eventRemoteDataSource: EventRemoteDataSource

    @MockK
    private lateinit var timeHelper: TimeHelper

    @MockK
    private lateinit var synchronizationConfiguration: SynchronizationConfiguration

    @MockK
    private lateinit var projectWithConfig: ProjectWithConfig

    @MockK
    private lateinit var projectConfiguration: ProjectConfiguration

    @MockK
    private lateinit var project: Project

    @MockK
    private lateinit var configRepository: ConfigRepository

    @MockK
    private lateinit var eventScope: EventScope

    @MockK
    private lateinit var mapDomainEventScopeToApiUseCase: MapDomainEventScopeToApiUseCase

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)

        every { timeHelper.now() } returns NOW
        every { authStore.signedInProjectId } returns DEFAULT_PROJECT_ID

        every { synchronizationConfiguration.up.simprints.batchSizes } returns UpSynchronizationConfiguration.UpSyncBatchSizes(
            sessions = 10,
            eventUpSyncs = 10,
            eventDownSyncs = 10,
            sampleUpSyncs = 10,
            devices = 10,
        )
        coEvery { configRepository.refreshProject(any()) } returns projectWithConfig
        every { projectWithConfig.project } returns project
        every { projectWithConfig.configuration } returns projectConfiguration
        every { projectConfiguration.synchronization } returns synchronizationConfiguration
        coEvery { configRepository.getProjectConfiguration() } returns projectConfiguration
        coEvery { configRepository.getProject() } returns project
        every { project.id } returns DEFAULT_PROJECT_ID

        eventUpSyncTask = EventUpSyncTask(
            authStore = authStore,
            eventUpSyncScopeRepo = eventUpSyncScopeRepository,
            eventRepository = eventRepo,
            eventRemoteDataSource = eventRemoteDataSource,
            timeHelper = timeHelper,
            configRepository = configRepository,
            mapDomainEventScopeToApiUseCase = mapDomainEventScopeToApiUseCase,
        )
    }

    @Test
    fun `upload fetches events for all provided closed sessions`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 2 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
            createSessionScope(GUID2),
        )
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))
        coEvery {
            eventRepo.getEventsFromScope(GUID2)
        } returns listOf(createEventWithSessionId(GUID2, GUID2))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 2) { eventRepo.getEventsFromScope(any()) }
    }

    @Test
    fun `upload events in batches of provided size`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)
        every { synchronizationConfiguration.up.simprints.batchSizes } returns UpSynchronizationConfiguration.UpSyncBatchSizes(
            sessions = 2,
            eventUpSyncs = 2,
            eventDownSyncs = 2,
            sampleUpSyncs = 2,
            devices = 2,
        )

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 3 andThen 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
            createSessionScope(GUID2),
            createSessionScope(GUID3),
        )
        coEvery {
            eventRepo.getEventsFromScope(any())
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 2) { eventRemoteDataSource.post(any(), any(), any()) }
    }

    @Test
    fun `given a large DB scopes are read in batches`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)
        val batchSize = 2
        every { synchronizationConfiguration.up.simprints.batchSizes } returns UpSynchronizationConfiguration.UpSyncBatchSizes(
            sessions = batchSize,
            eventUpSyncs = batchSize,
            eventDownSyncs = batchSize,
            sampleUpSyncs = batchSize,
            devices = batchSize,
        )

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        var sessionCount = 1000 + batchSize
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } answers {
            sessionCount -= batchSize
            sessionCount
        }
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
            createSessionScope(GUID2),
        )
        coEvery {
            eventRepo.getEventsFromScope(any())
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = (sessionCount - batchSize) / batchSize) { eventRepo.getClosedEventScopes(EventScopeType.SESSION, batchSize) }
    }

    @Test
    fun `upload out-of-session events in correct fields`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)
        every { synchronizationConfiguration.up.simprints.batchSizes } returns UpSynchronizationConfiguration.UpSyncBatchSizes(
            sessions = 5,
            eventUpSyncs = 5,
            eventDownSyncs = 5,
            sampleUpSyncs = 5,
            devices = 5,
        )

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.DOWN_SYNC) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.DOWN_SYNC, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.UP_SYNC) } returns 2 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.UP_SYNC, any()) } returns listOf(
            createSessionScope(GUID2),
            createSessionScope(GUID3),
        )
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SAMPLE_UP_SYNC) } returns 3 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SAMPLE_UP_SYNC, any()) } returns listOf(
            createSessionScope(GUID1),
            createSessionScope(GUID2),
            createSessionScope(GUID3),
        )
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.DEVICE) } returns 4 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.DEVICE, any()) } returns listOf(
            createSessionScope(GUID1),
            createSessionScope(GUID2),
            createSessionScope(GUID3),
            createSessionScope(GUID4),
        )
        coEvery {
            eventRepo.getEventsFromScope(any())
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify {
            eventRemoteDataSource.post(any(), any(), match { it.eventDownSyncs.size == 1 })
            eventRemoteDataSource.post(any(), any(), match { it.eventUpSyncs.size == 2 })
            eventRemoteDataSource.post(any(), any(), match { it.sampleUpSyncs.size == 3 })
            eventRemoteDataSource.post(any(), any(), match { it.devices.size == 4 })
        }
    }

    @Test
    fun `upload should not filter any session events on upload`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery { eventRepo.getEventsFromScope(any()) } returns listOf(
            createAuthenticationEvent(),
            createEnrolmentEventV2(),
        )

        eventUpSyncTask.upSync(operation, eventScope).toList()
        val capturedRequest = slot<List<Event>>()
        coVerify(exactly = 1) {
            mapDomainEventScopeToApiUseCase(any(), capture(capturedRequest), any())
        }
        assertThat(capturedRequest.captured).hasSize(2)
    }

    @Test
    fun `upload should filter biometric session events on upload`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ONLY_BIOMETRICS)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery { eventRepo.getEventsFromScope(any()) } returns listOf(
            createAuthenticationEvent(),
            createAlertScreenEvent(),
            // only following should be uploaded
            createEnrolmentEventV2(),
            createEnrolmentEventV4(),
            createPersonCreationEvent(),
            createFingerprintCaptureBiometricsEvent(),
            createFaceCaptureBiometricsEvent(),
        )

        eventUpSyncTask.upSync(operation, eventScope).toList()

        val capturedRequest = slot<List<Event>>()
        coVerify(exactly = 1) {
            mapDomainEventScopeToApiUseCase(any(), capture(capturedRequest), any())
        }
        assertThat(capturedRequest.captured).hasSize(5)
    }

    @Test
    fun `upload should filter analytics session events on upload`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ONLY_ANALYTICS)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery { eventRepo.getEventsFromScope(any()) } returns listOf(
            createFingerprintCaptureBiometricsEvent(),
            createFaceCaptureBiometricsEvent(),
            // only following should be uploaded
            createPersonCreationEvent(),
            createEnrolmentEventV2(),
            createEnrolmentEventV4(),
            createAlertScreenEvent(),
            createBiometricReferenceCreationEvent(),
        )

        eventUpSyncTask.upSync(operation, eventScope).toList()

        val capturedRequest = slot<List<Event>>()
        coVerify(exactly = 1) {
            mapDomainEventScopeToApiUseCase(any(), capture(capturedRequest), any())
        }
        assertThat(capturedRequest.captured).hasSize(5)
    }

    @Test(expected = TryToUploadEventsForNotSignedProject::class)
    fun `should not upload sessions for not signed project`() = runTest {
        eventUpSyncTask.upSync(EventUpSyncOperation(randomUUID()), eventScope).toList()
    }

    @Test(expected = IllegalStateException::class)
    fun `should not upload sessions if missing project`() = runTest {
        coEvery { configRepository.getProject() } returns null
        eventUpSyncTask.upSync(operation, eventScope).toList()
    }

    @Test
    fun `when upload succeeds it should delete session events`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 2 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
            createSessionScope(GUID2),
        )
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))
        coEvery {
            eventRepo.getEventsFromScope(GUID2)
        } returns listOf(createEventWithSessionId(GUID2, GUID2))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        val capturedRequest = slot<List<String>>()
        coVerify {
            eventRepo.deleteEventScopes(capture(capturedRequest))
        }
        assertThat(capturedRequest.captured).hasSize(2)
    }

    @Test
    fun `upload in progress should emit progress`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 2 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
            createSessionScope(GUID2),
        )
        coEvery { eventRepo.getEventsFromScope(GUID1) } returns listOf(
            createEventWithSessionId(GUID1, GUID1),
        )
        coEvery { eventRepo.getEventsFromScope(GUID2) } returns listOf(
            createEnrolmentEventV2(),
            createEnrolmentEventV4(),
            createAlertScreenEvent(),
        )

        val progress = eventUpSyncTask.upSync(operation, eventScope).toList()

        assertThat(progress[0].operation.lastState).isEqualTo(UpSyncState.RUNNING)
        assertThat(progress[1].operation.lastState).isEqualTo(UpSyncState.RUNNING)
        assertThat(progress[2].operation.lastState).isEqualTo(UpSyncState.COMPLETE)
    }

    @Test
    fun `when upload fails due to generic error should not delete session events`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns listOf(createSessionScope(GUID1))
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        coEvery { eventRemoteDataSource.post(any(), any(), any()) } throws Throwable("")

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 0) { eventRepo.deleteEventScope(any()) }
    }

    @Test
    fun `when upload fails due to network issue should not delete session events`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        coEvery {
            eventRemoteDataSource.post(any(), any(), any())
        } throws NetworkConnectionException(
            cause = Exception(),
        )

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 0) { eventRepo.deleteEventScope(any()) }
    }

    @Test
    fun `when upload fails due to network issue should stop retrying instead of looping indefinitely`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        // Scopes remain closed forever since the failed upload is never deleted,
        // simulating a device that stays offline.
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        coEvery {
            eventRemoteDataSource.post(any(), any(), any())
        } throws NetworkConnectionException(
            cause = Exception(),
        )

        eventUpSyncTask.upSync(operation, eventScope).toList()

        // Only a single attempt (and a single failure event) should be recorded per sync run,
        // instead of spinning in a tight loop and logging duplicate events while offline.
        coVerify(exactly = 1) { eventRemoteDataSource.post(any(), any(), any()) }
        coVerify(exactly = 1) { eventRepo.addOrUpdateEvent(eventScope, any<EventUpSyncRequestEvent>()) }
    }

    @Test(expected = CancellationException::class)
    fun `when upload is cancelled it should rethrow instead of treating it as a failed request`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        coEvery {
            eventRemoteDataSource.post(any(), any(), any())
        } throws CancellationException("Upload was cancelled")

        try {
            eventUpSyncTask.upSync(operation, eventScope).toList()
        } finally {
            // The exception should propagate straight out of the request try/catch
            coVerify(exactly = 0) { eventRepo.deleteEventScopes(any()) }
            coVerify(exactly = 0) { eventRepo.addOrUpdateEvent(eventScope, any<EventUpSyncRequestEvent>()) }
        }
    }

    @Test(expected = CancellationException::class)
    fun `when upload is cancelled it should stop uploading remaining scope types`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.UP_SYNC) } returns 1
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.DOWN_SYNC) } returns 1
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SAMPLE_UP_SYNC) } returns 1
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns listOf(createSessionScope(GUID1))
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        coEvery {
            eventRemoteDataSource.post(any(), any(), any())
        } throws CancellationException("Upload was cancelled")

        try {
            eventUpSyncTask.upSync(operation, eventScope).toList()
        } finally {
            // Cancellation aborts the whole upSync flow immediately, so only the first
            // scope type attempted its (single) request before the rest were abandoned.
            coVerify(exactly = 1) { eventRemoteDataSource.post(any(), any(), any()) }
        }
    }

    @Test
    fun `upload should not dump events when fetch fails`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns listOf(createSessionScope(GUID1))
        coEvery { eventRepo.getEventsFromScope(GUID1) } throws IllegalStateException()

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 0) {
            eventRemoteDataSource.post(any(), any(), any())
            eventRemoteDataSource.dumpInvalidEvents(any(), any())
            eventRepo.deleteEventScope(GUID1)
        }
    }

    @Test
    fun `upload should dump invalid events and delete the events`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns listOf(createSessionScope(GUID1))
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } throws SerializationException("", mockk(relaxed = true))

        coEvery { eventRepo.getEventsJsonFromScope(GUID1) } returns listOf("{}")

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 0) { eventRemoteDataSource.post(any(), any(), any()) }
        coVerify {
            eventRepo.getEventsJsonFromScope(any())
            eventRemoteDataSource.dumpInvalidEvents(any(), any())
            eventRepo.deleteEventScope(GUID1)
        }
    }

    @Test
    fun `fail dump of invalid events should not delete the events`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns listOf(createSessionScope(GUID1))
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } throws SerializationException("", mockk(relaxed = true))

        coEvery { eventRepo.getEventsJsonFromScope(GUID1) } returns listOf("{}")
        coEvery { eventRemoteDataSource.dumpInvalidEvents(any(), any()) } throws HttpException(
            Response.error<String>(503, "".toResponseBody(null)),
        )

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 0) {
            eventRemoteDataSource.post(any(), any(), any())
            eventRepo.deleteEventScope(GUID1)
        }

        coVerify {
            eventRepo.getEventsJsonFromScope(any())
            eventRemoteDataSource.dumpInvalidEvents(any(), any())
        }
    }

    @Test
    fun `upload should dump scopes of another project and upload the rest`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 2 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1, projectId = OTHER_PROJECT_ID),
            createSessionScope(GUID2),
        )
        coEvery { eventRepo.getEventsFromScope(GUID1) } returns listOf(createEventWithSessionId(GUID1, GUID1))
        coEvery { eventRepo.getEventsFromScope(GUID2) } returns listOf(createEventWithSessionId(GUID2, GUID2))
        coEvery { eventRepo.getEventsJsonFromScope(GUID1) } returns listOf("{}")
        coEvery { mapDomainEventScopeToApiUseCase(any(), any(), any()) } answers {
            mockk<ApiEventScope>(relaxed = true) { every { id } returns firstArg<EventScope>().id }
        }

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 1) { eventRemoteDataSource.dumpInvalidEvents(DEFAULT_PROJECT_ID, any()) }
        coVerify(exactly = 1) { eventRepo.deleteEventScope(GUID1) }
        coVerify(exactly = 0) { mapDomainEventScopeToApiUseCase(match { it.id == GUID1 }, any(), any()) }
        coVerify(exactly = 1) { eventRemoteDataSource.post(any(), DEFAULT_PROJECT_ID, any()) }
        coVerify { eventRepo.deleteEventScopes(listOf(GUID2)) }
    }

    @Test
    fun `failed dump of scopes of another project should not delete them or loop indefinitely`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        // The scope is never removed, so the count would stay the same forever
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1, projectId = OTHER_PROJECT_ID),
        )
        coEvery { eventRepo.getEventsFromScope(GUID1) } returns listOf(createEventWithSessionId(GUID1, GUID1))
        coEvery { eventRepo.getEventsJsonFromScope(GUID1) } returns listOf("{}")
        coEvery { eventRemoteDataSource.dumpInvalidEvents(any(), any()) } throws SyncCloudIntegrationException(
            cause = Exception(),
        )

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 1) { eventRemoteDataSource.dumpInvalidEvents(any(), any()) }
        coVerify(exactly = 0) {
            eventRemoteDataSource.post(any(), any(), any())
            eventRepo.deleteEventScope(GUID1)
        }
    }

    @Test
    fun `upSync should emit a failure if data fetch fails`() = runTest {
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } throws IllegalStateException()

        val progress = eventUpSyncTask.upSync(operation, eventScope).toList()

        assertThat(progress.first().operation.lastState).isEqualTo(UpSyncState.FAILED)
        coVerify(exactly = 1) { eventUpSyncScopeRepository.insertOrUpdate(any()) }
    }

    @Test
    fun `upSync should log network failures and continue execution`() = runTest {
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery { eventRemoteDataSource.post(any(), any(), any()) } throws HttpException(
            Response.error<ResponseBody>(427, "".toResponseBody(null)),
        )

        val progress = eventUpSyncTask.upSync(operation, eventScope).toList()

        assertThat(progress.first().operation.lastState).isEqualTo(UpSyncState.RUNNING)
        assertThat(progress.last().operation.lastState).isEqualTo(UpSyncState.COMPLETE)
        coVerify(exactly = 1) {
            eventRepo.addOrUpdateEvent(
                any(),
                match {
                    it is EventUpSyncRequestEvent && !it.payload.errorType.isNullOrEmpty()
                },
            )
        }
    }

    @Test
    fun `upload should save request event for each upload request`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 2 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
            createSessionScope(GUID2),
        )
        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))
        coEvery {
            eventRepo.getEventsFromScope(GUID2)
        } returns listOf(createEventWithSessionId(GUID2, GUID2))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 1) {
            eventRepo.addOrUpdateEvent(
                any(),
                match {
                    it is EventUpSyncRequestEvent && it.payload.content.sessionCount == 2
                },
            )
        }
    }

    @Test
    fun `upload fetches events for all non-session scopes`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.UP_SYNC) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.UP_SYNC, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.DOWN_SYNC) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.DOWN_SYNC, any()) } returns listOf(
            createSessionScope(GUID2),
        )
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SAMPLE_UP_SYNC) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SAMPLE_UP_SYNC, any()) } returns listOf(
            createSessionScope(GUID3),
        )

        coEvery {
            eventRepo.getEventsFromScope(GUID1)
        } returns listOf(createEventWithSessionId(GUID1, GUID1))
        coEvery {
            eventRepo.getEventsFromScope(GUID2)
        } returns listOf(createEventWithSessionId(GUID2, GUID2))
        coEvery {
            eventRepo.getEventsFromScope(GUID3)
        } returns listOf(createEventWithSessionId(GUID3, GUID3))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 3) { eventRepo.getEventsFromScope(any()) }
    }

    @Test
    fun `upload reports separate events for session and out-of-session scopes`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)

        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SESSION) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SESSION, any()) } returns listOf(
            createSessionScope(GUID1),
        )
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.UP_SYNC) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.UP_SYNC, any()) } returns listOf(
            createSessionScope(GUID2),
        )
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.DOWN_SYNC) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.DOWN_SYNC, any()) } returns listOf(
            createSessionScope(GUID3),
        )
        coEvery { eventRepo.getClosedEventScopesCount(EventScopeType.SAMPLE_UP_SYNC) } returns 1 andThen 0
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.SAMPLE_UP_SYNC, any()) } returns listOf(
            createSessionScope(GUID4),
        )
        coEvery {
            eventRepo.getEventsFromScope(any())
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 4) { eventRepo.getClosedEventScopes(any(), any()) }
        coVerify(exactly = 4) { eventRepo.addOrUpdateEvent(any(), any()) }

        coVerify(exactly = 1) {
            eventRepo.addOrUpdateEvent(
                any(),
                match {
                    it is EventUpSyncRequestEvent && it.payload.content.sessionCount == 1
                },
            )
            eventRepo.addOrUpdateEvent(
                any(),
                match {
                    it is EventUpSyncRequestEvent && it.payload.content.sampleUpSyncCount == 1
                },
            )
            eventRepo.addOrUpdateEvent(
                any(),
                match {
                    it is EventUpSyncRequestEvent && it.payload.content.eventUpSyncCount == 1
                },
            )
            eventRepo.addOrUpdateEvent(
                any(),
                match {
                    it is EventUpSyncRequestEvent && it.payload.content.eventDownSyncCount == 1
                },
            )
        }
    }

    @Test
    fun `upload does not reports events if only up-sync scopes are present to upload`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()
        coEvery { eventRepo.getClosedEventScopes(EventScopeType.UP_SYNC, any()) } returns listOf(
            createSessionScope(GUID2),
        )
        coEvery {
            eventRepo.getEventsFromScope(any())
        } returns listOf(createEventWithSessionId(GUID1, GUID1))

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 0) { eventRepo.addOrUpdateEvent(any(), any()) }
    }

    @Test
    fun `upload does not reports events if no scopes to upload`() = runTest {
        setUpSyncKind(UpSynchronizationConfiguration.UpSynchronizationKind.ALL)
        coEvery { eventRepo.getClosedEventScopes(any(), any()) } returns emptyList()

        eventUpSyncTask.upSync(operation, eventScope).toList()

        coVerify(exactly = 0) { eventRepo.addOrUpdateEvent(any(), any()) }
    }

    @Test(expected = RemoteDbNotSignedInException::class)
    fun `upSync should throw up if RemoteDbNotSignedInException occurs`() = runTest {
        coEvery { eventRepo.getClosedEventScopesCount(any()) } throws RemoteDbNotSignedInException()

        eventUpSyncTask.upSync(operation, eventScope).toList()
    }

    @Test(expected = BackendMaintenanceException::class)
    fun `upSync should throw up if BackendMaintenanceException occurs`() = runTest {
        coEvery { eventRepo.getClosedEventScopesCount(any()) } throws BackendMaintenanceException(estimatedOutage = null)

        eventUpSyncTask.upSync(operation, eventScope).toList()
    }

    @Test(expected = SyncCloudIntegrationException::class)
    fun `upSync should throw up if SyncCloudIntegrationException occurs`() = runTest {
        coEvery { eventRepo.getClosedEventScopesCount(any()) } throws SyncCloudIntegrationException("", Throwable())

        eventUpSyncTask.upSync(operation, eventScope).toList()
    }

    @Test(expected = TooManyRequestsException::class)
    fun `upSync should throw up if TooManyRequestsException occurs`() = runTest {
        coEvery { eventRepo.getClosedEventScopesCount(any()) } throws TooManyRequestsException()

        eventUpSyncTask.upSync(operation, eventScope).toList()
    }

    @Test(expected = CancellationException::class)
    fun `upSync should rethrow CancellationException without marking the operation as failed`() = runTest {
        coEvery { eventRepo.getClosedEventScopesCount(any()) } throws CancellationException("Job was cancelled")

        try {
            eventUpSyncTask.upSync(operation, eventScope).toList()
        } finally {
            coVerify(exactly = 0) {
                eventUpSyncScopeRepository.insertOrUpdate(match { it.lastState == UpSyncState.FAILED })
            }
        }
    }

    private fun setUpSyncKind(kind: UpSynchronizationConfiguration.UpSynchronizationKind) {
        every { synchronizationConfiguration.up.simprints.kind } returns kind
    }

    companion object {
        private val NOW = Timestamp(1000L)
        private const val OTHER_PROJECT_ID = "other-project-id"
    }
}
