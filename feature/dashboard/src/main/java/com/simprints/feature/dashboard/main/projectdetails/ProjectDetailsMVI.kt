package com.simprints.feature.dashboard.main.projectdetails

internal sealed interface ProjectDetailsUiState {
    // Before the first load: the card is shown with empty lines.
    data object NotLoaded : ProjectDetailsUiState

    // No project, or the load failed: no card.
    data object Hidden : ProjectDetailsUiState

    data class Loaded(
        val title: String,
        val lastUser: String,
        val lastScanner: String = "",
    ) : ProjectDetailsUiState
}

internal sealed interface ProjectDetailsUiAction {
    data object Load : ProjectDetailsUiAction
}

internal sealed interface ProjectDetailsUiEffect
