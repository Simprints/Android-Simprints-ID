package com.simprints.infra.authstore.db

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Status
import com.google.android.gms.tasks.Tasks
import com.google.common.truth.Truth.assertThat
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GetTokenResult
import com.google.firebase.initialize
import com.simprints.infra.authstore.domain.LoginInfoStore
import com.simprints.infra.authstore.exceptions.RemoteDbNotSignedInException
import com.simprints.infra.network.exceptions.NetworkConnectionException
import com.simprints.testtools.common.syntax.assertThrows
import io.mockk.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.management.ManagementFactory
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Singleton
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class FirebaseAuthManagerTest {
    companion object {
        private const val GCP_PROJECT_ID = "GCP_PROJECT_ID"
        private const val API_KEY = "API_KEY"
        private const val APPLICATION_ID = "APPLICATION_ID"
    }

    private val firebaseAuth = mockk<FirebaseAuth>(relaxed = true)
    private val firebaseApp = mockk<FirebaseApp>(relaxed = true)
    private val firebaseUser = mockk<FirebaseUser>(relaxed = true)
    private val loginInfoStore = mockk<LoginInfoStore>(relaxed = true)
    private val context = mockk<Context>(relaxed = true)
    private val firebaseOptionsBuilder = mockk<FirebaseOptions.Builder>(relaxed = true)
    private val firebaseAuthManager = FirebaseAuthManager(loginInfoStore, context, UnconfinedTestDispatcher())

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        mockkStatic(FirebaseAuth::class)
        mockkStatic(FirebaseApp::class)
        mockkStatic(Firebase::class)
        mockkStatic(FirebaseOptions.Builder::class)
        every { FirebaseApp.getInstance(any()) } returns firebaseApp
        every { FirebaseAuth.getInstance(any()) } returns firebaseAuth
        every { firebaseOptionsBuilder.setApiKey(any()) } returns firebaseOptionsBuilder
        every { firebaseOptionsBuilder.setProjectId(any()) } returns firebaseOptionsBuilder
        every { firebaseOptionsBuilder.setApplicationId(any()) } returns firebaseOptionsBuilder
    }

    @Test
    fun `signIn should throw a NetworkConnectionException if Firebase throws FirebaseNetworkException`() =
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.signInWithCustomToken(any()) } throws FirebaseNetworkException("Failed")

            assertThrows<NetworkConnectionException> {
                firebaseAuthManager.signIn(mockk(relaxed = true))
            }
        }

    @Test
    fun `signIn should throw a NetworkConnectionException if Firebase throws ApiException`() = runTest(UnconfinedTestDispatcher()) {
        every { firebaseAuth.signInWithCustomToken(any()) } throws ApiException(Status.RESULT_TIMEOUT)

        assertThrows<NetworkConnectionException> {
            firebaseAuthManager.signIn(mockk(relaxed = true))
        }
    }

    @Test
    fun `signOut should succeed`() = runTest(UnconfinedTestDispatcher()) {
        firebaseAuthManager.signOut()

        verify(exactly = 1) { firebaseAuth.signOut() }
        verify(exactly = 1) { firebaseApp.delete() }
        verify(exactly = 1) { loginInfoStore.clearCachedTokenClaims() }
    }

    @Test
    fun `signOut should succeed if the core app was never set up`() {
        every { FirebaseApp.getInstance(any()) } throws IllegalStateException()
        every { loginInfoStore.coreFirebaseProjectId } returns ""
        every { loginInfoStore.coreFirebaseApplicationId } returns ""
        every { loginInfoStore.coreFirebaseApiKey } returns ""

        firebaseAuthManager.signOut()

        verify(exactly = 0) { firebaseAuth.signOut() }
        verify(exactly = 1) { loginInfoStore.clearCachedTokenClaims() }
    }

    @Test
    fun `signOut should init the core app from the stored options before clearing them`() {
        var areOptionsStored = true
        var isInitialized = false
        every { loginInfoStore.coreFirebaseProjectId } answers { if (areOptionsStored) GCP_PROJECT_ID else "" }
        every { loginInfoStore.coreFirebaseApplicationId } answers { if (areOptionsStored) APPLICATION_ID else "" }
        every { loginInfoStore.coreFirebaseApiKey } answers { if (areOptionsStored) API_KEY else "" }
        every { loginInfoStore.clearCachedTokenClaims() } answers { areOptionsStored = false }
        every { FirebaseApp.getInstance(any()) } answers { if (isInitialized) firebaseApp else error("Not initialized") }
        every { Firebase.initialize(any(), any(), any()) } answers {
            isInitialized = true
            firebaseApp
        }

        firebaseAuthManager.signOut()

        verify(exactly = 1) { firebaseAuth.signOut() }
        verify(exactly = 1) { firebaseApp.delete() }
        assertThat(areOptionsStored).isFalse()
    }

    @Test
    fun `signOut should clear the cached claims if Firebase fails`() {
        every { firebaseAuth.signOut() } throws IllegalStateException("Failed")

        assertThrows<IllegalStateException> { firebaseAuthManager.signOut() }

        verify(exactly = 1) { loginInfoStore.clearCachedTokenClaims() }
    }

    @Test
    fun `signOut should throw a NetworkConnectionException if Firebase throws FirebaseNetworkException`() =
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.signOut() } throws FirebaseNetworkException("Failed")

            assertThrows<NetworkConnectionException> {
                firebaseAuthManager.signOut()
            }
        }

    @Test
    fun `signOut should throw a NetworkConnectionException if Firebase throws ApiException`() = runTest(UnconfinedTestDispatcher()) {
        every { firebaseAuth.signOut() } throws ApiException(Status.RESULT_TIMEOUT)

        assertThrows<NetworkConnectionException> {
            firebaseAuthManager.signOut()
        }
    }

    @Test
    fun `isSignedIn should return true if the project id claim is null`() {
        every { loginInfoStore.projectIdTokenClaim } returns null
        assertThat(firebaseAuthManager.isSignedIn("")).isTrue()
    }

    @Test
    fun `isSignedIn should return true if the project id claim is the same as the project id`() {
        every { loginInfoStore.projectIdTokenClaim } returns "project id"
        assertThat(firebaseAuthManager.isSignedIn("project id")).isTrue()
    }

    @Test
    fun `isSignedIn should return true if the project id claim is not the same as the project id`() {
        every { loginInfoStore.projectIdTokenClaim } returns "project id"
        assertThat(firebaseAuthManager.isSignedIn("another project id")).isFalse()
    }

    @Test
    fun `getCurrentToken throws NetworkConnectionException if Firebase throws FirebaseNetworkException`() {
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.currentUser } returns firebaseUser
            every { firebaseUser.getIdToken(any()) } throws FirebaseNetworkException("Failed")
            assertThrows<NetworkConnectionException> { firebaseAuthManager.getCurrentToken() }
        }
    }

    @Test
    fun `getCurrentToken throws NetworkConnectionException if Firebase throws ApiException`() {
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.currentUser } returns firebaseUser
            every { firebaseUser.getIdToken(any()) } throws ApiException(Status.RESULT_TIMEOUT)
            assertThrows<NetworkConnectionException> { firebaseAuthManager.getCurrentToken() }
        }
    }

    @Test
    fun `getCurrentToken throws NetworkConnectionException if Firebase throws an internal error caused by the network`() {
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.currentUser } returns firebaseUser
            listOf(
                "An internal error has occurred. [ Software caused connection abort ]",
                "An internal error has occurred. [ unexpected end of stream on com.android.okhttp.Address@9b48277f ]",
                "An internal error has occurred. [ Connection reset ]",
            ).map(::FirebaseException).forEach { exception ->
                every { firebaseUser.getIdToken(any()) } throws exception
                val thrown = assertThrows<NetworkConnectionException> { firebaseAuthManager.getCurrentToken() }

                // The socket failure sits between the two, so Simber skips the transformed exception wherever it is logged
                assertThat(thrown.cause).isInstanceOf(SocketException::class.java)
                assertThat(thrown.cause?.cause).isSameInstanceAs(exception)
            }
        }
    }

    @Test
    fun `getCurrentToken rethrows an internal Firebase error that is not caused by the network`() {
        runTest(UnconfinedTestDispatcher()) {
            val exception = FirebaseException("An internal error has occurred. [ INVALID_REFRESH_TOKEN ]")
            every { firebaseAuth.currentUser } returns firebaseUser
            every { firebaseUser.getIdToken(any()) } throws exception
            assertThrows<FirebaseException> { firebaseAuthManager.getCurrentToken() }
        }
    }

    @Test
    fun `getCurrentToken rethrows a non-Firebase exception even if its message mentions the network`() {
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.currentUser } returns firebaseUser
            every { firebaseUser.getIdToken(any()) } throws IllegalStateException("Failed [ Connection reset ]")
            assertThrows<IllegalStateException> { firebaseAuthManager.getCurrentToken() }
        }
    }

    @Test
    fun `getCurrentToken rethrows an internal Firebase error without a reason`() {
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.currentUser } returns firebaseUser
            every { firebaseUser.getIdToken(any()) } throws FirebaseException("An internal error has occurred.")
            assertThrows<FirebaseException> { firebaseAuthManager.getCurrentToken() }
        }
    }

    @Test
    fun `getCurrentToken rethrows FirebaseAuthException even if its message mentions the network`() {
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.currentUser } returns firebaseUser
            every { firebaseUser.getIdToken(any()) } throws FirebaseAuthException("ERROR_USER_TOKEN_EXPIRED", "Failed [ timeout ]")
            assertThrows<FirebaseAuthException> { firebaseAuthManager.getCurrentToken() }
        }
    }

    @Test
    fun `getCurrentToken throws RemoteDbNotSignedInException if FirebaseNoSignedInUserException`() {
        runTest(UnconfinedTestDispatcher()) {
            every { firebaseAuth.currentUser } returns null
            assertThrows<RemoteDbNotSignedInException> { firebaseAuthManager.getCurrentToken() }
        }
    }

    @Test
    fun `getCurrentToken success`() = runTest {
        every { firebaseAuth.currentUser } returns firebaseUser
        every { firebaseUser.getIdToken(any()) } returns Tasks.forResult(GetTokenResult("Token", HashMap()))

        val result = firebaseAuthManager.getCurrentToken()
        assertThat(result).isEqualTo("Token")
    }

    @Test
    fun `getCurrentToken should not use the core app while signOut is deleting it`() {
        assertGetCurrentTokenSurvivesSignOutRace(RacePoint.FETCHING_CORE_APP)
    }

    @Test
    fun `getCurrentToken should not request the token while signOut is deleting the core app`() {
        assertGetCurrentTokenSurvivesSignOutRace(RacePoint.READING_CURRENT_USER)
    }

    @Test
    fun `signOut should not delete the core app while getCurrentToken is using it`() {
        assertGetCurrentTokenSurvivesSignOutRace(RacePoint.SIGN_OUT_BEFORE_DELETE)
    }

    private enum class RacePoint {
        // Token thread pauses after fetching the core app, before creating FirebaseAuth
        FETCHING_CORE_APP,

        // Token thread pauses after creating FirebaseAuth, before requesting the token
        READING_CURRENT_USER,

        // Sign-out starts first and only tries to delete the core app once the token thread is using it
        SIGN_OUT_BEFORE_DELETE,
    }

    /**
     * Pauses the token thread at [racePoint] until sign-out has either deleted the core app (no locking)
     * or is blocked on the [FirebaseAuthManager] monitor (correct locking), then checks the token was
     * retrieved without touching a deleted app and that sign-out still completed.
     */
    private fun assertGetCurrentTokenSurvivesSignOutRace(racePoint: RacePoint) {
        val tokenThreadName = "sync-worker"
        val isDeleted = AtomicBoolean(false)
        val tokenThreadInRace = CountDownLatch(1)
        val signOutThread = AtomicReference<Thread>()
        val holdUntilSignOutBlockedOrDeleted = {
            if (Thread.currentThread().name.startsWith(tokenThreadName)) {
                tokenThreadInRace.countDown()
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                while (!isDeleted.get() && !isBlockedOnAuthManagerLock(signOutThread.get())) {
                    check(System.nanoTime() < deadline) { "Sign-out never attempted to delete the core app" }
                    Thread.sleep(1)
                }
            }
        }
        every { FirebaseApp.getInstance(any()) } answers {
            if (racePoint != RacePoint.READING_CURRENT_USER) holdUntilSignOutBlockedOrDeleted()
            firebaseApp
        }
        every { firebaseApp.delete() } answers { isDeleted.set(true) }
        every { FirebaseAuth.getInstance(firebaseApp) } answers {
            check(!isDeleted.get()) { "FirebaseApp was deleted" }
            firebaseAuth
        }
        every { firebaseAuth.currentUser } answers {
            if (racePoint == RacePoint.READING_CURRENT_USER) holdUntilSignOutBlockedOrDeleted()
            firebaseUser
        }
        every { firebaseAuth.signOut() } answers {
            if (racePoint == RacePoint.SIGN_OUT_BEFORE_DELETE) check(tokenThreadInRace.await(5, TimeUnit.SECONDS))
        }
        every { firebaseUser.getIdToken(any()) } answers {
            check(!isDeleted.get()) { "FirebaseApp was deleted" }
            Tasks.forResult(GetTokenResult("Token", HashMap()))
        }

        var tokenResult: Result<String>? = null
        var signOutResult: Result<Unit>? = null
        val startSignOut = {
            signOutThread.set(thread(name = "sign-out") { signOutResult = runCatching { firebaseAuthManager.signOut() } })
        }
        if (racePoint == RacePoint.SIGN_OUT_BEFORE_DELETE) startSignOut()
        val tokenThread = thread(name = tokenThreadName) {
            tokenResult = runCatching { runBlocking { firebaseAuthManager.getCurrentToken() } }
        }
        assertThat(tokenThreadInRace.await(5, TimeUnit.SECONDS)).isTrue()
        if (racePoint != RacePoint.SIGN_OUT_BEFORE_DELETE) startSignOut()
        tokenThread.join(10_000)
        signOutThread.get().join(10_000)

        assertThat(tokenResult?.getOrThrow()).isEqualTo("Token")
        assertThat(signOutResult?.getOrThrow()).isEqualTo(Unit)
        assertThat(isDeleted.get()).isTrue()
    }

    private fun isBlockedOnAuthManagerLock(thread: Thread?): Boolean = thread != null &&
        thread.state == Thread.State.BLOCKED &&
        ManagementFactory.getThreadMXBean().getThreadInfo(thread.id)?.lockInfo?.className == FirebaseAuthManager::class.java.name

    @Test
    fun `FirebaseAuthManager is a singleton so all injected consumers share the core app lock`() {
        assertThat(FirebaseAuthManager::class.java.isAnnotationPresent(Singleton::class.java)).isTrue()
    }

    @Test
    fun `getCoreApp should init the app if the Firebase getInstance() throws an IllegalStateException`() {
        every { FirebaseApp.getInstance(any()) } throws IllegalStateException() andThenThrows IllegalStateException() andThen firebaseApp
        every { loginInfoStore.coreFirebaseProjectId } returns GCP_PROJECT_ID
        every { loginInfoStore.coreFirebaseApplicationId } returns APPLICATION_ID
        every { loginInfoStore.coreFirebaseApiKey } returns API_KEY
        every { Firebase.initialize(any(), any(), any()) } returns mockk()

        firebaseAuthManager.getCoreApp()

        verify(exactly = 1) {
            Firebase.initialize(
                any(),
                match {
                    it.apiKey == API_KEY && it.applicationId == APPLICATION_ID && it.projectId == GCP_PROJECT_ID
                },
                any(),
            )
        }
    }

    @Test
    fun `getCoreApp should throw an IllegalStateException the app if the Firebase getInstance() throws an IllegalStateException and the coreFirebaseProjectId is empty`() {
        every { FirebaseApp.getInstance(any()) } throws IllegalStateException() andThenThrows IllegalStateException() andThen firebaseApp
        every { loginInfoStore.coreFirebaseProjectId } returns ""
        every { loginInfoStore.coreFirebaseApplicationId } returns APPLICATION_ID
        every { loginInfoStore.coreFirebaseApiKey } returns API_KEY
        every { Firebase.initialize(any(), any(), any()) } returns mockk()

        assertThrows<IllegalStateException> { firebaseAuthManager.getCoreApp() }
    }

    @Test
    fun `getCoreApp should init the app and recreate the app if the Firebase getInstance() throws an IllegalStateException and the initialization failed`() {
        every { FirebaseApp.getInstance(any()) } throws IllegalStateException() andThenThrows IllegalStateException() andThen firebaseApp
        every { loginInfoStore.coreFirebaseProjectId } returns GCP_PROJECT_ID
        every { loginInfoStore.coreFirebaseApplicationId } returns APPLICATION_ID
        every { loginInfoStore.coreFirebaseApiKey } returns API_KEY
        every {
            Firebase.initialize(
                any(),
                any(),
                any(),
            )
        } throws IllegalStateException() andThen mockk<FirebaseApp>()

        firebaseAuthManager.getCoreApp()

        verify(exactly = 1) { firebaseApp.delete() }
        verify(exactly = 2) {
            Firebase.initialize(
                any(),
                match {
                    it.apiKey == API_KEY && it.applicationId == APPLICATION_ID && it.projectId == GCP_PROJECT_ID
                },
                any(),
            )
        }
    }
}
