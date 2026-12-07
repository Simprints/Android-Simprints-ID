package com.simprints.infra.config.store.local.migrations.consent

import android.content.Context
import com.simprints.infra.config.store.local.models.ProtoConsentConfiguration
import com.simprints.infra.config.store.local.models.ProtoGeneralConfiguration
import com.simprints.infra.resources.R

/**
 * Builds the legacy consent text from the stored legacy consent fields.
 *
 * Port of feature/consent GeneralConsentTextHelper and ParentalConsentTextHelper, with one intended difference:
 * the request sentence is always the standard enrolment one, since the same text is now shown
 * for enrolment, identification and verification, whatever the legacy enrolment variant.
 *
 * [context] must already be localised to the language the text is built for.
 */
internal class ConsentTextBuilder(
    private val context: Context,
    private val consent: ProtoConsentConfiguration,
    private val modalities: List<ProtoGeneralConfiguration.Modality>,
    private val isMultiFactorIdEnabled: Boolean,
) {
    fun build(kind: ConsentTextKind): String {
        val prompt = when (kind) {
            ConsentTextKind.GENERAL -> if (consent.hasGeneralPrompt()) consent.generalPrompt else null
            ConsentTextKind.PARENTAL -> if (consent.hasParentalPrompt()) consent.parentalPrompt else null
        }

        val modalityUseCase = getModalityUseCaseText(kind)
        val modalityAccess = getModalityAccessText() + getMultiFactorIdAccessText(kind)
        val requestModalityUseCase = modalityUseCase + getMultiFactorIdUseCaseText(kind)
        val dataSharingModalityUseCase = modalityUseCase + getMultiFactorIdSharingText(kind)

        return StringBuilder()
            .apply {
                // Same as the legacy helpers: no request sentence when the prompt is not configured
                if (prompt != null) {
                    appendSentence(context.getString(kind.enrol).format(consent.programName, requestModalityUseCase))
                }

                if (prompt?.dataSharedWithPartner == true) {
                    appendSentence(context.getString(kind.shareDataYes).format(consent.organizationName, modalityAccess))
                } else {
                    appendSentence(context.getString(kind.shareDataNo).format(modalityAccess))
                }
                if (prompt?.dataUsedForRAndD == true) {
                    appendSentence(context.getString(R.string.consent_collect_yes))
                }
                if (prompt?.privacyRights == true) {
                    appendSentence(context.getString(kind.privacyRights))
                }
                if (prompt?.confirmation == true) {
                    appendSentence(context.getString(kind.confirmation).format(dataSharingModalityUseCase))
                }
            }.toString()
    }

    private fun getModalityUseCaseText(kind: ConsentTextKind) = if (modalities.size == 1) {
        when (modalities.first()) {
            ProtoGeneralConfiguration.Modality.FACE -> context.getString(kind.faceUseCase)
            ProtoGeneralConfiguration.Modality.FINGERPRINT -> context.getString(kind.fingerprintUseCase)
            else -> ""
        }
    } else {
        listOf(
            context.getString(kind.fingerprintUseCase),
            context.getString(R.string.consent_biometric_concat_modalities),
            context.getString(kind.faceUseCase),
        ).joinToString(" ")
    }

    private fun getModalityAccessText() = if (modalities.size == 1) {
        when (modalities.first()) {
            ProtoGeneralConfiguration.Modality.FACE -> context.getString(R.string.consent_biometrics_access_face)
            ProtoGeneralConfiguration.Modality.FINGERPRINT -> context.getString(R.string.consent_biometrics_access_fingerprint)
            else -> ""
        }
    } else {
        context.getString(R.string.consent_biometrics_access_fingerprint_face)
    }

    private fun getMultiFactorIdUseCaseText(kind: ConsentTextKind) = if (isMultiFactorIdEnabled) {
        listOf(
            ",",
            context.getString(R.string.consent_biometric_concat_modalities),
            context.getString(kind.credentialsUseCase),
        ).joinToString(separator = " ")
    } else {
        ""
    }

    private fun getMultiFactorIdAccessText(kind: ConsentTextKind) = if (isMultiFactorIdEnabled) {
        listOf(",", context.getString(kind.credentialsAccess)).joinToString(separator = " ")
    } else {
        ""
    }

    private fun getMultiFactorIdSharingText(kind: ConsentTextKind) = if (isMultiFactorIdEnabled) {
        listOf(
            ",",
            context.getString(R.string.consent_biometric_concat_modalities),
            context.getString(kind.credentialsSharing),
        ).joinToString(separator = " ")
    } else {
        ""
    }

    private fun StringBuilder.appendSentence(text: String): StringBuilder {
        if (isNotEmpty()) {
            append(" ")
        }
        append(text)
        return this
    }
}
