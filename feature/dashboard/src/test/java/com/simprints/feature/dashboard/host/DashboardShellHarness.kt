package com.simprints.feature.dashboard.host

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.ViewGroup
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.navigation.Navigation
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.compose.installViewTreeOwnersOnNewActivities
import com.simprints.feature.dashboard.logout.sync.LogoutSyncTags
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineTags
import com.simprints.feature.dashboard.main.MainTags
import com.simprints.feature.dashboard.settings.SettingsTags
import com.simprints.feature.dashboard.settings.about.AboutTags
import com.simprints.feature.dashboard.settings.about.AboutUiEffect
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoTags
import com.simprints.testtools.hilt.HiltTestActivity
import com.simprints.testtools.hilt.testNavController
import kotlinx.coroutines.channels.Channel
import org.robolectric.Shadows.shadowOf
import com.google.android.material.R as MR

/**
 * Hosts the [DashboardFragment] shell (Compose UI flag on) for its wiring tests, as `graph_dashboard_compose.xml` does: the shell is
 * the start destination of a [TestNavHostController], so the XML navigation it performs (the other modules' graphs) is recorded
 * there, while the dashboard screens are Navigation 3 entries inside its view.
 *
 * Unlike `launchFragmentInHiltContainer` it keeps the [ActivityScenario], so a test can pause or stop the activity with the view
 * kept, re-create the view (an XML round trip), or re-create the activity (a configuration change). The nav controller is set on
 * every view of every shell instance, including the one restored after `recreate()`, before its `onViewCreated` runs (the shell
 * registers its result listeners there).
 *
 * Create in `@Before` (after the flag assumption and Hilt injection) and [close] in `@After`.
 */
