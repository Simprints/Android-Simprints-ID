package com.simprints.feature.externalcredential.screens.search

import android.app.Dialog
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Bundle
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.activity.addCallback
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.simprints.core.domain.common.FlowType
import com.simprints.core.domain.externalcredential.ExternalCredentialType
import com.simprints.core.livedata.LiveDataEventObserver
import com.simprints.core.livedata.LiveDataEventWithContentObserver
import com.simprints.core.tools.extensions.hideKeyboard
import com.simprints.feature.externalcredential.R
import com.simprints.feature.externalcredential.databinding.FragmentExternalCredentialSearchBinding
import com.simprints.feature.externalcredential.ext.getCredentialFieldTitle
import com.simprints.feature.externalcredential.ext.getCredentialTypeString
import com.simprints.feature.externalcredential.screens.controller.ExternalCredentialViewModel
import com.simprints.feature.externalcredential.screens.scanocr.usecase.ZoomOntoCredentialUseCase
import com.simprints.feature.externalcredential.screens.search.model.ScannedCredentialResult
import com.simprints.feature.externalcredential.screens.search.model.SearchCredentialState
import com.simprints.feature.externalcredential.screens.search.model.SearchState
import com.simprints.feature.externalcredential.view.SkipScanConfirmationDialog
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.MULTI_FACTOR_ID
import com.simprints.infra.logging.Simber
import com.simprints.infra.uibase.navigation.navigateSafely
import com.simprints.infra.uibase.view.applySystemBarInsets
import com.simprints.infra.uibase.viewbinding.viewBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.simprints.infra.resources.R as IDR

