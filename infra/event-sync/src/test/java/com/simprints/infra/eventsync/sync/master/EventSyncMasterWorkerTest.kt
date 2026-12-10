package com.simprints.infra.eventsync.sync.master

import android.content.Context
import androidx.test.core.app.ApplicationProvider.*
import androidx.test.ext.junit.runners.*
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.ListenableWorker.Result.Success
import androidx.work.Operation
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkContinuation
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.google.common.truth.Truth.*
import com.google.common.util.concurrent.ListenableFuture
import com.simprints.core.tools.time.TimeHelper
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.DownSynchronizationConfiguration
import com.simprints.infra.config.store.models.Frequency
import com.simprints.infra.config.store.models.Frequency.ONLY_PERIODICALLY_UP_SYNC
import com.simprints.infra.config.store.models.Frequency.PERIODICALLY
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.config.store.models.ProjectState
import com.simprints.infra.config.store.models.SynchronizationConfiguration
import com.simprints.infra.config.store.models.UpSynchronizationConfiguration.SimprintsUpSynchronizationConfiguration
import com.simprints.infra.config.store.models.UpSynchronizationConfiguration.UpSynchronizationKind.ALL
import com.simprints.infra.config.store.models.UpSynchronizationConfiguration.UpSynchronizationKind.NONE
import com.simprints.infra.events.EventRepository
import com.simprints.infra.events.event.domain.models.scope.EventScopeType
import com.simprints.infra.eventsync.sync.common.EventSyncCache
import com.simprints.infra.eventsync.sync.common.MASTER_SYNC_SCHEDULER_PERIODIC_TIME
import com.simprints.infra.eventsync.sync.common.TAG_MASTER_SYNC_ID
import com.simprints.infra.eventsync.sync.common.TAG_SUBJECTS_SYNC_ALL_WORKERS
import com.simprints.infra.eventsync.sync.down.CommCareEventSyncWorkersBuilder
import com.simprints.infra.eventsync.sync.down.SimprintsEventDownSyncWorkersBuilder
import com.simprints.infra.eventsync.sync.up.EventUpSyncWorkersBuilder
import com.simprints.infra.security.SecurityManager
import com.simprints.infra.security.exceptions.RootedDeviceException
import com.simprints.testtools.common.coroutines.TestCoroutineRule
import io.mockk.*
import io.mockk.impl.annotations.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
internal class EventSyncMasterWorkerTest {
    companion object {
        private const val UNIQUE_SYNC_ID = "uniqueId"
    }

    @get:Rule
    val testCoroutineRule = TestCoroutineRule()

    private val ctx: Context = getApplicationContext()

    @MockK
    lateinit var continuationAfterStart: WorkContinuation

    @MockK
    lateinit var continuationAfterUp: WorkContinuation

    @MockK
    lateinit var continuationAfterDown: WorkContinuation

    @MockK
    lateinit var continuationAfterEnd: WorkContinuation

    @MockK
    lateinit var workManager: WorkManager

    @MockK
    lateinit var startSyncReporterWorker: OneTimeWorkRequest

    @MockK
    lateinit var endSyncReporterWorker: OneTimeWorkRequest

    @MockK
    lateinit var upSyncWorker: OneTimeWorkRequest

    @MockK
    lateinit var simprintsDownSyncWorker: OneTimeWorkRequest

    @MockK
    lateinit var commCareDownSyncWorker: OneTimeWorkRequest

    @MockK
    lateinit var simprintsDownSyncWorkerBuilder: SimprintsEventDownSyncWorkersBuilder

    @MockK
    lateinit var commCareDownSyncWorkerBuilder: CommCareEventSyncWorkersBuilder

    @MockK
    lateinit var upSyncWorkerBuilder: EventUpSyncWorkersBuilder

    @MockK
    lateinit var eventSyncSubMasterWorkersBuilder: EventSyncSubMasterWorkersBuilder

    @MockK
    lateinit var eventSyncCache: EventSyncCache

    @MockK
    lateinit var bfsidUpSynchronizationConfiguration: SimprintsUpSynchronizationConfiguration

    @MockK
    lateinit var synchronizationConfiguration: SynchronizationConfiguration

    @MockK
    lateinit var projectConfiguration: ProjectConfiguration

    @MockK
    lateinit var configRepository: ConfigRepository

    @MockK
    lateinit var timeHelper: TimeHelper

