package com.simprints.infra.config.store.local.migrations.consent

import androidx.annotation.StringRes
import com.simprints.infra.resources.R

/**
 * String resources used to assemble the legacy consent text of each kind.
 * Strings shared by both kinds (modality access, concatenation, R&D) are referenced directly in [ConsentTextBuilder].
 */
internal enum class ConsentTextKind(
    @param:StringRes val enrol: Int,
    @param:StringRes val shareDataYes: Int,
    @param:StringRes val shareDataNo: Int,
    @param:StringRes val privacyRights: Int,
    @param:StringRes val confirmation: Int,
    @param:StringRes val fingerprintUseCase: Int,
    @param:StringRes val faceUseCase: Int,
    @param:StringRes val credentialsUseCase: Int,
    @param:StringRes val credentialsAccess: Int,
    @param:StringRes val credentialsSharing: Int,
) {
    GENERAL(
        enrol = R.string.consent_enrol,
        shareDataYes = R.string.consent_share_data_yes,
        shareDataNo = R.string.consent_share_data_no,
        privacyRights = R.string.consent_privacy_rights,
        confirmation = R.string.consent_confirmation,
        fingerprintUseCase = R.string.consent_biometrics_general_fingerprint,
        faceUseCase = R.string.consent_biometric_general_face,
        credentialsUseCase = R.string.consent_credentials_general,
        credentialsAccess = R.string.consent_credentials_access,
        credentialsSharing = R.string.consent_credentials_your_id,
    ),
    PARENTAL(
        enrol = R.string.consent_parental_enrol,
        shareDataYes = R.string.consent_parental_share_data_yes,
        shareDataNo = R.string.consent_parental_share_data_no,
        privacyRights = R.string.consent_parental_privacy_rights,
        confirmation = R.string.consent_parental_confirmation,
        fingerprintUseCase = R.string.consent_biometrics_parental_fingerprint,
        faceUseCase = R.string.consent_biometrics_parental_face,
        credentialsUseCase = R.string.consent_credentials_parental_general,
        credentialsAccess = R.string.consent_credentials_parental_access,
        credentialsSharing = R.string.consent_credentials_parental_your_id,
    ),
}
