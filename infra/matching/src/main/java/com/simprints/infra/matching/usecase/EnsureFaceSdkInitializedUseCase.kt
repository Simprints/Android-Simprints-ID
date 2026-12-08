package com.simprints.infra.matching.usecase

import android.app.Activity
import com.simprints.face.infra.biosdkresolver.ResolveFaceBioSdkUseCase
import com.simprints.infra.config.store.models.ModalitySdkType
import com.simprints.infra.license.LicenseRepository
import com.simprints.infra.license.models.License.Companion.NO_LICENSE
import com.simprints.infra.license.models.Vendor
import javax.inject.Inject

/**
 * Makes sure the face bio SDK is initialised before matching.
 *
 * Face capture initialises the SDK at the beginning of the flow, but matching can run in a new process
 * (e.g. after process death restore) where that never happened. The license was validated during capture
 * earlier in the same flow, so the cached one is used as is.
 *
 * Call it before [FaceMatcherUseCase], and do not keep the [Activity] reference for the duration of matching.
 */
class EnsureFaceSdkInitializedUseCase @Inject constructor(
    private val resolveFaceBioSdk: ResolveFaceBioSdkUseCase,
    private val licenseRepository: LicenseRepository,
) {
    suspend operator fun invoke(
        activity: Activity,
        sdk: ModalitySdkType,
    ) {
        val initializer = resolveFaceBioSdk(sdk).initializer
        if (initializer.isInitialized) return

        val license = if (sdk == ModalitySdkType.RANK_ONE) {
            checkNotNull(licenseRepository.getCachedLicense(Vendor.RankOne)) { "No cached license to initialise $sdk for matching" }
        } else {
            NO_LICENSE
        }
        check(initializer.tryInitWithLicense(activity, license.data)) { "Failed to initialise $sdk for matching" }
    }
}
