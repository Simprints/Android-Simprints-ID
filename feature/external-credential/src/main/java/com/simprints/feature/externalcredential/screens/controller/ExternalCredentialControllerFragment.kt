package com.simprints.feature.externalcredential.screens.controller

import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import com.simprints.core.livedata.LiveDataEventObserver
import com.simprints.core.livedata.LiveDataEventWithContentObserver
import com.simprints.feature.exitform.ExitFormContract
import com.simprints.feature.exitform.ExitFormResult
import com.simprints.feature.externalcredential.GraphExternalCredentialInternalDirections
import com.simprints.feature.externalcredential.R
import com.simprints.feature.externalcredential.model.ExternalCredentialParams
import com.simprints.feature.externalcredential.screens.select.ExternalCredentialSelectFragmentDirections
import com.simprints.infra.uibase.navigation.finishWithResult
import com.simprints.infra.uibase.navigation.handleResult
import com.simprints.infra.uibase.navigation.navigateSafely
import com.simprints.infra.uibase.navigation.navigationParams
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
internal class ExternalCredentialControllerFragment : Fragment(R.layout.fragment_external_credential_controller) {
    private val params: ExternalCredentialParams by navigationParams()
    private val viewModel: ExternalCredentialViewModel by activityViewModels()

    private val hostFragment: Fragment?
        get() = childFragmentManager.findFragmentById(R.id.external_credential_host_fragment)

    private val internalNavController: NavController?
        get() = hostFragment?.findNavController()

    private val currentlyDisplayedInternalFragment: Fragment?
        get() = hostFragment?.childFragmentManager?.fragments?.first()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.init(params)

        internalNavController?.setGraph(R.navigation.graph_external_credential_internal)

        findNavController().handleResult<ExitFormResult>(
            this,
            R.id.externalCredentialControllerFragment,
            ExitFormContract.DESTINATION,
        ) {
            val option = it.submittedOption()
            if (option != null) {
                findNavController().finishWithResult(this, it)
            } else {
                internalNavController?.navigateSafely(
                    currentlyDisplayedInternalFragment,
                    GraphExternalCredentialInternalDirections.actionGlobalExternalCredentialSelect(),
                )
            }
        }

        initObservers()
        initListeners()
    }

    private fun initObservers() {
        viewModel.stateLiveData.observe(viewLifecycleOwner) {
        }
        viewModel.finishEvent.observe(
            viewLifecycleOwner,
            LiveDataEventWithContentObserver { result ->
                findNavController().finishWithResult(this, result)
            },
        )
        viewModel.faceSdkInitFailedEvent.observe(
            viewLifecycleOwner,
            LiveDataEventObserver {
                findNavController().navigateSafely(
                    this,
                    R.id.action_global_errorFragment,
                    InvalidFaceLicenseAlert.toAlertArgs(),
                )
            },
        )
    }

    private fun initListeners() {
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            when (internalNavController?.currentDestination?.id) {
                R.id.externalCredentialSkip, R.id.externalCredentialScanQr, R.id.externalCredentialScanOcr -> {
                    internalNavController?.popBackStack()
                }
            }
        }
    }
}
