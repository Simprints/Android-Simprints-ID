package com.simprints.infra.config.store.local.migrations

import com.google.common.truth.Truth.assertThat
import com.simprints.infra.config.store.local.migrations.consent.ConsentTextsGenerator
import com.simprints.infra.config.store.local.models.ProtoConsentConfiguration
import com.simprints.infra.config.store.local.models.ProtoConsentConfiguration.ProtoConsentLanguageTexts
import com.simprints.infra.config.store.local.models.ProtoGeneralConfiguration
import com.simprints.infra.config.store.local.models.ProtoProjectConfiguration
import io.mockk.MockKAnnotations
import io.mockk.every
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class ProjectConfigConsentTextsMigrationTest {
    @MockK
    private lateinit var consentTextsGenerator: ConsentTextsGenerator

    private lateinit var migration: ProjectConfigConsentTextsMigration

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        migration = ProjectConfigConsentTextsMigration(consentTextsGenerator)
    }

    @Test
    fun `should not migrate an empty configuration`() = runTest {
        assertThat(migration.shouldMigrate(ProtoProjectConfiguration.getDefaultInstance())).isFalse()
    }

    @Test
    fun `should not migrate when consent is not collected`() = runTest {
        assertThat(migration.shouldMigrate(config(collectConsent = false))).isFalse()
    }

    @Test
    fun `should not migrate when texts are already present`() = runTest {
        assertThat(migration.shouldMigrate(config(texts = mapOf("en" to texts("general"))))).isFalse()
    }

    @Test
    fun `should not migrate the default configuration`() = runTest {
        assertThat(migration.shouldMigrate(config(projectId = ""))).isFalse()
    }

    @Test
    fun `should not migrate when the legacy consent fields are missing`() = runTest {
        assertThat(migration.shouldMigrate(config(withLegacyFields = false))).isFalse()
    }

    @Test
    fun `should migrate when only the legacy consent prompt is present`() = runTest {
        val prompt = ProtoConsentConfiguration.ConsentPromptConfiguration.getDefaultInstance()
        val currentData = config(withLegacyFields = false).let {
            it.toBuilder().setConsent(it.consent.toBuilder().setGeneralPrompt(prompt)).build()
        }

        assertThat(migration.shouldMigrate(currentData)).isTrue()
    }

    @Test
    fun `should migrate when the project has no language options`() = runTest {
        assertThat(migration.shouldMigrate(config(languages = emptyList()))).isTrue()
    }

    @Test
    fun `should migrate when consent is collected and texts are missing`() = runTest {
        assertThat(migration.shouldMigrate(config())).isTrue()
    }

    @Test
    fun `should add the generated texts and keep the rest of the configuration`() = runTest {
        val currentData = config()
        val generated = mapOf("en" to texts("general en", "parental en"), "fr" to texts("general fr"))
        every { consentTextsGenerator.generate(currentData) } returns generated

        val result = migration.migrate(currentData)

        assertThat(result.consent.textsMap).isEqualTo(generated)
        assertThat(result.toBuilder().apply { consent = consent.toBuilder().clearTexts().build() }.build())
            .isEqualTo(currentData)
        assertThat(migration.shouldMigrate(result)).isFalse()
    }

    private fun texts(
        general: String,
        parental: String? = null,
    ) = ProtoConsentLanguageTexts
        .newBuilder()
        .setGeneral(general)
        .also { if (parental != null) it.parental = parental }
        .build()

    private fun config(
        projectId: String = "projectId",
        collectConsent: Boolean = true,
        languages: List<String> = listOf("en", "fr"),
        texts: Map<String, ProtoConsentLanguageTexts> = emptyMap(),
        withLegacyFields: Boolean = true,
    ) = ProtoProjectConfiguration
        .newBuilder()
        .setProjectId(projectId)
        .setGeneral(ProtoGeneralConfiguration.newBuilder().addAllLanguageOptions(languages))
        .setConsent(
            ProtoConsentConfiguration
                .newBuilder()
                .also {
                    if (withLegacyFields) it.setProgramName("programName").setOrganizationName("organizationName")
                }
                .setCollectConsent(collectConsent)
                .setAllowParentalConsent(true)
                .putAllTexts(texts),
        ).build()
}
