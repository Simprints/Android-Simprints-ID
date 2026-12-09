package com.simprints.feature.dashboard.main.projectdetails

import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.TokenKeyType
import com.simprints.infra.config.store.tokenization.TokenizationProcessor
import com.simprints.infra.logging.Simber
import com.simprints.infra.recent.user.activity.RecentUserActivityManager
import com.simprints.infra.uibase.viewmodel.BaseMviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import javax.inject.Inject

@HiltViewModel
internal class ProjectDetailsViewModel @Inject constructor(
    private val configRepository: ConfigRepository,
    private val recentUserActivityManager: RecentUserActivityManager,
    private val tokenizationProcessor: TokenizationProcessor,
) : BaseMviViewModel<ProjectDetailsUiState, ProjectDetailsUiAction, ProjectDetailsUiEffect>(ProjectDetailsUiState.NotLoaded) {
    override suspend fun handleAction(action: ProjectDetailsUiAction) {
        when (action) {
            ProjectDetailsUiAction.Load -> load()
        }
    }

    private suspend fun load() {
        val state: ProjectDetailsUiState = try {
            configRepository.getProject()?.let { cachedProject ->
                val recentUserActivity = recentUserActivityManager.getRecentUserActivity()
                val decryptedUserId = when (val userId = recentUserActivity.lastUserUsed) {
                    is TokenizableString.Raw -> userId

                    is TokenizableString.Tokenized -> tokenizationProcessor.decrypt(
                        encrypted = userId,
                        tokenKeyType = TokenKeyType.AttendantId,
                        project = cachedProject,
                    )
                }
                ProjectDetailsUiState.Loaded(
                    title = cachedProject.name,
                    lastUser = decryptedUserId.value,
                    lastScanner = recentUserActivity.lastScannerUsed,
                )
            } ?: ProjectDetailsUiState.Hidden
        } catch (e: Exception) {
            // A real cancellation (the ViewModel is cleared) propagates; any other failure, a stray cancellation included, is logged.
            currentCoroutineContext().ensureActive()
            Simber.e("Failed to load project details on dashboard", e)
            ProjectDetailsUiState.Hidden
        }
        reduce { state }
    }
}
