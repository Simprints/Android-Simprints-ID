package com.simprints.feature.consent.screens.consent

internal data class ConsentViewState(
    val showLogo: Boolean = true,
    val showParentalConsent: Boolean = false,
    val generalText: String = "",
    val parentalText: String? = null,
    val selectedTab: Int = 0,
)
