package com.simprints.infra.config.store.local.migrations.models

import androidx.annotation.Keep
import com.simprints.infra.config.store.local.models.ProtoConsentConfiguration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class GeneralConsentOptions(
    @SerialName("consent_enrol_only") var consentEnrolOnly: Boolean = false,
    @SerialName("consent_enrol") var consentEnrol: Boolean = true,
    @SerialName("consent_id_verify") var consentIdVerify: Boolean = true,
    @SerialName("consent_share_data_no") var consentShareDataNo: Boolean = true,
    @SerialName("consent_share_data_yes") var consentShareDataYes: Boolean = false,
    @SerialName("consent_collect_yes") var consentCollectYes: Boolean = false,
    @SerialName("consent_privacy_rights") var consentPrivacyRights: Boolean = true,
    @SerialName("consent_confirmation") var consentConfirmation: Boolean = true,
) {
    fun toProto(): ProtoConsentConfiguration.ConsentPromptConfiguration = ProtoConsentConfiguration.ConsentPromptConfiguration
        .newBuilder()
        .setEnrolmentVariant(
            if (consentEnrol) {
                ProtoConsentConfiguration.ConsentEnrolmentVariant.STANDARD
            } else {
                ProtoConsentConfiguration.ConsentEnrolmentVariant.ENROLMENT_ONLY
            },
        ).setDataSharedWithPartner(consentShareDataYes)
        .setDataUsedForRAndD(consentCollectYes)
        .setPrivacyRights(consentPrivacyRights)
        .setConfirmation(consentConfirmation)
        .build()
}
