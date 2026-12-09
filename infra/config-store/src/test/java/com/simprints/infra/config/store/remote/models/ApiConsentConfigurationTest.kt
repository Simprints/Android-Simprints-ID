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
    fun `should map missing texts to an empty map`() {
        val apiConsentConfiguration = apiConsentConfiguration.copy(texts = null)

        assertThat(apiConsentConfiguration.toDomain().texts).isEmpty()
    }

    @Test
    fun `should decode texts from json`() {
        val json =
            """
            {
              "collectConsent": true,
              "displaySimprintsLogo": false,
              "allowParentalConsent": true,
              "texts": {
                "en": { "general": "general en", "parental": "parental en" },
                "fr": { "general": "general fr" }
              }
            }
            """.trimIndent()

        val consent = SimJson.decodeFromString<ApiConsentConfiguration>(json).toDomain()

        assertThat(consent).isEqualTo(
            ConsentConfiguration(
                collectConsent = true,
                displaySimprintsLogo = false,
                allowParentalConsent = true,
                texts = mapOf(
                    "en" to ConsentConfiguration.ConsentLanguageTexts(general = "general en", parental = "parental en"),
                    "fr" to ConsentConfiguration.ConsentLanguageTexts(general = "general fr", parental = null),
                ),
            ),
        )
    }

    @Test
    fun `should ignore legacy fields in json`() {
        val json =
            """
            {
              "collectConsent": false,
              "displaySimprintsLogo": true,
              "allowParentalConsent": false,
              "programName": "programName",
              "organizationName": "organizationName",
              "generalPrompt": {
                "enrolmentVariant": "STANDARD",
                "dataSharedWithPartner": true,
                "dataUsedForRAndD": false,
                "privacyRights": true,
                "confirmation": true
              }
            }
            """.trimIndent()

        val consent = SimJson.decodeFromString<ApiConsentConfiguration>(json).toDomain()

        assertThat(consent).isEqualTo(
            ConsentConfiguration(collectConsent = false, displaySimprintsLogo = true, allowParentalConsent = false),
        )
    }
}