internal class DashboardShellHarness(
    private val composeTestRule: ComposeTestRule,
) : AutoCloseable {
    val context: Context = ApplicationProvider.getApplicationContext()
    val navController: TestNavHostController = testNavController(R.navigation.graph_dashboard_compose)

    private val application = context as Application
    private val closeables = mutableListOf<AutoCloseable>()
    private var scenario: ActivityScenario<HiltTestActivity>? = null

    /** The activity hosting the shell; updated when it is re-created. */
    lateinit var activity: FragmentActivity
        private set

    val fragment: DashboardFragment
        get() = activity.supportFragmentManager.findFragmentByTag(SHELL_TAG) as DashboardFragment

    init {
        // The sync panels show indeterminate spinners while their counters are blank (see disableAnimations)
        context.disableAnimations()
        closeables += application.installViewTreeOwnersOnNewActivities()
        closeables += application.setNavControllerOnShells(navController)
    }

    /**
     * Launches the shell with [args] in a resumed activity. [shellState] caps the shell's lifecycle (for example STARTED, to see
     * what it shows before its first resume); Compose test rules only see roots of resumed activities, which the activity is.
     */
    fun launch(
        args: DashboardFragmentArgs = DashboardFragmentArgs(),
        shellState: Lifecycle.State = Lifecycle.State.RESUMED,
    ) {
        val intent = Intent
            .makeMainActivity(ComponentName(context, HiltTestActivity::class.java))
            .putExtra(
                "androidx.fragment.app.testing.FragmentScenario.EmptyFragmentActivity.THEME_EXTRAS_BUNDLE_KEY",
                MR.style.Theme_MaterialComponents,
            )
        scenario = ActivityScenario.launch<HiltTestActivity>(intent).onActivity { hostActivity ->
            val shell = DashboardFragment().apply { arguments = args.toBundle() }
            hostActivity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, shell, SHELL_TAG)
                .setMaxLifecycle(shell, shellState)
                .commitNow()
            activity = hostActivity
        }
        idle()
    }

    /** Moves the activity (and with it the shell) to [state], keeping the view unless it is destroyed. */
    fun moveActivityTo(state: Lifecycle.State) {
        checkNotNull(scenario).moveToState(state)
        idle()
    }

    /** Caps the shell's own lifecycle at [state]; the activity stays resumed. */
    fun moveShellTo(state: Lifecycle.State) {
        val shell = fragment
        shell.parentFragmentManager.commitNow { setMaxLifecycle(shell, state) }
        idle()
    }

    /**
     * Destroys and re-creates the shell's view while the Fragment (with its ViewModels and saved view state) stays, as when an XML
     * destination of another module is opened on top of it and closed again.
     */
    fun recreateView() {
        val shell = fragment
        shell.parentFragmentManager.commitNow { detach(shell) }
        idle()
        shell.parentFragmentManager.commitNow { attach(shell) }
        idle()
    }

    /** Re-creates the activity with saved state, as a configuration change: a new shell instance restored by tag. */
    fun recreateActivity() {
        val activityScenario = checkNotNull(scenario)
        activityScenario.recreate()
        activityScenario.onActivity { activity = it }
        idle()
    }

    /**
     * The test tags in the shell's composition, read from its semantics tree. Compose test rules only find roots whose lifecycle is
     * RESUMED, so this is how a test sees what the shell shows before its first resume (only the shell's own window, no dialog).
     */
    fun composedTestTags(): Set<String> {
        val root = (fragment.requireView() as ViewGroup).getChildAt(0) as ViewRootForTest
        val tags = mutableSetOf<String>()
        fun collect(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.TestTag)?.let(tags::add)
            node.children.forEach(::collect)
        }
        collect(root.semanticsOwner.unmergedRootSemanticsNode)
        return tags
    }

    fun assertXmlDestinationIsShell() {
        assertThat(navController.currentDestination?.id).isEqualTo(R.id.dashboardFragment)
    }

    // Navigation 3 entries, reached through the UI as in the app (signed in: Base → Main)

    fun openMenu() {
        composeTestRule.onNodeWithTag(MainTags.MENU_BUTTON).performClick()
        idle()
    }

    fun openSettings() {
        openMenu()
        composeTestRule.onNodeWithTag(MainTags.SETTINGS_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(SettingsTags.TOOLBAR).assertIsDisplayed()
    }

    fun openAbout() {
        openSettings()
        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performScrollTo().performClick()
        idle()
        composeTestRule.onNodeWithTag(AboutTags.TOOLBAR).assertIsDisplayed()
    }

    /** Main's sync card details link: the standalone sync info entry. */
    fun openSyncInfoFromMain() {
        composeTestRule.onNodeWithTag(SyncInfoTags.DETAILS_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
    }

    fun openSyncInfoFromSettings() {
        openSettings()
        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
    }

    /** About's logout (confirmed and, when needed, unlocked) is the ViewModel's `NavigateToLogoutSync` effect. */
    fun openLogoutSync(aboutEffects: Channel<AboutUiEffect>) {
        openAbout()
        aboutEffects.trySend(AboutUiEffect.NavigateToLogoutSync)
        idle()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
    }

    fun openDecline() {
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).performClick()
        idle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
    }

    // The v2 Compose test rule runs Dispatchers.Main on its test scheduler (effect collection, recomposition), so settle through
    // the rule as well as the main looper.
    fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    override fun close() {
        scenario?.close()
        scenario = null
        closeables.asReversed().forEach { it.close() }
        closeables.clear()
    }

    companion object {
        const val SHELL_TAG = "dashboard_shell"
    }
}

/**
 * Sets [navController] on the view of every [DashboardFragment] attached to a `HiltTestActivity` created until the handle is closed,
 * as soon as the view exists (before `onViewCreated`), including a shell restored when its activity is re-created.
 */
private fun Application.setNavControllerOnShells(navController: TestNavHostController): AutoCloseable {
    val fragmentCallbacks = object : FragmentManager.FragmentLifecycleCallbacks() {
        override fun onFragmentAttached(
            fm: FragmentManager,
            f: Fragment,
            context: Context,
        ) {
            if (f !is DashboardFragment) return
            f.viewLifecycleOwnerLiveData.observeForever { owner ->
                if (owner != null) Navigation.setViewNavController(f.requireView(), navController)
            }
        }
    }
    val activityCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) {
            if (activity is HiltTestActivity) {
                activity.supportFragmentManager.registerFragmentLifecycleCallbacks(fragmentCallbacks, false)
            }
        }

        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityResumed(activity: Activity) = Unit

        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(
            activity: Activity,
            outState: Bundle,
        ) = Unit

        override fun onActivityDestroyed(activity: Activity) = Unit
    }
    registerActivityLifecycleCallbacks(activityCallbacks)
    return AutoCloseable { unregisterActivityLifecycleCallbacks(activityCallbacks) }
}
