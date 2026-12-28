package com.simprints.infra.authstore.db

import android.content.Context
import com.google.android.gms.common.api.ApiException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.initialize
import com.simprints.core.DispatcherIO
import com.simprints.infra.authstore.domain.JwtTokenHelper.Companion.extractTokenPayloadAsJson
import com.simprints.infra.authstore.domain.LoginInfoStore
import com.simprints.infra.authstore.domain.models.Token
import com.simprints.infra.authstore.exceptions.RemoteDbNotSignedInException
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.LOGIN
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.LOGOUT
import com.simprints.infra.logging.Simber
import com.simprints.infra.network.exceptions.NetworkConnectionException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.SocketException
import javax.inject.Inject
import javax.inject.Singleton

// Singleton so all consumers share the same lock guarding the process-wide core FirebaseApp
@Singleton
internal class FirebaseAuthManager @Inject constructor(
    private val loginInfoStore: LoginInfoStore,
    @param:ApplicationContext private val context: Context,
    @param:DispatcherIO private val dispatcherIO: CoroutineDispatcher,
) {
    suspend fun signIn(token: Token) {
        cacheTokenClaims(token.value)
        cacheFirebaseOptions(token)
        val result = try {
            getCoreAuth().signInWithCustomToken(token.value).await()
        } catch (e: Exception) {
            throw transformFirebaseExceptionIfNeeded(e)
        }
        Simber.d("Signed in with: ${result.user?.uid}")
    }

    fun signOut() {
        try {
            getCoreAuth().signOut()
            tryToDeleteCoreApp()
        } catch (_: CoreAppNotConfiguredException) {
            Simber.i("Core Firebase app was never set up, nothing to sign out of", tag = LOGOUT)
        } catch (e: Exception) {
            throw transformFirebaseExceptionIfNeeded(e)
        } finally {
            // Must be cleared last: signing out may need the stored Firebase options to initialize the core app
            clearCachedTokenClaims()
        }
    }

    fun isSignedIn(projectId: String): Boolean {
        val lastProjectIdClaim = loginInfoStore.projectIdTokenClaim
        return if (!lastProjectIdClaim.isNullOrEmpty()) {
            lastProjectIdClaim == projectId
        } else {
            // If projectId claim is not in the shared prefs, it's because the user
            // updated the app from a version that didn't have the claim cache built.
            // In this case we assume that the token is valid.
            true
        }
    }

    suspend fun getCurrentToken(): String = withContext(dispatcherIO) {
        // Projects that were signed in and then updated to 2021.2.0 need to check the
        // previous Firebase project until they login again.
        val result = try {
            // getIdToken() resolves the core app again, so create the task under the same lock as
            // tryToDeleteCoreApp and only await it once the lock is released
            val tokenTask = synchronized(this@FirebaseAuthManager) {
                getCoreAuth().currentUser?.getIdToken(false)
            }
            tokenTask?.await()
        } catch (ex: Exception) {
            val transformed = transformFirebaseExceptionIfNeeded(ex)
            Simber.e("Failed to get access token", transformed, tag = LOGIN)
            throw transformed
        }

        result
            ?.token
            ?.also { cacheTokenClaims(it) }
            ?: throw RemoteDbNotSignedInException()
    }

    private fun cacheTokenClaims(claim: String) {
        extractTokenPayloadAsJson(claim)?.let {
            if (it.has(TOKEN_PROJECT_ID_CLAIM)) {
                loginInfoStore.projectIdTokenClaim = it.getString(TOKEN_PROJECT_ID_CLAIM)
            }
        }
    }

    private fun cacheFirebaseOptions(token: Token) {
        loginInfoStore.coreFirebaseProjectId = token.projectId
        loginInfoStore.coreFirebaseApplicationId = token.applicationId
        loginInfoStore.coreFirebaseApiKey = token.apiKey
    }

    private fun getFirebaseOptions(token: Token): FirebaseOptions = FirebaseOptions
        .Builder()
        .setProjectId(token.projectId)
        .setApplicationId(token.applicationId)
        .setApiKey(token.apiKey)
        .build()

    private fun initializeCoreProject(
        token: Token,
        context: Context,
    ) {
        try {
            Firebase.initialize(
                context.applicationContext,
                getFirebaseOptions(token),
                CORE_BACKEND_PROJECT,
            )
        } catch (_: IllegalStateException) {
            // IllegalStateException = FirebaseApp name coreBackendFirebaseProject already exists!
            // We re-initialize because they might be signing into a different project.
            tryToDeleteCoreApp()
            Firebase.initialize(
                context.applicationContext,
                getFirebaseOptions(token),
                CORE_BACKEND_PROJECT,
            )
        }
    }

    @Synchronized
    private fun tryToDeleteCoreApp() {
        try {
            getCoreApp().delete()
        } catch (ex: IllegalStateException) {
            Simber.e("Failed to delete core app", ex, tag = LOGIN)
        }
    }

    private fun clearCachedTokenClaims() {
        loginInfoStore.clearCachedTokenClaims()
    }

    /**
     * Get the FirebaseApp that corresponds with the core backend. This FirebaseApp is only
     * initialized once the client has logged in.
     * @see signIn
     * @return FirebaseApp
     * @throws IllegalStateException if not initialized
     */
    fun getCoreApp() = try {
        getCoreFirebaseApp()
    } catch (ex: IllegalStateException) {
        getCoreAppOrAttemptInit()
    }

    // Synchronized with tryToDeleteCoreApp so the core app can't be deleted between being fetched and used
    @Synchronized
    private fun getCoreAuth() = FirebaseAuth.getInstance(getCoreApp())

    private fun getCoreFirebaseApp() = FirebaseApp.getInstance(CORE_BACKEND_PROJECT)

    @Synchronized
    private fun getCoreAppOrAttemptInit() = try {
        // We try to return the core app right away in case there are follow on synchronized requests
        getCoreFirebaseApp()
    } catch (ex: IllegalStateException) {
        val token = Token(
            "",
            loginInfoStore.coreFirebaseProjectId,
            loginInfoStore.coreFirebaseApiKey,
            loginInfoStore.coreFirebaseApplicationId,
        )
        if (token.projectId.isEmpty() || token.apiKey.isEmpty() || token.applicationId.isEmpty()) {
            throw CoreAppNotConfiguredException()
        }

        initializeCoreProject(token, context)
        getCoreFirebaseApp()
    }

    private fun transformFirebaseExceptionIfNeeded(e: Exception): Exception {
        // Rethrow as NetworkConnectionException so we handle it properly as connectivity issue
        if (e is FirebaseNetworkException || e is ApiException) return NetworkConnectionException(cause = e)

        // Firebase Auth reports some connection failures as a generic internal error without a cause,
        // e.g. "An internal error has occurred. [ Software caused connection abort ]".
        // Restore the socket failure as the cause, so it is handled (and logged) like any other network failure.
        val networkReason = e.internalErrorNetworkReason() ?: return e
        return NetworkConnectionException(cause = SocketException(networkReason).apply { initCause(e) })
    }

    private fun Exception.internalErrorNetworkReason(): String? {
        if (this !is FirebaseException || this is FirebaseAuthException) return null
        val reason = message
            .orEmpty()
            .substringAfter('[', missingDelimiterValue = "")
            .substringBefore(']')
            .trim()
        return reason.takeIf { NETWORK_ERROR_REASONS.any { reason.contains(it, ignoreCase = true) } }
    }

    private class CoreAppNotConfiguredException : IllegalStateException("Core Firebase App options are not stored")

    companion object {
        private const val TOKEN_PROJECT_ID_CLAIM = "projectId"
        private const val CORE_BACKEND_PROJECT = "coreBackendFirebaseProject"
        private val NETWORK_ERROR_REASONS = listOf(
            "connection abort",
            "connection reset",
            "connection refused",
            "connection closed",
            "unexpected end of stream",
            "broken pipe",
            "timeout",
            "timed out",
            "failed to connect",
            "unable to resolve host",
            "network is unreachable",
        )
    }
}
