package com.simprints.feature.dashboard.settings.fingerselection

import androidx.annotation.StringRes
import com.simprints.core.domain.common.TemplateIdentifier
import com.simprints.infra.resources.R as IDR

/**
 * The localised name of a finger on the finger selection screen.
 *
 * [TemplateIdentifier.NONE] throws; it is unreachable, because the ViewModel skips unknown fingers.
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
