package com.simprints.infra.authlogic.authenticator

import com.simprints.core.DispatcherIO
import com.simprints.fingerprint.infra.scanner.ScannerManager
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.authstore.domain.models.Token
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.credential.store.CredentialImageRepository
import com.simprints.infra.enrolment.records.repository.EnrolmentRecordRepository
import com.simprints.infra.events.EventRepository
import com.simprints.infra.images.ImageRepository
import com.simprints.infra.license.LicenseRepository
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.LOGOUT
import com.simprints.infra.logging.Simber
import com.simprints.infra.network.SimNetwork
import com.simprints.infra.recent.user.activity.RecentUserActivityManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class SignerManager @Inject constructor(
    private val configRepository: ConfigRepository,
    private val authStore: AuthStore,
    private val recentUserActivityManager: RecentUserActivityManager,
    private val simNetwork: SimNetwork,
    private val imageRepository: ImageRepository,
    private val credentialImageRepository: CredentialImageRepository,
    private val eventRepository: EventRepository,
    private val enrolmentRecordRepository: EnrolmentRecordRepository,
    private val licenseRepository: LicenseRepository,
    private val scannerManager: ScannerManager,
    @param:DispatcherIO private val dispatcher: CoroutineDispatcher,
) {
    val signedInProjectId: String
        get() = authStore.signedInProjectId

    suspend fun signIn(
        projectId: String,
        token: Token,
    ) = withContext(dispatcher) {
        try {
            // Store Firebase token so it can be used by ConfigRepository
            authStore.storeFirebaseToken(token)
            configRepository.refreshProject(projectId)
            // Only store credentials if all other calls succeeded. This avoids the undefined state
            // where credentials are store (i.e. user is considered logged in) but project configuration
            // is missing
            authStore.signedInProjectId = projectId
        } catch (e: Exception) {
            authStore.clearFirebaseToken()
            configRepository.clearData()
            authStore.cleanCredentials()

            throw e
        }
    }

    suspend fun signOut() = withContext(dispatcher) {
        simNetwork.resetApiBaseUrl()
        configRepository.clearData()
        recentUserActivityManager.clearRecentActivity()

        imageRepository.deleteStoredImages()
        credentialImageRepository.deleteAllCredentialScans()
        // Needs the signed-in project ID to open the encrypted database
        enrolmentRecordRepository.deleteAll()
        scannerManager.deleteFirmwareFiles()
        licenseRepository.deleteCachedLicenses()

        authStore.cleanCredentials()
        authStore.clearFirebaseToken()

        // Events are wiped only once the project ID is cleared: scopes created by work still running until then
        // are stamped with the old project ID and would otherwise survive into the next sign-in, where the
        // backend rejects their upload. Scopes created from now on are stamped NOT_SIGNED_IN and dropped when closed.
        eventRepository.deleteAll()

        Simber.i("Signed out", tag = LOGOUT)
    }
}
