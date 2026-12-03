package com.simprints.feature.dashboard.settings.fingerselection

import androidx.annotation.StringRes
import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.infra.resources.R as IDR

/**
 * The localised name of a finger for the Compose finger selection screen (handoff section 5.7): the same strings as the legacy
 * adapter's `TemplateIdentifier.toString(context)`, which stays for the flag-off path until the cleanup (PR-10).
 *
 * [TemplateIdentifier.NONE] keeps the legacy `IllegalArgumentException`; it is unreachable, because the ViewModel skips unknown
 * fingers (KI-7).
 */
@StringRes
internal fun TemplateIdentifier.nameRes(): Int = when (this) {
    TemplateIdentifier.LEFT_THUMB -> IDR.string.fingerprint_capture_finger_l_1
    TemplateIdentifier.LEFT_INDEX_FINGER -> IDR.string.fingerprint_capture_finger_l_2
    TemplateIdentifier.LEFT_3RD_FINGER -> IDR.string.fingerprint_capture_finger_l_3
    TemplateIdentifier.LEFT_4TH_FINGER -> IDR.string.fingerprint_capture_finger_l_4
    TemplateIdentifier.LEFT_5TH_FINGER -> IDR.string.fingerprint_capture_finger_l_5
    TemplateIdentifier.RIGHT_THUMB -> IDR.string.fingerprint_capture_finger_r_1
    TemplateIdentifier.RIGHT_INDEX_FINGER -> IDR.string.fingerprint_capture_finger_r_2
    TemplateIdentifier.RIGHT_3RD_FINGER -> IDR.string.fingerprint_capture_finger_r_3
    TemplateIdentifier.RIGHT_4TH_FINGER -> IDR.string.fingerprint_capture_finger_r_4
    TemplateIdentifier.RIGHT_5TH_FINGER -> IDR.string.fingerprint_capture_finger_r_5
    TemplateIdentifier.NONE -> throw IllegalArgumentException("Incorrect sample identifier")
}
