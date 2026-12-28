package com.simprints.infra.sync.logout

import com.simprints.core.broadcasts.InternalBroadcaster
import com.simprints.infra.authlogic.AuthManager
import com.simprints.infra.enrolment.records.repository.EnrolmentRecordRepository
import com.simprints.infra.enrolment.records.repository.local.migration.RealmToRoomMigrationFlagsStore
import com.simprints.infra.sync.ScheduleCommand
import com.simprints.infra.sync.SyncOrchestrator
import com.simprints.testtools.common.coroutines.TestCoroutineRule
import com.simprints.testtools.common.syntax.assertThrows
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.verify
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LogoutUseCaseTest {
    @get:Rule
    val testCoroutineRule = TestCoroutineRule()

    @MockK
    private lateinit var syncOrchestrator: SyncOrchestrator

    @MockK
    private lateinit var authManager: AuthManager

    @MockK
    private lateinit var flagsStore: RealmToRoomMigrationFlagsStore

    @MockK
    private lateinit var enrolmentRecordRepository: EnrolmentRecordRepository

    @MockK
    private lateinit var broadcaster: InternalBroadcaster

    private lateinit var useCase: LogoutUseCase

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        every { syncOrchestrator.execute(any<ScheduleCommand>()) } returns Job().apply { complete() }

        useCase = LogoutUseCase(
            syncOrchestrator = syncOrchestrator,
            authManager = authManager,
            flagsStore = flagsStore,
            enrolmentRecordRepository = enrolmentRecordRepository,
            broadcaster = broadcaster,
            ioDispatcher = testCoroutineRule.testCoroutineDispatcher,
        )
    }

    @Test
    fun `Fully logs out when called`() = runTest {
        useCase.invoke()

        verify { syncOrchestrator.execute(ScheduleCommand.Everything.unschedule()) }
        coVerify {
            syncOrchestrator.deleteEventSyncInfo()
            authManager.signOut()
        }
        verify { flagsStore.clearMigrationFlags() }
        coVerify { enrolmentRecordRepository.closeOpenDbConnection() }
        verify { broadcaster.loggedOut(false) }
    }

    @Test
    fun `sends logout broadcast if cleanup after sign out fails`() = runTest {
        coEvery { enrolmentRecordRepository.closeOpenDbConnection() } throws IllegalStateException("Failed")

        assertThrows<IllegalStateException> { useCase.invoke() }

        verify { broadcaster.loggedOut(false) }
    }

    @Test
    fun `does not send logout broadcast if sign out fails`() = runTest {
        coEvery { authManager.signOut() } throws IllegalStateException("Failed")

        assertThrows<IllegalStateException> { useCase.invoke() }

        verify(exactly = 0) { broadcaster.loggedOut(any()) }
    }

    @Test
    fun `sends logout broadcast with isProjectEnded=true when project ended`() = runTest {
        useCase.invoke(isProjectEnded = true)

        verify { broadcaster.loggedOut(true) }
    }
}
