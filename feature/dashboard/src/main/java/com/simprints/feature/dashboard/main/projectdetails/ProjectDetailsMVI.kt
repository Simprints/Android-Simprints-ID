package com.simprints.feature.dashboard.main.projectdetails

internal data class ProjectDetailsUiState(
    // null: not loaded yet, the card keeps its XML default (visible, empty).
    val isLoaded: Boolean? = null,
    val title: String = "",
    val lastUser: String = "",
    val lastScanner: String = "",
)

internal sealed interface ProjectDetailsUiAction {
    // Sent by the Fragment on every resume, including the first one; the ViewModel does not load on its own.
    data object Load : ProjectDetailsUiAction
}

internal sealed interface ProjectDetailsUiEffect
