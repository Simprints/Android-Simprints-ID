package com.simprints.infra.config.store.local.migrations.consent

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.config.store.local.models.ProtoConsentConfiguration
import com.simprints.infra.config.store.local.models.ProtoExternalCredentialType
import com.simprints.infra.config.store.local.models.ProtoGeneralConfiguration
import com.simprints.infra.config.store.local.models.ProtoMultiFactorIdConfiguration
import com.simprints.infra.config.store.local.models.ProtoProjectConfiguration
import com.simprints.infra.resources.R
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ConsentTextsGeneratorTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val generator = ConsentTextsGenerator(context)

    @Test
    fun `generates one entry per project language`() {
        val texts = generator.generate(config(languages = listOf("en", "fr", "en")))

        assertThat(texts.keys).containsExactly("en", "fr")
    }

    @Test
    fun `generates no texts when the project has no languages`() {
        assertThat(generator.generate(config(languages = emptyList()))).isEmpty()
    }

    @Test
    fun `generates the default language text when the project has no language options`() {
        val texts = generator.generate(config(languages = emptyList(), defaultLanguage = "fr"))

        assertThat(texts.keys).containsExactly("fr")
        assertThat(texts.getValue("fr").general).startsWith(enrolSentence(Locale.FRENCH))
    }

    @Test
    fun `adds the default language when it is missing from the language options`() {
        val texts = generator.generate(config(languages = listOf("en"), defaultLanguage = "fr"))

        assertThat(texts.keys).containsExactly("en", "fr")
    }

    @Test
    fun `does not duplicate the default language present in the language options`() {
        val texts = generator.generate(config(languages = listOf("en", "fr"), defaultLanguage = "en"))

        assertThat(texts.keys).containsExactly("en", "fr")
    }

    @Test
    fun `generates parental texts only when parental consent is allowed`() {
        val withParental = generator.generate(config(allowParental = true)).getValue("en")
        val withoutParental = generator.generate(config(allowParental = false)).getValue("en")

        assertThat(withParental.general).isNotEmpty()
        assertThat(withParental.hasParental()).isTrue()
        assertThat(withParental.parental).isNotEmpty()
        assertThat(withoutParental.hasParental()).isFalse()
    }

    @Test
    fun `builds each language with its own strings`() {
        val texts = generator.generate(config(languages = listOf("en", "fr")))

        assertThat(texts.getValue("en").general).startsWith(enrolSentence(Locale.ENGLISH))
        assertThat(texts.getValue("fr").general).startsWith(enrolSentence(Locale.FRENCH))
        assertThat(texts.getValue("fr").general).isNotEqualTo(texts.getValue("en").general)
    }

    @Test
    fun `ignores the region of the language tag like the app does`() {
        val texts = generator.generate(config(languages = listOf("am-rET", "am")))

        assertThat(texts.getValue("am-rET")).isEqualTo(texts.getValue("am"))
        assertThat(texts.getValue("am-rET").general).startsWith(enrolSentence(Locale.Builder().setLanguage("am").build()))
    }

    @Test
    fun `falls back to default strings for languages without translations`() {
        val texts = generator.generate(config(languages = listOf("en", "xx")))

        assertThat(texts.getValue("xx")).isEqualTo(texts.getValue("en"))
    }

    @Test
    fun `adds multi-factor ID text only when external credentials are allowed`() {
        val credentialsText = context.getString(R.string.consent_credentials_general)

        val enabled = generator.generate(config(credentials = listOf(ProtoExternalCredentialType.QR_CODE)))
        val emptyCredentials = generator.generate(config(credentials = emptyList()))
        val noMultiFactorId = generator.generate(config(credentials = null))

        assertThat(enabled.getValue("en").general).contains(credentialsText)
        assertThat(emptyCredentials.getValue("en").general).doesNotContain(credentialsText)
        assertThat(noMultiFactorId.getValue("en").general).doesNotContain(credentialsText)
    }

    @Test
    fun `does not change the default locale`() {
        val defaultLocale = Locale.getDefault()

        generator.generate(config(languages = listOf("fr", "am")))

        assertThat(Locale.getDefault()).isEqualTo(defaultLocale)
    }

    private fun enrolSentence(locale: Locale): String {
        val localised = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
        return localised
            .getString(R.string.consent_enrol)
            .format(PROGRAM_NAME, localised.getString(R.string.consent_biometrics_general_fingerprint))
    }

    private fun config(
        languages: List<String> = listOf("en"),
        defaultLanguage: String = "",
        allowParental: Boolean = true,
        credentials: List<ProtoExternalCredentialType>? = null,
    ): ProtoProjectConfiguration {
        val prompt = ProtoConsentConfiguration.ConsentPromptConfiguration
            .newBuilder()
            .setEnrolmentVariant(ProtoConsentConfiguration.ConsentEnrolmentVariant.STANDARD)
            .setDataSharedWithPartner(true)
            .setPrivacyRights(true)
            .setConfirmation(true)
            .build()
        return ProtoProjectConfiguration
            .newBuilder()
            .setGeneral(
                ProtoGeneralConfiguration
                    .newBuilder()
                    .addModalities(ProtoGeneralConfiguration.Modality.FINGERPRINT)
                    .addAllLanguageOptions(languages)
                    .setDefaultLanguage(defaultLanguage),
            ).setConsent(
                ProtoConsentConfiguration
                    .newBuilder()
                    .setProgramName(PROGRAM_NAME)
                    .setOrganizationName(ORGANIZATION_NAME)
                    .setCollectConsent(true)
                    .setAllowParentalConsent(allowParental)
                    .setGeneralPrompt(prompt)
                    .setParentalPrompt(prompt),
            ).also {
                if (credentials != null) {
                    it.multiFactorId = ProtoMultiFactorIdConfiguration
                        .newBuilder()
                        .addAllAllowedExternalCredentials(credentials)
                        .build()
                }
            }.build()
    }

    companion object {
        private const val PROGRAM_NAME = "program_name"
        private const val ORGANIZATION_NAME = "organization_name"
    }
}
