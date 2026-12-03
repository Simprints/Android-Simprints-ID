package com.simprints.feature.dashboard.settings.about

import com.simprints.core.domain.common.Modality
import com.simprints.core.domain.tokenization.asTokenizableEncrypted
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.DownSynchronizationConfiguration
import com.simprints.infra.config.store.models.DownSynchronizationConfiguration.SimprintsDownSynchronizationConfiguration
import com.simprints.infra.config.store.models.IdentificationConfiguration
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import com.simprints.infra.config.store.models.UpSynchronizationConfiguration.UpSynchronizationKind
import com.simprints.infra.recent.user.activity.RecentUserActivityManager
import com.simprints.infra.recent.user.activity.domain.RecentUserActivity
import com.simprints.infra.sync.OneTime
import com.simprints.infra.sync.SyncOrchestrator
import com.simprints.infra.sync.devicestate.DeviceStateDataTracker
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Job

/**
 * Real [AboutViewModel]s for the tests of the About entry's scope and lifetime (PR-5 test rule: a `@BindValue` hands every ViewModel
 * store the same instance and hides a scope change). Each [create] builds a new ViewModel, as Hilt does for each ViewModel store that
 * asks for one, over a fake fingerprint project ("PROJECT" sync, "MODULE" search, up-sync to Simprints) and a fake device state.
 *
 * [settingsPassword] and [hasPendingEvents] are read when a ViewModel loads (its `init`) and on each logout request; [logouts] counts
 * the logout commands every ViewModel sent (the logout without pending data).
 */
internal class TestAboutViewModels {
    var settingsPassword: SettingsPasswordConfig = SettingsPasswordConfig.NotSet
    var hasPendingEvents = true

    val created = mutableListOf<AboutViewModel>()
    val cleared = mutableListOf<AboutViewModel>()
    var logouts = 0
        private set

    private val configRepository = mockk<ConfigRepository> {
        coEvery { getProjectConfiguration() } answers { projectConfiguration() }
    }
    private val deviceStateDataTracker = mockk<DeviceStateDataTracker> {
        coEvery { hasPendingEvents() } answers { hasPendingEvents }
        coEvery { getCurrentDeviceDataState() } returns mockk { every { pendingSamples } returns 0 }
    }
    private val syncOrchestrator = mockk<SyncOrchestrator>(relaxed = true) {
        every { execute(any<OneTime>()) } answers {
            logouts++
            Job().apply { complete() }
        }
    }
    private val recentUserActivityManager = mockk<RecentUserActivityManager> {
        coEvery { getRecentUserActivity() } returns RecentUserActivity(
            lastScannerVersion = SCANNER_VERSION,
            lastScannerUsed = "scanner",
            lastUserUsed = "user".asTokenizableEncrypted(),
            enrolmentsToday = 0,
            identificationsToday = 0,
            verificationsToday = 0,
            lastActivityTime = 0,
        )
    }

    fun create(): AboutViewModel = AboutViewModel(
        configRepository = configRepository,
        deviceStateDataTracker = deviceStateDataTracker,
        syncOrchestrator = syncOrchestrator,
        recentUserActivityManager = recentUserActivityManager,
    ).also { viewModel ->
        created += viewModel
        viewModel.addCloseable { cleared += viewModel }
    }

    private fun projectConfiguration(): ProjectConfiguration = mockk {
        every { general } returns mockk {
            every { modalities } returns listOf(Modality.FINGERPRINT)
            every { settingsPassword } answers { this@TestAboutViewModels.settingsPassword }
        }
        every { identification } returns mockk {
            every { poolType } returns IdentificationConfiguration.PoolType.MODULE
        }
        every { synchronization } returns mockk {
            every { down.simprints } returns mockk<SimprintsDownSynchronizationConfiguration> {
                every { partitionType } returns DownSynchronizationConfiguration.PartitionType.PROJECT
            }
            every { up.simprints.kind } returns UpSynchronizationKind.ALL
        }
    }

    companion object {
        const val SCANNER_VERSION = "SP424242"
        const val SYNC_AND_SEARCH_SUMMARY = "Project Sync - Module Search"
    }
}
