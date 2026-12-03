package com.simprints.feature.dashboard.compose

import android.os.Bundle
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.settings.SettingsGatedAction
import com.simprints.feature.dashboard.settings.about.AboutGatedAction
import com.simprints.feature.dashboard.tools.enterSettingsPassword
import com.simprints.feature.dashboard.tools.hostedFragment
import com.simprints.feature.dashboard.tools.launchRecreatableInHiltContainer
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * The shell's password unlock bridge (handoff sections 6.1, 13.1, P2-D4, BR-7): action keys are routed to the Settings and
 * About flows as the legacy Fragments' `fromKey` did; unknown keys are dropped; unlocks wait in a buffer until collected and are
 * delivered once; the real `SettingsPasswordDialogFragment` on the registered Fragment's `childFragmentManager` reaches the
 * bridge, also after the Fragment is re-created with the dialog open (rotation). The Logout shell's registration
 * ([PasswordUnlockBridge.registerForDecline], PR-6) sends every unlock to the Decline flow, whatever its key, as the legacy
 * Decline Fragment listened; the keyed routing never feeds that flow.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class PasswordUnlockBridgeTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    private val bridge = PasswordUnlockBridge()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun `language unlocks go to settings`() {
        bridge.onUnlocked(SettingsGatedAction.LANGUAGE.key)

        assertThat(next(bridge.settingsUnlocks)).isEqualTo(SettingsGatedAction.LANGUAGE)
        assertThat(nothingIn(bridge.aboutUnlocks)).isTrue()
    }

    @Test
    fun `logout and troubleshooting unlocks go to about in order`() {
        bridge.onUnlocked(AboutGatedAction.LOGOUT.key)
        bridge.onUnlocked(AboutGatedAction.TROUBLESHOOTING.key)

        assertThat(next(bridge.aboutUnlocks, count = 2)).containsExactly(AboutGatedAction.LOGOUT, AboutGatedAction.TROUBLESHOOTING).inOrder()
        assertThat(nothingIn(bridge.settingsUnlocks)).isTrue()
    }

    @Test
    fun `unknown and missing action keys are dropped`() {
        bridge.onUnlocked("unknown")
        bridge.onUnlocked(null)

        assertThat(nothingIn(bridge.settingsUnlocks)).isTrue()
        assertThat(nothingIn(bridge.aboutUnlocks)).isTrue()
    }

    @Test
    fun `keyed unlocks never reach the decline flow`() {
        bridge.onUnlocked(SettingsGatedAction.LANGUAGE.key)
        bridge.onUnlocked(AboutGatedAction.LOGOUT.key)
        bridge.onUnlocked(null)

        assertThat(nothingIn(bridge.declineUnlocks)).isTrue()
    }

    @Test
    fun `decline unlocks go to the decline flow only, buffered and once each`() {
        bridge.onDeclineUnlocked()
        bridge.onDeclineUnlocked()

        assertThat(next(bridge.declineUnlocks, count = 2)).hasSize(2)
        assertThat(nothingIn(bridge.declineUnlocks)).isTrue()
        assertThat(nothingIn(bridge.settingsUnlocks)).isTrue()
        assertThat(nothingIn(bridge.aboutUnlocks)).isTrue()
    }

    @Test
    fun `an unlock waits until it is collected and is delivered once`() {
        bridge.onUnlocked(SettingsGatedAction.LANGUAGE.key)

        assertThat(next(bridge.settingsUnlocks)).isEqualTo(SettingsGatedAction.LANGUAGE)
        assertThat(nothingIn(bridge.settingsUnlocks)).isTrue()
    }

    @Test
    fun `the password dialog shown on the shell reaches the bridge with its action key`() {
        val scenario = launchRecreatableInHiltContainer { BridgeHostFragment() }
        val host = scenario.hostedFragment<BridgeHostFragment>()
        showDialog(host, action = AboutGatedAction.TROUBLESHOOTING.key)

        enterSettingsPassword(PASSWORD)
        idle()

        assertThat(next(host.bridge.aboutUnlocks)).isEqualTo(AboutGatedAction.TROUBLESHOOTING)
        scenario.close()
    }

    @Test
    fun `a wrong password unlocks nothing`() {
        val scenario = launchRecreatableInHiltContainer { BridgeHostFragment() }
        val host = scenario.hostedFragment<BridgeHostFragment>()
        showDialog(host, action = SettingsGatedAction.LANGUAGE.key)

        enterSettingsPassword("9999")
        idle()

        assertThat(nothingIn(host.bridge.settingsUnlocks)).isTrue()
        scenario.close()
    }

    // BR-7: the dialog is restored after re-creation and its result reaches the bridge the new shell registered
    @Test
    fun `an unlock in a dialog restored after rotation reaches the re-created shell's bridge`() {
        val scenario = launchRecreatableInHiltContainer { BridgeHostFragment() }
        showDialog(scenario.hostedFragment(), action = SettingsGatedAction.LANGUAGE.key)

        scenario.recreate()
        idle()
        val recreated = scenario.hostedFragment<BridgeHostFragment>()
        enterSettingsPassword(PASSWORD)
        idle()

        assertThat(next(recreated.bridge.settingsUnlocks)).isEqualTo(SettingsGatedAction.LANGUAGE)
        scenario.close()
    }

    // PR-6: the Logout shell shows the dialog without an action key (the legacy Decline arguments); any unlock is Decline's
    @Test
    fun `the decline password dialog shown on a logout shell reaches the decline flow`() {
        val scenario = launchRecreatableInHiltContainer { DeclineBridgeHostFragment() }
        val host = scenario.hostedFragment<DeclineBridgeHostFragment>()
        showDialog(host, action = null)

        enterSettingsPassword(PASSWORD)
        idle()

        assertThat(next(host.bridge.declineUnlocks)).isEqualTo(Unit)
        assertThat(nothingIn(host.bridge.declineUnlocks)).isTrue()
        assertThat(nothingIn(host.bridge.settingsUnlocks)).isTrue()
        assertThat(nothingIn(host.bridge.aboutUnlocks)).isTrue()
        scenario.close()
    }

    // Whatever the key: the legacy Decline listener ignored it
    @Test
    fun `a logout shell sends a keyed unlock to the decline flow too`() {
        val scenario = launchRecreatableInHiltContainer { DeclineBridgeHostFragment() }
        val host = scenario.hostedFragment<DeclineBridgeHostFragment>()
        showDialog(host, action = AboutGatedAction.LOGOUT.key)

        enterSettingsPassword(PASSWORD)
        idle()

        assertThat(next(host.bridge.declineUnlocks)).isEqualTo(Unit)
        assertThat(nothingIn(host.bridge.aboutUnlocks)).isTrue()
        scenario.close()
    }

    // The Main shell's keyed registration drops the Decline dialog's unlock (no key): the Logout shell must use registerForDecline
    @Test
    fun `a keyed registration drops the decline dialog's unlock`() {
        val scenario = launchRecreatableInHiltContainer { BridgeHostFragment() }
        val host = scenario.hostedFragment<BridgeHostFragment>()
        showDialog(host, action = null)

        enterSettingsPassword(PASSWORD)
        idle()

        assertThat(nothingIn(host.bridge.declineUnlocks)).isTrue()
        assertThat(nothingIn(host.bridge.settingsUnlocks)).isTrue()
        assertThat(nothingIn(host.bridge.aboutUnlocks)).isTrue()
        scenario.close()
    }

    // BR-7 for the Logout shell
    @Test
    fun `a decline unlock in a dialog restored after rotation reaches the re-created logout shell's bridge`() {
        val scenario = launchRecreatableInHiltContainer { DeclineBridgeHostFragment() }
        showDialog(scenario.hostedFragment(), action = null)

        scenario.recreate()
        idle()
        val recreated = scenario.hostedFragment<DeclineBridgeHostFragment>()
        enterSettingsPassword(PASSWORD)
        idle()

        assertThat(next(recreated.bridge.declineUnlocks)).isEqualTo(Unit)
        scenario.close()
    }

    private fun showDialog(
        host: Fragment,
        action: String?,
    ) {
        SettingsPasswordDialogFragment
            .newInstance(passwordToMatch = PASSWORD, action = action)
            .show(host.childFragmentManager, SettingsPasswordDialogFragment.TAG)
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun <T> next(flow: Flow<T>): T = runBlocking { withTimeout(TIMEOUT_MS) { flow.first() } }

    private fun <T> next(
        flow: Flow<T>,
        count: Int,
    ): List<T> = runBlocking { withTimeout(TIMEOUT_MS) { flow.take(count).toList() } }

    // Deterministic: an unconfined collector drains whatever the buffered channel holds before its first suspension, then stops.
    private fun <T> nothingIn(flow: Flow<T>): Boolean = runBlocking {
        val received = mutableListOf<T>()
        launch(Dispatchers.Unconfined) { flow.collect { received += it } }.cancel()
        received.isEmpty()
    }

    private companion object {
        const val PASSWORD = "1234"
        const val TIMEOUT_MS = 1_000L
    }
}

/** A shell stand-in: registers its own bridge from `onViewCreated`, as `MainFragment` does with the flag on. */
internal class BridgeHostFragment : Fragment() {
    val bridge = PasswordUnlockBridge()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = FrameLayout(requireContext())

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        bridge.register(this)
    }
}

/** A Logout shell stand-in: registers its own bridge for Decline from `onViewCreated`, as `LogoutSyncFragment` does with the flag on. */
internal class DeclineBridgeHostFragment : Fragment() {
    val bridge = PasswordUnlockBridge()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = FrameLayout(requireContext())

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        bridge.registerForDecline(this)
    }
}
