package com.thedirepack.shittygameapp.core

/**
 * One mode's play space expressed for the generic [BoundedActionSearch]: every legal
 * successor of a state with the [GameWitnessStep] that produced it.
 *
 * The mode owns legality and application (it wraps its own controller); the search
 * owns only traversal order and budget, so the same search proves solvability for any
 * mode without duplicating rules. Successors must be deterministic for a given state,
 * and each successor state must be the result of a *accepted* step on the controller.
 */
fun interface LevelSearchSpace<S : ModeState, A> {
    fun successors(state: S): List<Pair<GameWitnessStep<A>, S>>
}