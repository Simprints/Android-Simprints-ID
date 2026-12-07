package com.simprints.infra.config.store.remote.models

import com.google.common.truth.Truth.assertThat
import com.simprints.infra.config.store.models.ConsentConfiguration
import com.simprints.infra.config.store.testtools.apiConsentConfiguration
import com.simprints.infra.config.store.testtools.consentConfiguration
import com.simprints.infra.serialization.SimJson
import org.junit.Test

class ApiConsentConfigurationTest {
    @Test
    fun `should map correctly the model`() {
        assertThat(apiConsentConfiguration.toDomain()).isEqualTo(consentConfiguration)
    }

    @Test
    fun `should map correctly the model when the prompts are missing`() {
        val apiConsentConfiguration = ApiConsentConfiguration(
            programName = "programName",
            organizationName = "organizationName",
            collectConsent = true,
            displaySimprintsLogo = false,
            allowParentalConsent = false,
            generalPrompt = null,
            parentalPrompt = null,
        )
        val consentConfiguration = ConsentConfiguration(
            programName = "programName",
            organizationName = "organizationName",
            collectConsent = true,
            displaySimprintsLogo = false,
            allowParentalConsent = false,
            generalPrompt = null,
            parentalPrompt = null,
        )
        assertThat(apiConsentConfiguration.toDomain()).isEqualTo(consentConfiguration)
    }

    @Test
    fun `should map missing texts to an empty map`() {
        val apiConsentConfiguration = apiConsentConfiguration.copy(texts = null)

        assertThat(apiConsentConfiguration.toDomain().texts).isEmpty()
    }

    @Test
    fun `should decode texts from json`() {
        val json =
            """
            {
              "programName": "programName",
              "organizationName": "organizationName",
              "collectConsent": true,
              "displaySimprintsLogo": false,
              "allowParentalConsent": true,
              "texts": {
                "en": { "general": "general en", "parental": "parental en" },
                "fr": { "general": "general fr" }
              }
            }
            """.trimIndent()

        val texts = SimJson.decodeFromString<ApiConsentConfiguration>(json).toDomain().texts

        assertThat(texts).containsExactly(
            "en",
            ConsentConfiguration.ConsentLanguageTexts(general = "general en", parental = "parental en"),
            "fr",
            ConsentConfiguration.ConsentLanguageTexts(general = "general fr", parental = null),
        )
    }

    @Test
    fun `should map correctly the ConsentEnrolmentVariant enums`() {
        val mapping = mapOf(
            ApiConsentConfiguration.ConsentEnrolmentVariant.STANDARD to ConsentConfiguration.ConsentEnrolmentVariant.STANDARD,
            ApiConsentConfiguration.ConsentEnrolmentVariant.ENROLMENT_ONLY to ConsentConfiguration.ConsentEnrolmentVariant.ENROLMENT_ONLY,
        )

        mapping.forEach {
            assertThat(it.key.toDomain()).isEqualTo(it.value)
        }
    }
}
