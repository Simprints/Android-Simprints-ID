package com.simprints.feature.dashboard.settings.about

import androidx.annotation.StringRes
import com.simprints.infra.resources.R as IDR

/** Which records the device syncs and searches, shown in the About summary. */
internal data class SyncAndSearchConfig(
    val sync: RecordScope,
    val search: RecordScope,
)

internal enum class RecordScope(
    @param:StringRes val label: Int,
) {
    PROJECT(IDR.string.dashboard_preference_record_scope_project),
    MODULE(IDR.string.dashboard_preference_record_scope_module),
    USER(IDR.string.dashboard_preference_record_scope_user),

    // No Simprints down-sync: records come from CommCare
    COMMCARE(IDR.string.dashboard_preference_record_scope_commcare),
}
