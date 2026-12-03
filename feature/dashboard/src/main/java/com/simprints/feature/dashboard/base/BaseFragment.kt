package com.simprints.feature.dashboard.base

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.composecommon.simComposeView
import com.simprints.infra.uibase.navigation.navigateSafely
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
internal class BaseFragment : Fragment(R.layout.fragment_base) {
    @Inject
    lateinit var authStore: AuthStore

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? = if (BuildConfig.COMPOSE_UI_ENABLED) {
        simComposeView { BaseScreenContent() }
    } else {
        super.onCreateView(inflater, container, savedInstanceState)
    }

    // Shared by both variants.
    override fun onResume() {
        super.onResume()
        if (authStore.signedInProjectId.isNotEmpty()) {
            findNavController().navigateSafely(this, BaseFragmentDirections.actionBaseFragmentToMainFragment())
        } else {
            findNavController().navigateSafely(this, BaseFragmentDirections.actionToRequestLoginFragment())
        }
    }
}
