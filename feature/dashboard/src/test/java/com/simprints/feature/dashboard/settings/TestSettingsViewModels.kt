package com.simprints.feature.dashboard.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.simprints.core.domain.common.Modality
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.ConfigSyncCache
import com.simprints.infra.config.store.models.DeviceConfiguration
import com.simprints.infra.config.store.models.GeneralConfiguration
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import com.simprints.infra.events.device.DeviceEventTracker
import com.simprints.infra.sync.SyncOrchestrator
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * Real [SettingsViewModel]s for the tests of the Settings entry's scope and lifetime (PR-5 test rule: a `@BindValue` hands every
 * ViewModel store the same instance and hides a scope change). Each [create] builds a new ViewModel, as Hilt does for each ViewModel
 * store that asks for one, over fake collaborators and the real [SettingsSwitchesStore] on the default SharedPreferences.
 *
 * [settingsPassword] and [modalities] are read when a ViewModel loads (its `init`), so set them before the entry is opened.
 */
internal class TestSettingsViewModels(
    private val context: Context = ApplicationProvider.getApplicationContext(),
) {
    var settingsPassword: SettingsPasswordConfig = SettingsPasswordConfig.NotSet
    var modalities: List<Modality> = listOf(Modality.FINGERPRINT)
    var lastUpdated = "5 minutes ago"

    val created = mutableListOf<SettingsViewModel>()
    val cleared = mutableListOf<SettingsViewModel>()

    // Saved languages, in order
    val savedLanguages = mutableListOf<String>()

    // Each configuration refresh the ViewModels started emits on this flow
    val configurationRefreshes = MutableSharedFlow<Unit>()

    private var deviceLanguage = LANGUAGE

    val configRepository = mockk<ConfigRepository>(relaxed = true) {
        coEvery { getProjectConfiguration() } answers {
            mockk<ProjectConfiguration> {
                every { general } returns GeneralConfiguration(
                    modalities = modalities,
                    matchingModalities = modalities,
                    languageOptions = LANGUAGE_OPTIONS,
                    defaultLanguage = LANGUAGE,
                    collectLocation = false,
                    duplicateBiometricEnrolmentCheck = false,
                    settingsPassword = settingsPassword,
                )
                every { face } returns null
            }
        }
        coEvery { getDeviceConfiguration() } answers { DeviceConfiguration(deviceLanguage, listOf(), "") }
        coEvery { updateDeviceConfiguration(any()) } coAnswers {
            val update = firstArg<suspend (DeviceConfiguration) -> DeviceConfiguration>()
            deviceLanguage = update(DeviceConfiguration(deviceLanguage, listOf(), "")).language
            savedLanguages += deviceLanguage
        }
    }
    val configSyncCache = mockk<ConfigSyncCache> {
        coEvery { sinceLastUpdateTime() } answers { lastUpdated }
    }
    val syncOrchestrator = mockk<SyncOrchestrator>(relaxed = true) {
        every { refreshConfiguration() } returns configurationRefreshes
    }
    val deviceEventTracker = mockk<DeviceEventTracker>(relaxed = true)

    fun create(): SettingsViewModel = SettingsViewModel(
        configRepository = configRepository,
        syncOrchestrator = syncOrchestrator,
        configSyncCache = configSyncCache,
        deviceEventTracker = deviceEventTracker,
        settingsSwitchesStore = SettingsSwitchesStore(context),
    ).also { viewModel ->
        created += viewModel
        viewModel.addCloseable { cleared += viewModel }
    }

    companion object {
        const val LANGUAGE = "en"
        val LANGUAGE_OPTIONS = listOf("en", "fr")
    }
}
