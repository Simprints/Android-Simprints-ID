package com.simprints.infra.config.store.local.migrations

import androidx.datastore.core.DataMigration
import com.simprints.infra.config.store.local.migrations.consent.ConsentTextsGenerator
import com.simprints.infra.config.store.local.models.ProtoConsentConfiguration
import com.simprints.infra.config.store.local.models.ProtoProjectConfiguration
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.MIGRATION
import com.simprints.infra.logging.Simber
import javax.inject.Inject

/**
 * Can be removed, together with the legacy consent fields and strings, once all devices are on 2027.1.0 or later.
 *
 * Fills the consent texts of a configuration downloaded before SID 2027.1.0, when BFSID did not serve them yet,
 * so the consent screen always has a text to show, even when the device updates while offline.
 * The next configuration download replaces the generated texts with the ones from the server.
 */
internal class ProjectConfigConsentTextsMigration @Inject constructor(
    private val consentTextsGenerator: ConsentTextsGenerator,
) : DataMigration<ProtoProjectConfiguration> {
    override suspend fun cleanUp() {
        Simber.i("Migration of project configuration consent texts is done", tag = MIGRATION)
    }

    override suspend fun shouldMigrate(currentData: ProtoProjectConfiguration) = with(currentData) {
        // The built-in default configuration has no project ID and must not be migrated
        projectId.isNotEmpty() && consent.collectConsent && consent.textsCount == 0 && consent.hasLegacyFields()
    }

    // Configurations saved from 2027.1.0 on do not have the legacy fields, so a text cannot be generated for them
    private fun ProtoConsentConfiguration.hasLegacyFields() =
        hasGeneralPrompt() || programName.isNotEmpty() || organizationName.isNotEmpty()

    override suspend fun migrate(currentData: ProtoProjectConfiguration): ProtoProjectConfiguration {
        Simber.i("Start migration of project configuration consent texts", tag = MIGRATION)

        val consent = currentData.consent
            .toBuilder()
            .putAllTexts(consentTextsGenerator.generate(currentData))
            .build()

        return currentData.toBuilder().setConsent(consent).build()
    }
}
