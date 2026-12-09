package com.simprints.feature.dashboard.compose

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

/**
 * Runs [block] only while [key] is the top entry. The top entry is read each time this runs, not when a wrapping lambda is built.
 *
 * Entry clicks and guarded shell actions go through it, so a second tap on a leaving screen during the transition does nothing: no
 * duplicate entry, no extra pop, no navigation to an XML graph. It also keeps a leaving screen from opening a password dialog,
 * whose unlock would stay buffered and be acted on by the next visit.
 */
private inline fun NavBackStack<NavKey>.ifOnTop(
    key: NavKey,
    block: () -> Unit,
) {
    if (lastOrNull() == key) block()
}

/**
 * [block] wrapped so that it runs only while [key] is the top entry ([ifOnTop]). Entries apply it to the shell actions they
 * receive: `onTop(key, actions.onX)`.
 */
internal fun NavBackStack<NavKey>.onTop(
    key: NavKey,
    block: () -> Unit,
): () -> Unit = { ifOnTop(key, block) }

/** [onTop] for a one-argument action. */
internal fun <A> NavBackStack<NavKey>.onTop(
    key: NavKey,
    block: (A) -> Unit,
): (A) -> Unit = { a -> ifOnTop(key) { block(a) } }

/** [onTop] for a two-argument action. */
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

/** Replaces the whole back stack with [key]. [key] is added before the old entries are removed, so the back stack is never empty. */
internal fun NavBackStack<NavKey>.replaceAllWith(key: NavKey) {
    add(key)
    while (size > 1) removeAt(0)
}
