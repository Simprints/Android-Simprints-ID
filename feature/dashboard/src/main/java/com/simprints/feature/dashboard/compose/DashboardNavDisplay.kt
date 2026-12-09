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
 * The Navigation 3 display of the dashboard (handoff section 7.2; docs/migration/compose-ui.md §2), used by `DashboardNavHost` inside
 * the `DashboardFragment` shell.
 *
 * - [backStack] comes from `rememberNavBackStack(<start key>)` in the host, so it is saved with the shell's view state and
 *   survives XML round trips (the shell's view is destroyed and re-created while the Fragment stays on the back stack),
 *   configuration changes and process death (section 7.6, BR-5).
 * - Each entry keeps its saveable state and gets its own ViewModel store (`hiltViewModel()` inside an entry, BR-6); both are
 *   cleared only when the entry is popped, not when the shell's view is destroyed.
 * - Back pops the top entry. With only one entry nothing is popped and back is not handled here, so it falls through to the
 *   Navigation default (section 7.5): the shell is the start destination, so the Activity finishes; no `BackHandler` is added.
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

/*
 * [block] wrapped so that it runs only while [key] is the top entry, with the same arguments. An entry applies them to the shell
 * actions it receives, so each guarded action reads `onTop(key, actions.onX)`.
 */

internal fun NavBackStack<NavKey>.onTop(
    key: NavKey,
    block: () -> Unit,
): () -> Unit = { ifOnTop(key, block) }

internal fun <A> NavBackStack<NavKey>.onTop(
    key: NavKey,
    block: (A) -> Unit,
): (A) -> Unit = { a -> ifOnTop(key) { block(a) } }

internal fun <A, B> NavBackStack<NavKey>.onTop(
    key: NavKey,
    block: (A, B) -> Unit,
): (A, B) -> Unit = { a, b -> ifOnTop(key) { block(a, b) } }

/** A click that pushes [to] only while [from] is the top entry. */
internal fun NavBackStack<NavKey>.push(
    from: NavKey,
    to: NavKey,
): () -> Unit = { ifOnTop(from) { add(to) } }

/** A click that pops [key] only while it is the top entry. */
internal fun NavBackStack<NavKey>.pop(key: NavKey): () -> Unit = { ifOnTop(key) { removeLastOrNull() } }

/**
 * Replaces the whole back stack with [key], as the legacy actions with `popUpTo` the dashboard graph (inclusive). [key] is added
 * before the old entries are removed, so the back stack is never empty.
 */
internal fun NavBackStack<NavKey>.replaceAllWith(key: NavKey) {
    add(key)
    while (size > 1) removeAt(0)
}
