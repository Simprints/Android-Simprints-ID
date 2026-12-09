package com.simprints.infra.config.store.local.models

import com.simprints.infra.config.store.models.ConsentConfiguration

/**
 * Legacy consent fields (program and organisation names, prompts) are not part of the domain model anymore.
 * They are only read by ProjectConfigConsentTextsMigration directly from the proto, and are not written back.
 */
internal fun ConsentConfiguration.toProto(): ProtoConsentConfiguration = ProtoConsentConfiguration
    .newBuilder()
    .setCollectConsent(collectConsent)
    .setDisplaySimprintsLogo(displaySimprintsLogo)
    .setAllowParentalConsent(allowParentalConsent)
    .putAllTexts(texts.mapValues { (_, value) -> value.toProto() })
    .build()

internal fun ConsentConfiguration.ConsentLanguageTexts.toProto(): ProtoConsentConfiguration.ProtoConsentLanguageTexts =
    ProtoConsentConfiguration.ProtoConsentLanguageTexts
        .newBuilder()
        .setGeneral(general)
        .also { if (parental != null) it.parental = parental }
        .build()

internal fun ProtoConsentConfiguration.toDomain(): ConsentConfiguration = ConsentConfiguration(
    collectConsent = collectConsent,
    displaySimprintsLogo = displaySimprintsLogo,
    allowParentalConsent = allowParentalConsent,
    texts = textsMap.mapValues { (_, value) -> value.toDomain() },
)

internal fun ProtoConsentConfiguration.ProtoConsentLanguageTexts.toDomain(): ConsentConfiguration.ConsentLanguageTexts =
    ConsentConfiguration.ConsentLanguageTexts(
        general = general,
        parental = if (hasParental()) parental else null,
    )