@AndroidEntryPoint
internal class ExternalCredentialSearchFragment : Fragment(R.layout.fragment_external_credential_search) {
    private val args: ExternalCredentialSearchFragmentArgs by navArgs()
    private val binding by viewBinding(FragmentExternalCredentialSearchBinding::bind)
    private val mainViewModel: ExternalCredentialViewModel by activityViewModels()
    private val viewModel by viewModels<ExternalCredentialSearchViewModel> {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return viewModelFactory.create(
                    scannedCredentialResult = args.scannedCredentialResult,
                    externalCredentialParams = mainViewModel.params,
                ) as T
            }
        }
    }

    @Inject
    lateinit var viewModelFactory: ExternalCredentialSearchViewModel.Factory

    @Inject
    lateinit var zoomOntoCredentialUseCase: ZoomOntoCredentialUseCase
    private var credentialTextWatcher: TextWatcher? = null
    private var dialog: Dialog? = null

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        applySystemBarInsets(view)
        initObservers()
        viewModel.startSearch(requireActivity())
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            if (mainViewModel.defaultSkipReason != null) {
                showSkipConfirmationDialog()
            } else {
                findNavController().navigate(R.id.externalCredentialSkip)
            }
        }
    }

    override fun onDestroyView() {
        dismissDialog()
        super.onDestroyView()
    }

    override fun onPause() {
        hideKeyboard()
        super.onPause()
    }

    private fun dismissDialog() {
        dialog?.dismiss()
        dialog = null
    }

    private fun initObservers() {
        viewModel.stateLiveData.observe(viewLifecycleOwner) { state ->
            renderCredentialCard(state)
            renderSearchProgress(state.searchState, state.scannedCredentialResult.credentialType, state.flowType)
            renderButtons(state)
        }
        viewModel.finishEvent.observe(
            viewLifecycleOwner,
            LiveDataEventWithContentObserver { result ->
                mainViewModel.finish(result)
            },
        )
        viewModel.faceSdkInitFailed.observe(
            viewLifecycleOwner,
            LiveDataEventObserver { mainViewModel.faceSdkInitFailed() },
        )
    }

    private fun renderCredentialCard(state: SearchCredentialState) = with(binding) {
        val credentialType = state.scannedCredentialResult.credentialType
        val credential = state.displayedCredential.value.prettifyCredential(credentialType)
        val credentialField = resources.getCredentialFieldTitle(credentialType)
        val isEditingCredential = state.isEditingCredential
        renderImage(state.scannedCredentialResult)
        renderCredentialEdit(state)

        credentialEditText.setText(credential)
        documentTypeTitle.text = credentialField
        credentialEditText.inputType = viewModel.getKeyBoardInputType()
        credentialEditText.hint = credentialField
        credentialValue.text = credential
        confirmCredentialCheckbox.isVisible = state.isUserConfirmationRequired && state.searchState != SearchState.Searching
        confirmCredentialCheckbox.text = getString(IDR.string.mfid_confirmation_checkbox_text, credentialField)
        confirmCredentialCheckbox.isChecked = state.isConfirmed && !state.isEditingCredential
        confirmCredentialCheckbox.isEnabled = !state.isEditingCredential

        iconEditCredential.isVisible = state.isEditAvailable
        iconEditCredential.setOnClickListener {
            if (isEditingCredential) {
                viewModel.confirmCredentialUpdate(updatedCredential = credentialEditText.text.toString())
            }
            viewModel.updateIsEditingCredential(isEditing = !isEditingCredential)
        }
        confirmCredentialCheckbox.setOnCheckedChangeListener { _, checkedId ->
            viewModel.updateConfirmation(isConfirmed = checkedId)
        }

        credentialTextWatcher?.let(credentialEditText::removeTextChangedListener)
        credentialTextWatcher = credentialEditText.addTextChangedListener(
            afterTextChanged = { _ ->
                renderEditIcon(isEditingCredential)
            },
        )
    }

    private fun renderSearchProgress(
        searchState: SearchState,
        credentialType: ExternalCredentialType,
        flowType: FlowType,
    ) = with(binding) {
        when (searchState) {
            SearchState.Searching -> {
                searchProgressCard.isVisible = true
                searchResultCard.isVisible = false
            }

            is SearchState.CredentialLinked -> {
                searchProgressCard.isVisible = false
                searchResultCard.isVisible = true

                when (flowType) {
                    FlowType.ENROL -> renderEnrolCredentialLinked(credentialType)
                    else -> { // Identification flow
                        if (searchState.hasSuccessfulVerifications) {
                            renderIdentifyCredentialVerificationConfirmed()
                        } else {
                            renderIdentifyCredentialVerificationFailed(credentialType)
                        }
                    }
                }
            }

            SearchState.CredentialNotFound -> {
                searchProgressCard.isVisible = false
                when (flowType) {
                    FlowType.ENROL -> renderEnrolCredentialNotFound()
                    else -> renderIdentifyCredentialNotFound(credentialType)
                }
            }
        }
    }

    private fun renderEnrolCredentialLinked(credentialType: ExternalCredentialType) = with(binding) {
        iconSearchResult.setImageResource(R.drawable.ic_warning)
        iconSearchResult.isVisible = true
        val credentialField = resources.getCredentialTypeString(credentialType)
        val searchResultText = getString(IDR.string.mfid_search_found_enrol, credentialField)
        textSearchResult.text = searchResultText
        textSearchResult.setTextColor(ContextCompat.getColor(requireContext(), IDR.color.simprints_red))
    }

    private fun renderIdentifyCredentialVerificationConfirmed() = with(binding) {
        iconSearchResult.setImageResource(IDR.drawable.ic_checked_green_large)
        iconSearchResult.isVisible = true
        textSearchResult.setText(IDR.string.mfid_search_found_identification)
        textSearchResult.setTextColor(ContextCompat.getColor(requireContext(), IDR.color.simprints_black))
    }

    private fun renderIdentifyCredentialVerificationFailed(credentialType: ExternalCredentialType) = with(binding) {
        iconSearchResult.setImageResource(R.drawable.ic_warning)
        iconSearchResult.isVisible = true
        val credential = resources.getCredentialTypeString(credentialType)
        textSearchResult.text = getString(IDR.string.mfid_search_found_identification_low_match_score, credential)
        textSearchResult.setTextColor(ContextCompat.getColor(requireContext(), IDR.color.simprints_red))
    }

    private fun renderEnrolCredentialNotFound() = with(binding) {
        searchResultCard.isVisible = false
    }

    private fun renderIdentifyCredentialNotFound(credentialType: ExternalCredentialType) = with(binding) {
        searchResultCard.isVisible = true
        iconSearchResult.isVisible = false
        val credential = resources.getCredentialTypeString(credentialType)
        val credentialField = resources.getCredentialFieldTitle(credentialType)
        val searchResultText = getString(IDR.string.mfid_search_not_found_identification, credentialField, credential)
        textSearchResult.text = searchResultText
        val textColor = IDR.color.simprints_black
        textSearchResult.setTextColor(ContextCompat.getColor(requireContext(), textColor))
    }

    private fun renderButtons(state: SearchCredentialState) = with(binding) {
        val isSearching = state.searchState != SearchState.Searching
        buttonRecapture.isVisible = isSearching
        buttonConfirm.isVisible = isSearching
        buttonConfirm.isEnabled = !state.isUserConfirmationRequired || (state.isConfirmed && !state.isEditingCredential)
        viewModel.getButtonTextResource(state.searchState, state.flowType)?.run(buttonConfirm::setText)
        buttonConfirm.setOnClickListener {
            viewModel.finish(state)
        }
        buttonRecapture.setOnClickListener {
            viewModel.trackRecapture()
            findNavController().navigateSafely(
                this@ExternalCredentialSearchFragment,
                ExternalCredentialSearchFragmentDirections.actionExternalCredentialSearchToExternalCredentialSelectFragment(),
            )
        }
    }

    private fun renderImage(credential: ScannedCredentialResult) {
        val documentImagePath: String? = credential.documentImagePath
        binding.documentPreview.isVisible = documentImagePath != null
        if (documentImagePath == null) return

        try {
            val imagePath: String = credential.zoomedCredentialImagePath ?: documentImagePath
            val displayedImage = BitmapFactory.decodeFile(imagePath)
            binding.documentPreview.setImageBitmap(displayedImage)
        } catch (e: Exception) {
            Simber.e("Unable to get [$documentImagePath] OCR image", e, tag = MULTI_FACTOR_ID)
        }
    }

    private fun renderCredentialEdit(state: SearchCredentialState) = with(binding) {
        val isEditingCredential = state.isEditingCredential
        renderEditIcon(isEditingCredential)
        val iconRes = if (isEditingCredential) {
            R.drawable.ic_done
        } else {
            R.drawable.ic_edit
        }
        iconEditCredential.setImageResource(iconRes)
        credentialValue.isVisible = !isEditingCredential
        credentialEditText.isVisible = isEditingCredential
        if (isEditingCredential) {
            credentialEditText.setSelection(credentialEditText.text.length)
            val inputManager =
                requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            inputManager.showSoftInput(credentialEditText, InputMethodManager.SHOW_IMPLICIT)
        }
        if (!isEditingCredential) {
            hideKeyboard()
        }
    }

    private fun showSkipConfirmationDialog() {
        dismissDialog()
        dialog = SkipScanConfirmationDialog(
            context = requireContext(),
            credentialTypes = mainViewModel.externalCredentialTypes.value.orEmpty(),
            onConfirm = {
                dismissDialog()
                mainViewModel.bypassSkipScreen()
            },
            onCancel = ::dismissDialog,
        ).also { it.show() }
    }

    private fun hideKeyboard() {
        requireActivity().hideKeyboard()
    }

    private fun renderEditIcon(isEditingCredential: Boolean) = with(binding) {
        val isEditIconEnabled = if (isEditingCredential) {
            viewModel.isCredentialFormatValid(credentialEditText.text?.toString())
        } else {
            true
        }
        iconEditCredential.alpha = if (isEditIconEnabled) 1.0f else 0.5f
        iconEditCredential.isEnabled = isEditIconEnabled
    }

    /**
     * Formats the credential for display.
     * Fayda FAN is grouped as 4×4 digits for readability: "1234567812345678" -> "1234 5678 1234 5678"
     * Other credential types are remain as-is.
     */
    private fun String.prettifyCredential(credentialType: ExternalCredentialType): String = when (credentialType) {
        ExternalCredentialType.NHISCard,
        ExternalCredentialType.GhanaIdCard,
        ExternalCredentialType.QRCode,
        -> this
        ExternalCredentialType.FaydaCard -> chunked(4).joinToString(" ")
    }
}
