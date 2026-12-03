package com.simprints.feature.dashboard.settings.fingerselection

import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.FingerprintConfiguration
import com.simprints.infra.config.store.models.ProjectConfiguration
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk

/**
 * Real [FingerSelectionViewModel]s for the tests of the Finger selection entry's scope and lifetime (PR-5 test rule: a `@BindValue`
 * hands every ViewModel store the same instance and hides a scope change). Each [create] builds a new ViewModel, as Hilt does for
 * each ViewModel store that asks for one, over a fake configuration with both SDKs ([SIM_MATCHER_FINGERS], [NEC_FINGERS]).
 */
internal class TestFingerSelectionViewModels {
    val created = mutableListOf<FingerSelectionViewModel>()
    val cleared = mutableListOf<FingerSelectionViewModel>()

    // The ViewModel reads the configuration once per SDK in each Load
    private var configurationReads = 0

    // Loads of every ViewModel created so far
    val loads: Int get() = configurationReads / READS_PER_LOAD

    private val fingerprintConfiguration = mockk<FingerprintConfiguration> {
        every { secugenSimMatcher?.fingersToCapture } returns SIM_MATCHER_FINGERS
        every { nec?.fingersToCapture } returns NEC_FINGERS
    }
    private val configRepository = mockk<ConfigRepository> {
        coEvery { getProjectConfiguration() } answers {
            configurationReads++
            mockk<ProjectConfiguration> { every { fingerprint } returns fingerprintConfiguration }
        }
    }

    fun create(): FingerSelectionViewModel = FingerSelectionViewModel(configRepository).also { viewModel ->
        created += viewModel
        viewModel.addCloseable { cleared += viewModel }
    }

    companion object {
        private const val READS_PER_LOAD = 2

        val SIM_MATCHER_FINGERS = listOf(
            TemplateIdentifier.LEFT_THUMB,
            TemplateIdentifier.LEFT_THUMB,
            TemplateIdentifier.RIGHT_THUMB,
            TemplateIdentifier.LEFT_INDEX_FINGER,
            TemplateIdentifier.RIGHT_INDEX_FINGER,
            TemplateIdentifier.LEFT_3RD_FINGER,
            TemplateIdentifier.RIGHT_3RD_FINGER,
        )
        val NEC_FINGERS = listOf(TemplateIdentifier.LEFT_INDEX_FINGER, TemplateIdentifier.RIGHT_4TH_FINGER)
    }
}
