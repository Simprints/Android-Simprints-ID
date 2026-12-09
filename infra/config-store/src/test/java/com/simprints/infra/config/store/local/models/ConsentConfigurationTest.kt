package com.simprints.infra.config.store.local.models

import com.google.common.truth.Truth.assertThat
import com.simprints.infra.config.store.testtools.consentConfiguration
import com.simprints.infra.config.store.testtools.protoConsentConfiguration
import org.junit.Test

class ConsentConfigurationTest {
    @Test
    fun `should map correctly the model`() {
        assertThat(protoConsentConfiguration.toDomain()).isEqualTo(consentConfiguration)
        assertThat(consentConfiguration.toProto()).isEqualTo(protoConsentConfiguration)
    }

    @Test
    fun `should ignore the legacy fields when mapping to domain`() {
        val protoWithLegacyFields = protoConsentConfiguration
            .toBuilder()
            .setProgramName("programName")
            .setOrganizationName("organizationName")
            .setGeneralPrompt(
                ProtoConsentConfiguration.ConsentPromptConfiguration
                    .newBuilder()
                    .setEnrolmentVariant(ProtoConsentConfiguration.ConsentEnrolmentVariant.ENROLMENT_ONLY)
                    .setConfirmation(true)
                    .build(),
            ).build()

        assertThat(protoWithLegacyFields.toDomain()).isEqualTo(consentConfiguration)
    }
}