    @MockK
    lateinit var eventRepository: EventRepository

    @RelaxedMockK
    private lateinit var securityManager: SecurityManager

    private lateinit var masterWorker: EventSyncMasterWorker

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)

        val config = Configuration.Builder().build()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx, config)

        workManager = spyk(WorkManager.getInstance(ctx))
        mockkObject(WorkManager.Companion)

        every { WorkManager.getInstance(ctx) } returns workManager

        every { workManager.beginWith(startSyncReporterWorker) } returns continuationAfterStart

        every { continuationAfterStart.then(match<List<OneTimeWorkRequest>> { it.contains(upSyncWorker) }) } returns continuationAfterUp

        every {
            continuationAfterStart.then(
                match<List<OneTimeWorkRequest>> {
                    it.contains(simprintsDownSyncWorker) || it.contains(
                        commCareDownSyncWorker,
                    )
                },
            )
        } returns continuationAfterDown
        every {
            continuationAfterUp.then(
                match<List<OneTimeWorkRequest>> {
                    it.contains(simprintsDownSyncWorker) || it.contains(
                        commCareDownSyncWorker,
                    )
                },
            )
        } returns continuationAfterDown

        every { continuationAfterStart.then(endSyncReporterWorker) } returns continuationAfterEnd
        every { continuationAfterUp.then(endSyncReporterWorker) } returns continuationAfterEnd
        every { continuationAfterDown.then(endSyncReporterWorker) } returns continuationAfterEnd

        every { continuationAfterEnd.enqueue() } returns mockk(relaxed = true)

        coEvery { simprintsDownSyncWorkerBuilder.buildDownSyncWorkerChain(any(), any()) } returns listOf(simprintsDownSyncWorker)
        coEvery { commCareDownSyncWorkerBuilder.buildDownSyncWorkerChain(any(), any()) } returns listOf(commCareDownSyncWorker)
        coEvery { upSyncWorkerBuilder.buildUpSyncWorkerChain(any(), any()) } returns listOf(upSyncWorker)
        every { eventSyncSubMasterWorkersBuilder.buildStartSyncReporterWorker(any()) } returns startSyncReporterWorker
        every { eventSyncSubMasterWorkersBuilder.buildEndSyncReporterWorker(any(), any(), any()) } returns endSyncReporterWorker

        every { synchronizationConfiguration.up.simprints } returns bfsidUpSynchronizationConfiguration
        every { projectConfiguration.projectId } returns "projectId"
        every { projectConfiguration.synchronization } returns synchronizationConfiguration
        coEvery { configRepository.getProjectConfiguration() } returns projectConfiguration

        masterWorker = spyk(
            EventSyncMasterWorker(
                appContext = ctx,
                params = mockk(relaxed = true) {
                    every { tags } returns setOf(MASTER_SYNC_SCHEDULER_PERIODIC_TIME)
                    every { inputData.getBoolean(EventSyncMasterWorker.IS_DOWN_SYNC_ALLOWED, true) } returns true
                },
                simprintsDownSyncWorkerBuilder = simprintsDownSyncWorkerBuilder,
                commCareDownSyncWorkerBuilder = commCareDownSyncWorkerBuilder,
                upSyncWorkerBuilder = upSyncWorkerBuilder,
                configRepository = configRepository,
                eventSyncCache = eventSyncCache,
                eventSyncSubMasterWorkersBuilder = eventSyncSubMasterWorkersBuilder,
                timeHelper = timeHelper,
                dispatcher = testCoroutineRule.testCoroutineDispatcher,
                securityManager = securityManager,
                eventRepository = eventRepository,
            ),
        )

        coEvery { masterWorker["showProgressNotification"]() } returns Unit
    }

    @Test
    fun `doWork should fail if device is rooted`() = runTest {
        coEvery { securityManager.checkIfDeviceIsRooted() } throws RootedDeviceException()
        val result = masterWorker.doWork()
        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
    }

    @Test
    fun `doWork should do nothing if it can't up or down sync to BFSID`() = runTest {
        canDownSyncFromSimprints(false)
        canUpSync(false)

        val uniqueSyncId = masterWorker.uniqueSyncId
        val result = masterWorker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        coVerify(exactly = 0) {
            eventSyncCache.clearProgresses()
            eventRepository.createEventScope(any(), any())
        }
        assertUpSyncWorkerPresence(false, uniqueSyncId)
        assertSimprintsDownSyncWorkerPresence(false, uniqueSyncId)
        assertWorkerChainBuild(false, uniqueSyncId)
    }

    @Test
    fun `doWork should only enqueue the up sync worker it can't down sync to BFSID`() = runTest {
        shouldSyncRun(false)
        canDownSyncFromSimprints(false)
        canUpSync(true)

        val uniqueSyncId = masterWorker.uniqueSyncId
        val result = masterWorker.doWork()

        assertThat(result).isEqualTo(
            ListenableWorker.Result.success(
                workDataOf(
                    EventSyncMasterWorker.OUTPUT_LAST_SYNC_ID to uniqueSyncId,
                ),
            ),
        )

        coVerify(exactly = 1) {
            eventSyncCache.clearProgresses()
            eventRepository.createEventScope(EventScopeType.UP_SYNC, any())
        }
        assertUpSyncWorkerPresence(true, uniqueSyncId)
        assertSimprintsDownSyncWorkerPresence(false, uniqueSyncId)
        assertWorkerChainBuild(true, uniqueSyncId)

        verifyOrder {
            workManager.beginWith(startSyncReporterWorker)
            continuationAfterStart.then(match<List<OneTimeWorkRequest>> { it.contains(upSyncWorker) })
            continuationAfterUp.then(endSyncReporterWorker)
            continuationAfterEnd.enqueue()
        }
    }

    @Test
    fun `doWork should only enqueue the down sync worker it can't up sync to BFSID`() = runTest {
        shouldSyncRun(false)
        canDownSyncFromSimprints(true)
        canUpSync(false)

        val uniqueSyncId = masterWorker.uniqueSyncId
        val result = masterWorker.doWork()

        assertThat(result).isEqualTo(
            ListenableWorker.Result.success(
                workDataOf(
                    EventSyncMasterWorker.OUTPUT_LAST_SYNC_ID to uniqueSyncId,
                ),
            ),
        )

        coVerify(exactly = 1) {
            eventSyncCache.clearProgresses()
            eventRepository.createEventScope(EventScopeType.DOWN_SYNC, any())
        }

        assertUpSyncWorkerPresence(false, uniqueSyncId)
        assertSimprintsDownSyncWorkerPresence(true, uniqueSyncId)
        assertWorkerChainBuild(true, uniqueSyncId)

        verifyOrder {
            workManager.beginWith(startSyncReporterWorker)
            continuationAfterStart.then(match<List<OneTimeWorkRequest>> { it.contains(simprintsDownSyncWorker) })
            continuationAfterDown.then(endSyncReporterWorker)
            continuationAfterEnd.enqueue()
        }
    }

    @Test
    fun `doWork should enqueue the down and up sync worker it can sync to BFSID sequentially`() = runTest {
        shouldSyncRun(false)
        canDownSyncFromSimprints(true)
        canUpSync(true)

        val uniqueSyncId = masterWorker.uniqueSyncId
        val result = masterWorker.doWork()

        assertThat(result).isEqualTo(
            ListenableWorker.Result.success(
                workDataOf(
                    EventSyncMasterWorker.OUTPUT_LAST_SYNC_ID to uniqueSyncId,
                ),
            ),
        )

        coVerify(exactly = 1) { eventSyncCache.clearProgresses() }
        coVerify(exactly = 2) { eventRepository.createEventScope(any(), any()) }

        assertUpSyncWorkerPresence(true, uniqueSyncId)
        assertSimprintsDownSyncWorkerPresence(true, uniqueSyncId)
        assertWorkerChainBuild(true, uniqueSyncId)

        verifyOrder {
            workManager.beginWith(startSyncReporterWorker)
            continuationAfterStart.then(match<List<OneTimeWorkRequest>> { it.contains(upSyncWorker) })
            continuationAfterUp.then(match<List<OneTimeWorkRequest>> { it.contains(simprintsDownSyncWorker) })
            continuationAfterDown.then(endSyncReporterWorker)
            continuationAfterEnd.enqueue()
        }
    }

    @Test
    fun `doWork should enqueue the down sync worker if CommCare sync sequentially`() = runTest {
        shouldSyncRun(false)
        canDownSyncFromCommCare(true)
        canUpSync(true)

        val uniqueSyncId = masterWorker.uniqueSyncId
        val result = masterWorker.doWork()

        assertThat(result).isEqualTo(
            ListenableWorker.Result.success(
                workDataOf(
                    EventSyncMasterWorker.OUTPUT_LAST_SYNC_ID to uniqueSyncId,
                ),
            ),
        )

        coVerify(exactly = 1) { eventSyncCache.clearProgresses() }
        coVerify(exactly = 2) { eventRepository.createEventScope(any(), any()) }

        assertUpSyncWorkerPresence(true, uniqueSyncId)
        assertCommCareDownSyncWorkerPresence(true, uniqueSyncId)
        assertWorkerChainBuild(true, uniqueSyncId)

        verifyOrder {
            workManager.beginWith(startSyncReporterWorker)
            continuationAfterStart.then(match<List<OneTimeWorkRequest>> { it.contains(upSyncWorker) })
            continuationAfterUp.then(match<List<OneTimeWorkRequest>> { it.contains(commCareDownSyncWorker) })
            continuationAfterDown.then(endSyncReporterWorker)
            continuationAfterEnd.enqueue()
        }
    }

    @Test
    fun `doWork should not enqueue CommCare down sync worker when isDownSyncAllowed is false`() = runTest {
        val workerWithDownSyncDisabled = buildMasterWorker()
        shouldSyncRun(false)
        canDownSyncFromCommCare(true)
        canUpSync(true)

        val uniqueSyncId = workerWithDownSyncDisabled.uniqueSyncId
        val result = workerWithDownSyncDisabled.doWork()

        assertThat(result).isEqualTo(
            ListenableWorker.Result.success(
                workDataOf(
                    EventSyncMasterWorker.OUTPUT_LAST_SYNC_ID to uniqueSyncId,
                ),
            ),
        )

        coVerify(exactly = 1) { eventSyncCache.clearProgresses() }
        coVerify(exactly = 1) { eventRepository.createEventScope(EventScopeType.UP_SYNC, any()) }
        coVerify(exactly = 0) { eventRepository.createEventScope(EventScopeType.DOWN_SYNC, any()) }

        assertUpSyncWorkerPresence(true, uniqueSyncId)
        assertCommCareDownSyncWorkerPresence(false, uniqueSyncId)
    }

    @Test
    fun `doWork should not enqueue the workers is one is already running`() = runTest {
        shouldSyncRun(true)
        canDownSyncFromSimprints(true)
        canUpSync(false)

        val uniqueSyncId = masterWorker.uniqueSyncId
        val result = masterWorker.doWork()

        assertThat(result).isEqualTo(
            ListenableWorker.Result.success(
                workDataOf(
                    EventSyncMasterWorker.OUTPUT_LAST_SYNC_ID to UNIQUE_SYNC_ID,
                ),
            ),
        )

        coVerify(exactly = 0) { eventSyncCache.clearProgresses() }
        assertUpSyncWorkerPresence(false, uniqueSyncId)
        assertSimprintsDownSyncWorkerPresence(false, uniqueSyncId)
        assertWorkerChainBuild(false, uniqueSyncId)
    }

    @Test
    fun `concurrent doWork should start only one sync and not close the other sync's down-sync scope`() = runTest {
        var isSyncEnqueued = false
        every { workManager.getWorkInfosByTag(TAG_SUBJECTS_SYNC_ALL_WORKERS) } answers {
            mockk {
                every { get() } returns listOf(
                    mockk {
                        every { state } returns if (isSyncEnqueued) WorkInfo.State.ENQUEUED else WorkInfo.State.SUCCEEDED
                        every { tags } returns setOf("$TAG_MASTER_SYNC_ID$UNIQUE_SYNC_ID")
                    },
                )
            }
        }
        every { continuationAfterEnd.enqueue() } answers {
            isSyncEnqueued = true
            mockk(relaxed = true)
        }
        canDownSyncFromSimprints(true)
        canUpSync(false)
        val downSyncScopeCreated = CompletableDeferred<Unit>()
        coEvery { eventRepository.createEventScope(EventScopeType.DOWN_SYNC, any()) } coAnswers {
            downSyncScopeCreated.await()
            mockk(relaxed = true)
        }
        val secondMasterWorker = buildMasterWorker(isDownSyncAllowed = true)

        val jobs = listOf(
            launch { masterWorker.doWork() },
            launch { secondMasterWorker.doWork() },
        )
        runCurrent()
        downSyncScopeCreated.complete(Unit)
        jobs.joinAll()

        coVerify(exactly = 1) { eventRepository.closeAllOpenScopes(EventScopeType.DOWN_SYNC, null) }
        coVerify(exactly = 1) { eventRepository.createEventScope(EventScopeType.DOWN_SYNC, any()) }
        coVerify(exactly = 1) { simprintsDownSyncWorkerBuilder.buildDownSyncWorkerChain(any(), any()) }
    }

    @Test
    fun `concurrent doWork should not check for a running sync until the other sync's enqueue completes`() = runTest {
        // WorkManager only exposes the new chain as ENQUEUED once the enqueue operation completes
        val enqueueCalled = CountDownLatch(1)
        val enqueueCompleted = CountDownLatch(1)
        val syncStateChecks = AtomicInteger(0)
        val secondSyncStateCheck = CountDownLatch(1)
        every { workManager.getWorkInfosByTag(TAG_SUBJECTS_SYNC_ALL_WORKERS) } answers {
            if (syncStateChecks.incrementAndGet() == 2) secondSyncStateCheck.countDown()
            val isSyncEnqueued = enqueueCompleted.count == 0L
            mockk {
                every { get() } returns listOf(
                    mockk {
                        every { state } returns if (isSyncEnqueued) WorkInfo.State.ENQUEUED else WorkInfo.State.SUCCEEDED
                        every { tags } returns setOf("$TAG_MASTER_SYNC_ID$UNIQUE_SYNC_ID")
                    },
                )
            }
        }
        val enqueueResult = mockk<ListenableFuture<Operation.State.SUCCESS>> {
            every { get() } answers {
                enqueueCompleted.await()
                mockk()
            }
        }
        every { continuationAfterEnd.enqueue() } answers {
            enqueueCalled.countDown()
            mockk { every { result } returns enqueueResult }
        }
        canDownSyncFromSimprints(true)
        canUpSync(false)
        // Enqueue result is awaited by blocking, so workers need real threads
        val firstMasterWorker = buildMasterWorker(isDownSyncAllowed = true, dispatcher = Dispatchers.IO)
        val secondMasterWorker = buildMasterWorker(isDownSyncAllowed = true, dispatcher = Dispatchers.IO)

        try {
            val firstJob = launch(Dispatchers.IO) { firstMasterWorker.doWork() }
            assertThat(enqueueCalled.await(5, TimeUnit.SECONDS)).isTrue()
            val secondJob = launch(Dispatchers.IO) { secondMasterWorker.doWork() }

            assertThat(secondSyncStateCheck.await(500, TimeUnit.MILLISECONDS)).isFalse()

            enqueueCompleted.countDown()
            listOf(firstJob, secondJob).joinAll()
        } finally {
            enqueueCompleted.countDown()
        }

        coVerify(exactly = 1) { eventRepository.createEventScope(EventScopeType.DOWN_SYNC, any()) }
        coVerify(exactly = 1) { simprintsDownSyncWorkerBuilder.buildDownSyncWorkerChain(any(), any()) }
    }

    @Test
    fun `doWork should fail if there is an exception`() = runTest {
        coEvery { configRepository.getProjectConfiguration() } throws Throwable()
        val result = masterWorker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
    }

    @Test
    fun `event down sync should be disabled when project state is paused`() = runTest {
        val result = getIsEventDownSyncAllowedResult(
            projectState = ProjectState.PROJECT_PAUSED,
            syncConfig = PERIODICALLY,
        )
        assertThat(result).isInstanceOf(Success::class.java)
        verify(exactly = 0) { timeHelper.now() }
    }

    @Test
    fun `event down sync should be disabled when sync config is ONLY_PERIODICALLY_UP_SYNC`() = runTest {
        val result = getIsEventDownSyncAllowedResult(
            projectState = ProjectState.RUNNING,
            syncConfig = ONLY_PERIODICALLY_UP_SYNC,
        )
        assertThat(result).isInstanceOf(Success::class.java)
        verify(exactly = 0) { timeHelper.now() }
    }

    private suspend fun getIsEventDownSyncAllowedResult(
        projectState: ProjectState,
        syncConfig: Frequency,
    ): ListenableWorker.Result {
        coEvery { configRepository.getProject()?.state } returns projectState
        coEvery { configRepository.getProjectConfiguration() } returns mockk {
            every { projectId } returns "projectId"
            every { synchronization } returns mockk {
                every { down.simprints?.frequency } returns syncConfig
                every { up.simprints.kind } returns NONE
                every { down.commCare } returns null
            }
        }
        return masterWorker.doWork()
    }

    private fun shouldSyncRun(should: Boolean) {
        val workerState = if (should) WorkInfo.State.RUNNING else WorkInfo.State.SUCCEEDED
        every { workManager.getWorkInfosByTag(TAG_SUBJECTS_SYNC_ALL_WORKERS) } returns mockk {
            every { get() } returns listOf(
                mockk {
                    every { state } returns workerState
                    every { tags } returns setOf("$TAG_MASTER_SYNC_ID$UNIQUE_SYNC_ID")
                },
            )
        }
    }

    private fun canDownSyncFromSimprints(should: Boolean) {
        every { synchronizationConfiguration.down.simprints?.frequency } returns if (should) PERIODICALLY else ONLY_PERIODICALLY_UP_SYNC
        every { synchronizationConfiguration.down.commCare } returns null
    }

    private fun canDownSyncFromCommCare(should: Boolean) {
        every { synchronizationConfiguration.down.simprints } returns null
        every { synchronizationConfiguration.down.commCare } returns
            if (should) {
                DownSynchronizationConfiguration.CommCareDownSynchronizationConfiguration
            } else {
                null
            }
    }

    private fun canUpSync(should: Boolean) {
        every { bfsidUpSynchronizationConfiguration.kind } returns if (should) ALL else NONE
    }

    private fun assertWorkerChainBuild(
        isBuilt: Boolean,
        uniqueSyncId: String,
    ) {
        val times = if (isBuilt) 1 else 0
        verify(exactly = times) {
            eventSyncSubMasterWorkersBuilder.buildStartSyncReporterWorker(uniqueSyncId)
        }
        verify(exactly = times) {
            eventSyncSubMasterWorkersBuilder.buildEndSyncReporterWorker(uniqueSyncId, any(), any())
        }
    }

    private fun assertUpSyncWorkerPresence(
        isPresent: Boolean,
        uniqueSyncId: String,
    ) {
        val times = if (isPresent) 1 else 0
        coVerify(exactly = times) { upSyncWorkerBuilder.buildUpSyncWorkerChain(uniqueSyncId, any()) }
    }

    private fun assertSimprintsDownSyncWorkerPresence(
        isPresent: Boolean,
        uniqueSyncId: String,
    ) {
        val times = if (isPresent) 1 else 0
        coVerify(exactly = times) { simprintsDownSyncWorkerBuilder.buildDownSyncWorkerChain(uniqueSyncId, any()) }
    }

    private fun assertCommCareDownSyncWorkerPresence(
        isPresent: Boolean,
        uniqueSyncId: String,
    ) {
        val times = if (isPresent) 1 else 0
        coVerify(exactly = times) { commCareDownSyncWorkerBuilder.buildDownSyncWorkerChain(uniqueSyncId, any()) }
    }

    private fun buildMasterWorker(
        isDownSyncAllowed: Boolean = false,
        dispatcher: CoroutineDispatcher = testCoroutineRule.testCoroutineDispatcher,
    ): EventSyncMasterWorker = spyk(
        EventSyncMasterWorker(
            appContext = ctx,
            params = mockk(relaxed = true) {
                every { tags } returns setOf(MASTER_SYNC_SCHEDULER_PERIODIC_TIME)
                every { inputData.getBoolean(EventSyncMasterWorker.IS_DOWN_SYNC_ALLOWED, true) } returns isDownSyncAllowed
            },
            simprintsDownSyncWorkerBuilder = simprintsDownSyncWorkerBuilder,
            commCareDownSyncWorkerBuilder = commCareDownSyncWorkerBuilder,
            upSyncWorkerBuilder = upSyncWorkerBuilder,
            configRepository = configRepository,
            eventSyncCache = eventSyncCache,
            eventSyncSubMasterWorkersBuilder = eventSyncSubMasterWorkersBuilder,
            timeHelper = timeHelper,
            dispatcher = dispatcher,
            securityManager = securityManager,
            eventRepository = eventRepository,
        ),
    ).also {
        coEvery { it["showProgressNotification"]() } returns Unit
    }
}
