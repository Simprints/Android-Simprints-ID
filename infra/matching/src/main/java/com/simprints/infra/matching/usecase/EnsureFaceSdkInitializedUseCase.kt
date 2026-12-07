package com.simprints.infra.matching.usecase

import android.app.Activity
import com.simprints.face.infra.biosdkresolver.ResolveFaceBioSdkUseCase
import com.simprints.infra.config.store.models.ModalitySdkType
import com.simprints.infra.license.LicenseRepository
import com.simprints.infra.license.LicenseStatus
import com.simprints.infra.license.determineLicenseStatus
import com.simprints.infra.license.models.License.Companion.NO_LICENSE
import com.simprints.infra.license.models.Vendor
import com.simprints.infra.logging.LoggingConstants.CrashReportTag
import com.simprints.infra.logging.Simber
import javax.inject.Inject

/**
 * Makes sure the face bio SDK is initialised before matching.
 *
 * Face capture initialises the SDK at the beginning of the flow, but matching can run in a new process
 * (e.g. after process death restore) where that never happened. In that case the cached license is checked
 * (it may have expired since capture) and used to initialise the SDK.
 *
 * Returns false when the SDK cannot be initialised (missing, expired or rejected license, or SDK error).
 * Callers must not start matching then, and should show the invalid license error instead.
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
    ): Boolean {
        val initializer = resolveFaceBioSdk(sdk).initializer
        if (initializer.isInitialized) return true

        val licenseData = if (sdk == ModalitySdkType.RANK_ONE) {
            val license = licenseRepository.getCachedLicense(Vendor.RankOne)
            val licenseStatus = license.determineLicenseStatus()
            if (license == null || licenseStatus != LicenseStatus.VALID) {
                Simber.e(
                    "Cannot initialise $sdk for matching, license is $licenseStatus",
                    IllegalStateException("Face SDK license is $licenseStatus at matching"),
                    tag = CrashReportTag.FACE_MATCHING,
                )
                return false
            }
            license.data
        } else {
            NO_LICENSE.data
        }

        val isInitialized = initializer.tryInitWithLicense(activity, licenseData)
        if (!isInitialized) {
            Simber.e(
                "Failed to initialise $sdk for matching",
                IllegalStateException("Face SDK initialisation failed at matching"),
                tag = CrashReportTag.FACE_MATCHING,
            )
        }
        return isInitialized
    }
}
