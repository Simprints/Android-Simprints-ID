package com.simprints.infra.config.store.models

data class ConsentConfiguration(
    val collectConsent: Boolean,
    val displaySimprintsLogo: Boolean,
    val allowParentalConsent: Boolean,
    val texts: Map<String, ConsentLanguageTexts> = emptyMap(),
) {
    data class ConsentLanguageTexts(
        val general: String,
        val parental: String?,
    )
}
