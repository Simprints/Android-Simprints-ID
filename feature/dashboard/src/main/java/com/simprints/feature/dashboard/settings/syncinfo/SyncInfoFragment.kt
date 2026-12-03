package com.simprints.feature.dashboard.settings.syncinfo

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.simprints.core.tools.utils.TimeUtils
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.databinding.FragmentSyncInfoBinding
import com.simprints.feature.dashboard.settings.syncinfo.modulecount.ModuleCountAdapter
import com.simprints.feature.dashboard.view.ConfigurableSyncInfoFragmentContainer
import com.simprints.infra.composecommon.simComposeView
import com.simprints.infra.uibase.view.applySystemBarInsets
import com.simprints.infra.uibase.view.setPulseAnimation
import com.simprints.infra.uibase.viewbinding.viewBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.simprints.infra.resources.R as IDR

@AndroidEntryPoint
internal class SyncInfoFragment : Fragment(R.layout.fragment_sync_info) {
    private val viewModel: SyncInfoViewModel by viewModels()
    private val binding by viewBinding(FragmentSyncInfoBinding::bind)
    private val moduleCountAdapter by lazy { ModuleCountAdapter() }

    private var syncInfoConfig: SyncInfoFragmentConfig = SyncInfoFragmentConfig()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        syncInfoConfig =
            (container?.parent as? ConfigurableSyncInfoFragmentContainer)?.syncInfoFragmentConfig
                ?: SyncInfoFragmentConfig()
        viewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = syncInfoConfig.isSyncInfoLogoutOnComplete))
        return if (BuildConfig.COMPOSE_UI_ENABLED) {
            // The standalone destination has the toolbar; inside a host container the panel renders the container's
            // configuration (handoff section 8, interim effect of PR-2). Since PR-4 (Main) and PR-5 (Logout sync) no host nests
            // this Fragment with the flag on (each shell renders its own panel), so only the standalone branch is reached; the
            // cleanup removes the container path.
            val config = syncInfoConfig
            val actions = syncInfoActions()
            simComposeView {
                if (config.isSyncInfoToolbarVisible) {
                    SyncInfoScreen(viewModel = viewModel, config = config, actions = actions)
                } else {
                    SyncInfoPanel(viewModel = viewModel, config = config, actions = actions)
                }
            }
        } else {
            super.onCreateView(inflater, container, savedInstanceState)
        }
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        if (!BuildConfig.COMPOSE_UI_ENABLED) {
            setupLegacyUi(view)
        }
        // Shared by both variants (CP-S16)
        registerSyncInfoResults(viewModel, SyncInfoRenderRules.currentDestinationId(syncInfoConfig))
    }

    private fun setupLegacyUi(view: View) {
        applySystemBarInsets(view)

        binding.selectedModulesView.adapter = moduleCountAdapter

        setupClickListeners()
        observeState()
    }

    override fun onDestroyView() {
        if (!BuildConfig.COMPOSE_UI_ENABLED) {
            binding.selectedModulesView.adapter = null
            binding.eventSyncProgressBar.setPulseAnimation(isEnabled = false)
            binding.imageSyncProgressBar.setPulseAnimation(isEnabled = false)
        }
        super.onDestroyView()
    }

    private fun setupClickListeners() {
        binding.buttonSelectModules.setOnClickListener {
            navigateToModuleSelection()
        }
        binding.textEventSyncInstructionsNoModules.setOnClickListener {
            navigateToModuleSelection()
        }
        binding.syncSettingsButton.setOnClickListener {
            navigateToStandaloneSyncInfo()
        }
        binding.syncInfoToolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }
        binding.syncReloginRequiredLoginButton.setOnClickListener {
            viewModel.onAction(SyncInfoUiAction.RequestLogin)
        }
        binding.buttonSyncRecordsNow.setOnClickListener {
            viewModel.onAction(SyncInfoUiAction.SyncRecordsClicked)
        }
        binding.buttonSyncImagesNow.setOnClickListener {
            viewModel.onAction(SyncInfoUiAction.SyncImagesClicked)
        }
        binding.textEventSyncInstructionsCommCarePermission.setOnClickListener {
            openAppDetailsSettings()
        }
        binding.textEventSyncInstructionsOffline.setOnClickListener {
            openWirelessSettings()
        }
        binding.textImageSyncInstructionsOffline.setOnClickListener {
            openWirelessSettings()
        }
        binding.textEventSyncInstructionsDefault.showInfoPopupOnClick(getString(IDR.string.sync_info_details_event_sync_default))
        binding.textImageSyncInstructionsDefault.showInfoPopupOnClick(getString(IDR.string.sync_info_details_image_sync_default))
        binding.textModuleSyncInstructions.showInfoPopupOnClick(getString(IDR.string.sync_info_details_module_selection))
    }

    private fun View.showInfoPopupOnClick(message: String) {
        setOnClickListener {
            AlertDialog
                .Builder(requireContext())
                .setMessage(message)
                .setPositiveButton(IDR.string.sync_info_details_ok) { di, _ -> di.dismiss() }
                .create()
                .show()
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.uiEffect.collect(::handleEffect) }
            }
        }
    }

    private fun render(state: SyncInfoUiState) {
        renderSyncInfo(state.syncInfo, syncInfoConfig)
    }

    private fun handleEffect(effect: SyncInfoUiEffect) {
        when (effect) {
            is SyncInfoUiEffect.NavigateToLogin -> navigateToLogin(effect.params)
        }
    }

    private fun renderSyncInfo(
        syncInfo: SyncInfo,
        config: SyncInfoFragmentConfig,
    ) {
        // App toolbar
        binding.appBarLayout.isVisible = config.isSyncInfoToolbarVisible

        // Config loading progress bar: using `isInvisible` because the empty space should still be there if no progress bar
        binding.progressConfigRefresh.isInvisible = !syncInfo.isConfigurationLoadingProgressBarVisible

        // Sync info header
        binding.syncStatusHeader.isVisible = config.isSyncInfoStatusHeaderVisible
        binding.syncSettingsButton.isVisible = config.isSyncInfoStatusHeaderSettingsButtonVisible

        // Section separators
        binding.headerRecordSync.isVisible = config.areSyncInfoSectionHeadersVisible
        binding.sectionDivider1.isVisible = config.areSyncInfoSectionHeadersVisible
        binding.headerImageSync.isVisible = config.areSyncInfoSectionHeadersVisible
        binding.sectionDivider2.isVisible = config.areSyncInfoSectionHeadersVisible
        binding.headerModuleSelection.isVisible = config.areSyncInfoSectionHeadersVisible
        binding.sectionFooter.isVisible = !config.areSyncInfoSectionHeadersVisible

        // Re-login section
        binding.syncReLoginRequiredSection.isVisible = syncInfo.isLoginPromptSectionVisible

        // Records section
        renderRecordsSection(syncInfo.syncInfoSectionRecords, config)

        // Images section
        binding.layoutImagesSync.isVisible = SyncInfoRenderRules.isImageSectionVisible(config, syncInfo)
        renderImagesSection(syncInfo.syncInfoSectionImages)

        // Modules section
        renderModulesSection(syncInfo.syncInfoSectionModules, config)
    }

    private fun renderRecordsSection(
        records: SyncInfoSectionRecords,
        config: SyncInfoFragmentConfig,
    ) {
        // Counter - total records
        binding.totalRecordsCount.isVisible = records.counterTotalRecords.isNotBlank()
        binding.totalRecordsCount.text = records.counterTotalRecords
        binding.totalRecordsProgress.isVisible = records.counterTotalRecords.isBlank()

        // Counter - records to upload
        binding.layoutRecordsToDownload.isVisible = records.isCounterRecordsToDownloadVisible
        binding.recordsToUploadCount.isVisible = records.counterRecordsToUpload.isNotBlank()
        binding.recordsToUploadCount.text = records.counterRecordsToUpload
        binding.recordsToUploadProgress.isVisible = records.counterRecordsToUpload.isBlank()

        // Counter - records to download
        binding.recordsToDownloadCount.isVisible = records.counterRecordsToDownload.isNotBlank()
        binding.recordsToDownloadCount.text = records.counterRecordsToDownload
        binding.recordsToDownloadProgress.isVisible = records.counterRecordsToDownload.isBlank()

        // Counter - images to upload (may be combined with records)
        binding.layoutComboImageCounter.isVisible = config.isSyncInfoRecordsImagesCombined
        binding.comboImagesToUploadCount.isVisible = records.counterImagesToUpload.isNotBlank()
        binding.comboImagesToUploadCount.text = records.counterImagesToUpload
        binding.comboImagesToUploadProgress.isVisible = records.counterImagesToUpload.isBlank()

        // Instructions
        binding.textEventSyncInstructionsDefault.isVisible = records.recordSyncVisibleState == RecordSyncVisibleState.ON_STANDBY
        binding.textEventSyncInstructionsCommCarePermission.isVisible =
            records.recordSyncVisibleState == RecordSyncVisibleState.COMM_CARE_ERROR
        binding.textEventSyncInstructionsOffline.isVisible = records.recordSyncVisibleState == RecordSyncVisibleState.OFFLINE_ERROR
        binding.textEventSyncInstructionsNoModules.isVisible = records.recordSyncVisibleState == RecordSyncVisibleState.NO_MODULES_ERROR
        binding.textEventSyncInstructionsError.isVisible = records.recordSyncVisibleState == RecordSyncVisibleState.ERROR
        binding.textEventSyncInstructionsError.showInfoPopupOnClick(errorPopupMessage(records.instructionPopupErrorInfo))

        // Progress: using `isInvisible` because the empty space should still be there if no progress bar
        binding.layoutEventSyncProgress.isInvisible = !records.isProgressVisible
        renderProgress(
            records.progress,
            binding.eventSyncProgressBar,
            binding.textEventSyncProgress,
            IDR.string.sync_info_item_record_or_event,
            IDR.string.sync_info_item_image,
        )
        binding.eventSyncProgressBar.setPulseAnimation(isEnabled = records.isProgressVisible)

        // Sync button
        binding.buttonSyncRecordsNow.isVisible = SyncInfoRenderRules.isSyncButtonVisible(config, records)
        binding.buttonSyncRecordsNow.isEnabled = records.isSyncButtonEnabled
        binding.buttonSyncRecordsNow.text = getString(SyncInfoRenderRules.syncButtonText(records))

        // Footer
        binding.textFooterRecordSyncInProgress.isVisible = SyncInfoRenderRules.isFooterSyncInProgressVisible(config, records)
        binding.layoutFooterRecordLoggingOut.isVisible = records.isFooterReadyToLogOutVisible
        binding.textFooterRecordSyncIncomplete.isVisible = records.isFooterSyncIncompleteVisible
        binding.textFooterRecordLastSyncedWhen.isVisible = records.isFooterLastSyncTimeVisible
        binding.textFooterRecordLastSyncedWhen.text =
            String.format(getString(IDR.string.sync_info_last_sync), records.footerLastSyncMinutesAgo)
    }

    private fun errorPopupMessage(error: SyncInfoError): String = when (val message = SyncInfoRenderRules.errorPopupMessage(error)) {
        SyncInfoRenderRules.ErrorPopupMessage.TooManyRequests -> getString(IDR.string.sync_info_details_too_many_modules)

        is SyncInfoRenderRules.ErrorPopupMessage.MaintenanceWithOutage -> getString(
            IDR.string.error_backend_maintenance_with_time_message,
            TimeUtils.getFormattedEstimatedOutage(message.estimatedOutage),
        )

        SyncInfoRenderRules.ErrorPopupMessage.Maintenance -> getString(IDR.string.error_backend_maintenance_message)

        SyncInfoRenderRules.ErrorPopupMessage.Generic -> getString(IDR.string.sync_info_details_error)
    }

    private fun renderImagesSection(images: SyncInfoSectionImages) {
        // Counter - images to upload
        binding.imagesToUploadCount.isVisible = images.counterImagesToUpload.isNotBlank()
        binding.imagesToUploadCount.text = images.counterImagesToUpload
        binding.imagesToUploadProgress.isVisible = images.counterImagesToUpload.isBlank()

        // Handle instruction visibility
        binding.textImageSyncInstructionsDefault.isVisible = images.isInstructionDefaultVisible
        binding.textImageSyncInstructionsOffline.isVisible = images.isInstructionOfflineVisible

        // Progress: using `isInvisible` because the empty space should still be there if no progress bar
        binding.layoutImageSyncProgress.isInvisible = !images.isProgressVisible
        renderProgress(images.progress, binding.imageSyncProgressBar, binding.textImageSyncProgress, IDR.string.sync_info_item_image)
        binding.imageSyncProgressBar.setPulseAnimation(isEnabled = images.isProgressVisible)

        // Sync button
        binding.buttonSyncImagesNow.isEnabled = images.isSyncButtonEnabled
        binding.buttonSyncImagesNow.text = getString(SyncInfoRenderRules.imageSyncButtonText(images))
        binding.buttonSyncImagesNow.backgroundTintList = ContextCompat.getColorStateList(
            requireContext(),
            SyncInfoRenderRules.imageSyncButtonColor(images),
        )

        // Footer: using `isInvisible` because the empty space should still be there if no visible footer
        binding.textFooterImageLastSyncedWhen.isInvisible = !images.isFooterLastSyncTimeVisible
        binding.textFooterImageLastSyncedWhen.text =
            String.format(getString(IDR.string.sync_info_last_sync), images.footerLastSyncMinutesAgo)
    }

    private fun renderModulesSection(
        modules: SyncInfoSectionModules,
        config: SyncInfoFragmentConfig,
    ) {
        binding.layoutModuleSelection.isVisible = SyncInfoRenderRules.isModuleSectionVisible(config, modules)
        binding.selectedModulesView.isVisible = config.isSyncInfoModuleListVisible

        moduleCountAdapter.submitList(modules.moduleCounts)

        val itemHeight = resources.getDimensionPixelSize(R.dimen.module_item_height)
        val itemCount = modules.moduleCounts.size.coerceAtMost(MAX_MODULE_LIST_HEIGHT_ITEMS)
        binding.selectedModulesView.let { recyclerView ->
            recyclerView.post {
                recyclerView.layoutParams = recyclerView.layoutParams.apply {
                    height = itemHeight * itemCount
                }
                recyclerView.requestLayout()
            }
        }
    }

    private fun renderProgress(
        progress: SyncProgressInfo,
        progressBar: LinearProgressIndicator,
        textView: TextView,
        vararg itemNameResIDs: Int,
    ) {
        progressBar.progress = progress.progressBarPercentage
        val progressText = progress.progressParts
            .mapIndexed { index, part ->
                val itemName = getString(itemNameResIDs.getOrNull(index) ?: IDR.string.sync_info_item_default)
                when (val line = SyncInfoRenderRules.progressLine(part)) {
                    SyncInfoRenderRules.ProgressLine.Pending -> getString(IDR.string.sync_info_progress_pending, itemName)
                    SyncInfoRenderRules.ProgressLine.Done -> getString(IDR.string.sync_info_progress_complete, itemName)
                    SyncInfoRenderRules.ProgressLine.OngoingWithoutCounters -> getString(
                        IDR.string.sync_info_progress_ongoing_no_counters,
                        itemName,
                    )

                    is SyncInfoRenderRules.ProgressLine.Ongoing -> getString(
                        IDR.string.sync_info_progress_ongoing,
                        itemName,
                        line.current,
                        line.total,
                    )
                }
            }.joinToString(separator = "\n")

        textView.text = progressText
    }

    private companion object {
        private const val MAX_MODULE_LIST_HEIGHT_ITEMS = 5
    }
}
