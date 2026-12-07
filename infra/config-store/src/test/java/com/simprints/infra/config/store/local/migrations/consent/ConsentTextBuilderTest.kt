package com.simprints.infra.config.store.local.migrations.consent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.config.store.local.models.ProtoConsentConfiguration
import com.simprints.infra.config.store.local.models.ProtoConsentConfiguration.ConsentEnrolmentVariant
import com.simprints.infra.config.store.local.models.ProtoGeneralConfiguration.Modality
import com.simprints.infra.resources.R
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConsentTextBuilderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `builds the full general text with all options on`() {
        val text = build(ConsentTextKind.GENERAL, prompt(allOn = true))

        val useCase = context.getString(R.string.consent_biometrics_general_fingerprint)
        val access = context.getString(R.string.consent_biometrics_access_fingerprint)
        val expected = listOf(
            context.getString(R.string.consent_enrol).format(PROGRAM_NAME, useCase),
            context.getString(R.string.consent_share_data_yes).format(ORGANIZATION_NAME, access),
            context.getString(R.string.consent_collect_yes),
            context.getString(R.string.consent_privacy_rights),
            context.getString(R.string.consent_confirmation).format(useCase),
        ).joinToString(" ")
        assertThat(text).isEqualTo(expected)
    }

    @Test
    fun `builds the full parental text with all options on`() {
        val text = build(ConsentTextKind.PARENTAL, prompt(allOn = true))

        val useCase = context.getString(R.string.consent_biometrics_parental_fingerprint)
        val access = context.getString(R.string.consent_biometrics_access_fingerprint)
        val expected = listOf(
            context.getString(R.string.consent_parental_enrol).format(PROGRAM_NAME, useCase),
            context.getString(R.string.consent_parental_share_data_yes).format(ORGANIZATION_NAME, access),
            context.getString(R.string.consent_collect_yes),
            context.getString(R.string.consent_parental_privacy_rights),
            context.getString(R.string.consent_parental_confirmation).format(useCase),
        ).joinToString(" ")
        assertThat(text).isEqualTo(expected)
    }

    @Test
    fun `always uses the standard enrolment sentence even for enrolment only variant`() {
        val text = build(ConsentTextKind.GENERAL, prompt(variant = ConsentEnrolmentVariant.ENROLMENT_ONLY))

        assertThat(text).startsWith(
            context.getString(R.string.consent_enrol).format(PROGRAM_NAME, fingerprintUseCase(ConsentTextKind.GENERAL)),
        )
        assertThat(text).doesNotContain(
            context.getString(R.string.consent_enrol_only).format(PROGRAM_NAME, fingerprintUseCase(ConsentTextKind.GENERAL)),
        )
    }

    @Test
    fun `skips the request sentence when the prompt is not configured`() {
        val consent = consent().toBuilder().clearGeneralPrompt().build()

        val text = ConsentTextBuilder(context, consent, listOf(Modality.FINGERPRINT), false).build(ConsentTextKind.GENERAL)

        assertThat(text).isEqualTo(
            context.getString(R.string.consent_share_data_no).format(context.getString(R.string.consent_biometrics_access_fingerprint)),
        )
    }

    @Test
    fun `uses face texts for a face only project`() {
        val text = build(ConsentTextKind.GENERAL, prompt(), modalities = listOf(Modality.FACE))

        assertThat(text).contains(
            context.getString(R.string.consent_enrol).format(PROGRAM_NAME, context.getString(R.string.consent_biometric_general_face)),
        )
        assertThat(text).contains(
            context.getString(R.string.consent_share_data_no).format(context.getString(R.string.consent_biometrics_access_face)),
        )
    }

    @Test
    fun `concatenates modalities for a two modality project`() {
        val text = build(ConsentTextKind.PARENTAL, prompt(), modalities = listOf(Modality.FINGERPRINT, Modality.FACE))

        val useCase = listOf(
            context.getString(R.string.consent_biometrics_parental_fingerprint),
            context.getString(R.string.consent_biometric_concat_modalities),
            context.getString(R.string.consent_biometrics_parental_face),
        ).joinToString(" ")
        assertThat(text).contains(context.getString(R.string.consent_parental_enrol).format(PROGRAM_NAME, useCase))
        assertThat(text).contains(
            context
                .getString(R.string.consent_parental_share_data_no)
                .format(context.getString(R.string.consent_biometrics_access_fingerprint_face)),
        )
    }

    @Test
    fun `adds only the configured optional sentences`() {
        val text = build(ConsentTextKind.GENERAL, prompt(privacyRights = true))

        assertThat(text).contains(context.getString(R.string.consent_privacy_rights))
        assertThat(text).doesNotContain(context.getString(R.string.consent_collect_yes))
        assertThat(text).doesNotContain(context.getString(R.string.consent_confirmation).format(""))
        assertThat(text).doesNotContain(ORGANIZATION_NAME)
    }

    @Test
    fun `adds multi-factor ID fragments when enabled`() {
        val text = build(ConsentTextKind.GENERAL, prompt(allOn = true), isMultiFactorIdEnabled = true)

        val concat = context.getString(R.string.consent_biometric_concat_modalities)
        val useCase = fingerprintUseCase(ConsentTextKind.GENERAL)
        val access = context.getString(R.string.consent_biometrics_access_fingerprint) +
            ", " + context.getString(R.string.consent_credentials_access)
        assertThat(text).contains(
            context
                .getString(R.string.consent_enrol)
                .format(PROGRAM_NAME, "$useCase, $concat ${context.getString(R.string.consent_credentials_general)}"),
        )
        assertThat(text).contains(context.getString(R.string.consent_share_data_yes).format(ORGANIZATION_NAME, access))
        assertThat(text).contains(
            context
                .getString(R.string.consent_confirmation)
                .format("$useCase, $concat ${context.getString(R.string.consent_credentials_your_id)}"),
        )
    }

    @Test
    fun `adds parental multi-factor ID fragments when enabled`() {
        val text = build(ConsentTextKind.PARENTAL, prompt(allOn = true), isMultiFactorIdEnabled = true)

        assertThat(text).contains(context.getString(R.string.consent_credentials_parental_general))
        assertThat(text).contains(context.getString(R.string.consent_credentials_parental_access))
        assertThat(text).contains(context.getString(R.string.consent_credentials_parental_your_id))
    }

    @Test
    fun `produces well spaced sentences`() {
        ConsentTextKind.entries.forEach { kind ->
            val text = build(kind, prompt(allOn = true), modalities = listOf(Modality.FINGERPRINT, Modality.FACE), isMultiFactorIdEnabled = true)

            assertThat(text).doesNotContainMatch("^\\s")
            assertThat(text).doesNotContain("  ")
            assertThat(text).doesNotContainMatch("\\.\\w")
        }
    }

    private fun fingerprintUseCase(kind: ConsentTextKind) = context.getString(kind.fingerprintUseCase)

    private fun build(
        kind: ConsentTextKind,
        prompt: ProtoConsentConfiguration.ConsentPromptConfiguration,
        modalities: List<Modality> = listOf(Modality.FINGERPRINT),
        isMultiFactorIdEnabled: Boolean = false,
    ) = ConsentTextBuilder(context, consent(prompt), modalities, isMultiFactorIdEnabled).build(kind)

    private fun consent(prompt: ProtoConsentConfiguration.ConsentPromptConfiguration = prompt()) = ProtoConsentConfiguration
        .newBuilder()
        .setProgramName(PROGRAM_NAME)
        .setOrganizationName(ORGANIZATION_NAME)
        .setCollectConsent(true)
        .setAllowParentalConsent(true)
        .setGeneralPrompt(prompt)
        .setParentalPrompt(prompt)
        .build()

    private fun prompt(
        variant: ConsentEnrolmentVariant = ConsentEnrolmentVariant.STANDARD,
        allOn: Boolean = false,
        privacyRights: Boolean = allOn,
    ) = ProtoConsentConfiguration.ConsentPromptConfiguration
        .newBuilder()
        .setEnrolmentVariant(variant)
        .setDataSharedWithPartner(allOn)
        .setDataUsedForRAndD(allOn)
        .setPrivacyRights(privacyRights)
        .setConfirmation(allOn)
        .build()

    companion object {
        private const val PROGRAM_NAME = "program_name"
        private const val ORGANIZATION_NAME = "organization_name"
    }
}
