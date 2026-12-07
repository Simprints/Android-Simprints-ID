package com.simprints.infra.config.store.remote.models

import androidx.annotation.Keep
import com.simprints.infra.config.store.models.ConsentConfiguration
import kotlinx.serialization.Serializable

@Keep
@Serializable
internal data class ApiConsentConfiguration(
    val collectConsent: Boolean,
    val displaySimprintsLogo: Boolean,
    val allowParentalConsent: Boolean,
    val texts: Map<String, ApiConsentLanguageTexts>? = null,
) {
    fun toDomain(): ConsentConfiguration = ConsentConfiguration(
        collectConsent = collectConsent,
        displaySimprintsLogo = displaySimprintsLogo,
        allowParentalConsent = allowParentalConsent,
        texts = texts?.mapValues { (_, value) -> value.toDomain() }.orEmpty(),
    )

    @Keep
    @Serializable
    data class ApiConsentLanguageTexts(
        val general: String,
        val parental: String? = null,
    ) {
        fun toDomain(): ConsentConfiguration.ConsentLanguageTexts = ConsentConfiguration.ConsentLanguageTexts(
            general = general,
            parental = parental,
        )
    }
}
