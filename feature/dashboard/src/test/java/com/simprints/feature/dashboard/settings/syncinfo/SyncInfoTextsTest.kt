package com.simprints.feature.dashboard.settings.syncinfo

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.core.tools.utils.TimeUtils
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.simprints.infra.resources.R as IDR

/**
 * The Compose string mappings of the sync info render rules (handoff section 13.1): the same strings the legacy
 * SyncInfoFragment built (progress lines and item names, CP-S8; error popup priority with the formatted outage, CP-S7).
 */
@RunWith(AndroidJUnit4::class)
class SyncInfoTextsTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val records by lazy { context.getString(IDR.string.sync_info_item_record_or_event) }
    private val images by lazy { context.getString(IDR.string.sync_info_item_image) }

    @Test
    fun `progress text has one line per part, named record and event then image`() {
        val text = compose {
            syncProgressText(
                SyncProgressInfo(progressParts = listOf(PENDING_PART, DONE_PART)),
                IDR.string.sync_info_item_record_or_event,
                IDR.string.sync_info_item_image,
            )
        }

        assertThat(text).isEqualTo(
            context.getString(IDR.string.sync_info_progress_pending, records) + "\n" +
                context.getString(IDR.string.sync_info_progress_complete, images),
        )
    }

    @Test
    fun `ongoing parts show counters only when their numbers are visible`() {
        val text = compose {
            syncProgressText(
                SyncProgressInfo(progressParts = listOf(ONGOING_WITHOUT_COUNTERS_PART, ONGOING_WITH_COUNTERS_PART)),
                IDR.string.sync_info_item_record_or_event,
                IDR.string.sync_info_item_image,
            )
        }

        assertThat(text).isEqualTo(
            context.getString(IDR.string.sync_info_progress_ongoing_no_counters, records) + "\n" +
                context.getString(IDR.string.sync_info_progress_ongoing, images, 3, 10),
        )
    }

    @Test
    fun `parts beyond the named items use the default item name`() {
        val text = compose {
            syncProgressText(SyncProgressInfo(progressParts = listOf(DONE_PART, PENDING_PART)), IDR.string.sync_info_item_image)
        }

        val default = context.getString(IDR.string.sync_info_item_default)
        assertThat(default).isNotEqualTo(images)
        assertThat(text).isEqualTo(
            context.getString(IDR.string.sync_info_progress_complete, images) + "\n" +
                context.getString(IDR.string.sync_info_progress_pending, default),
        )
    }

    @Test
    fun `no progress parts give an empty text`() {
        val text = compose { syncProgressText(SyncProgressInfo(), IDR.string.sync_info_item_image) }

        assertThat(text).isEmpty()
    }

    @Test
    fun `error popup shows too many requests before maintenance`() {
        val text = compose {
            syncErrorPopupMessage(SyncInfoError(isBackendMaintenance = true, backendMaintenanceEstimatedOutage = 600, isTooManyRequests = true))
        }

        assertThat(text).isEqualTo(context.getString(IDR.string.sync_info_details_too_many_modules))
    }

    @Test
    fun `error popup shows maintenance with the formatted estimated outage when it is known`() {
        val text = compose { syncErrorPopupMessage(SyncInfoError(isBackendMaintenance = true, backendMaintenanceEstimatedOutage = 600)) }

        assertThat(text).isEqualTo(
            context.getString(IDR.string.error_backend_maintenance_with_time_message, TimeUtils.getFormattedEstimatedOutage(600)),
        )
    }

    @Test
    fun `error popup shows maintenance without a time when the outage is unknown`() {
        val text = compose { syncErrorPopupMessage(SyncInfoError(isBackendMaintenance = true, backendMaintenanceEstimatedOutage = 0)) }

        assertThat(text).isEqualTo(context.getString(IDR.string.error_backend_maintenance_message))
    }

    @Test
    fun `error popup shows the generic error otherwise`() {
        val text = compose { syncErrorPopupMessage(SyncInfoError()) }

        assertThat(text).isEqualTo(context.getString(IDR.string.sync_info_details_error))
    }

    @Test
    fun `last sync text formats the time`() {
        val text = compose { syncLastSyncText("2 minutes ago") }

        assertThat(text).isEqualTo(context.getString(IDR.string.sync_info_last_sync, "2 minutes ago"))
    }

    private fun compose(text: @Composable () -> String): String {
        var result: String? = null
        composeTestRule.setContent { result = text() }
        composeTestRule.waitForIdle()
        return checkNotNull(result)
    }

    private companion object {
        val PENDING_PART = SyncProgressInfoPart(isPending = true)
        val DONE_PART = SyncProgressInfoPart(isPending = false, isDone = true)
        val ONGOING_WITHOUT_COUNTERS_PART = SyncProgressInfoPart(isPending = false, areNumbersVisible = false)
        val ONGOING_WITH_COUNTERS_PART =
            SyncProgressInfoPart(isPending = false, areNumbersVisible = true, currentNumber = 3, totalNumber = 10)
    }
}
