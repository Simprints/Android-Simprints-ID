package com.simprints.feature.dashboard.settings.syncinfo

import com.simprints.infra.composecommon.testtag.TestTagScope

/** Test tags of the sync info screen and panels (handoff section 6.4); exposed as resource IDs for Appium. */
internal object SyncInfoTags : TestTagScope("sync_info") {
    // Standalone screen
    val TOOLBAR = label("toolbar")
    val UP_BUTTON = button("up")

    // Buttons
    val SYNC_RECORDS_BUTTON = button("sync_records")
    val SYNC_IMAGES_BUTTON = button("sync_images")
    val SELECT_MODULES_BUTTON = button("select_modules")
    val LOGIN_BUTTON = button("login")
    val DETAILS_BUTTON = button("details")

    // Configuration refresh bar and status header
    val CONFIG_PROGRESS = label("config_progress")
    val STATUS_HEADER = label("status_header")

    // Re-login section
    val RELOGIN_SECTION = label("relogin_section")

    // Section headers and separators
    val RECORDS_HEADER = label("records_header")
    val IMAGES_HEADER = label("images_header")
    val MODULES_HEADER = label("modules_header")
    val RECORDS_DIVIDER = label("records_divider")
    val IMAGES_DIVIDER = label("images_divider")
    val SECTION_FOOTER = label("section_footer")

    // Counter rows (icon, name and value merged into one node)
    val TOTAL_RECORDS = label("total_records")
    val RECORDS_TO_UPLOAD = label("records_to_upload")
    val RECORDS_TO_DOWNLOAD = label("records_to_download")
    val COMBO_IMAGES_TO_UPLOAD = label("combo_images_to_upload")
    val IMAGES_TO_UPLOAD = label("images_to_upload")

    // Records progress block and footers
    val RECORDS_PROGRESS = label("records_progress")
    val FOOTER_LAST_SYNC = label("footer_last_sync")
    val FOOTER_SYNC_IN_PROGRESS = label("footer_sync_in_progress")
    val FOOTER_SYNC_INCOMPLETE = label("footer_sync_incomplete")
    val FOOTER_LOGGING_OUT = label("footer_logging_out")

    // Image section
    val IMAGE_SECTION = label("image_section")
    val IMAGES_INSTRUCTION_DEFAULT = label("images_instruction_default")
    val IMAGES_INSTRUCTION_OFFLINE = label("images_instruction_offline")
    val IMAGES_PROGRESS = label("images_progress")
    val IMAGES_FOOTER_LAST_SYNC = label("images_footer_last_sync")

    // Module section
    val MODULE_SECTION = label("module_section")
    val MODULE_LIST = label("module_list")
    val MODULES_INSTRUCTION = label("modules_instruction")

    // Info and error popups (own window: tags exposed by SimAlertDialog)
    val INFO_DIALOG = label("info_dialog")
    val ERROR_DIALOG = label("error_dialog")
    val OK_BUTTON = button("ok")

    /** Records instruction line shown for [state], for example `sync_info_lbl_instruction_on_standby`. */
    fun recordsInstruction(state: RecordSyncVisibleState) = label("instruction_${state.name.lowercase()}")

    /** Module list row by position; row 0 is the total. */
    fun moduleItem(index: Int) = item(index)
}
