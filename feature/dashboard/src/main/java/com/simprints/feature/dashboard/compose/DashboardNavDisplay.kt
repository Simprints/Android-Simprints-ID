package com.simprints.feature.dashboard.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay

/**
 * The Navigation 3 display of a dashboard Fragment shell (handoff section 7.2; docs/migration/compose-ui.md §2), shared by the
 * Main host (`MainNavHost`) and, from PR-5, the Logout host, so both have the same back stack handling and entry state.
 *
 * - [backStack] comes from `rememberNavBackStack(<start key>)` in the host, so it is saved with the shell's view state and
 *   survives XML round trips (the shell's view is destroyed and re-created while the Fragment stays on the back stack),
 *   configuration changes and process death (section 7.6, BR-5).
 * - Each entry keeps its saveable state and gets its own ViewModel store (`hiltViewModel()` inside an entry, BR-6); both are
 *   cleared only when the entry is popped, not when the shell's view is destroyed.
 * - Back pops the top entry. With only the start entry nothing is popped and back is not handled here, so it falls through to
 *   the Fragment's existing behaviour (section 7.5); no `BackHandler` is added.
 */
@Composable
internal fun DashboardNavDisplay(
    backStack: NavBackStack<NavKey>,
    modifier: Modifier = Modifier,
    entries: EntryProviderScope<NavKey>.() -> Unit,
) {
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider(builder = entries),
    )
}

/*
 * Back stack guards of the dashboard hosts: a click acts only while its own entry is on top, as the legacy `navigateSafely` only
 * navigates from the current destination, so a second tap on a leaving screen during the transition does nothing. The top entry is
 * read each time the click fires, not when the lambda is built.
 */

/** Runs [block] only while [key] is the top entry. */
internal inline fun NavBackStack<NavKey>.ifOnTop(
    key: NavKey,
    block: () -> Unit,
) {
    if (lastOrNull() == key) block()
}

/** A click that runs [block] only while [key] is the top entry. */
internal fun NavBackStack<NavKey>.onTop(
    key: NavKey,
    block: () -> Unit,
): () -> Unit = { ifOnTop(key, block) }

/** A click that pushes [to] only while [from] is the top entry. */
internal fun NavBackStack<NavKey>.push(
    from: NavKey,
    to: NavKey,
): () -> Unit = onTop(from) { add(to) }

/** A click that pops [key] only while it is the top entry. */
internal fun NavBackStack<NavKey>.pop(key: NavKey): () -> Unit = onTop(key) { removeLastOrNull() }
