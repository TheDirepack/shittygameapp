package com.thedirepack.shittygameapp.core

interface ModeSession<S : ModeState, A, R> {
    val binding: GameBinding<S, A, R>
    val level: GameLevel<S, A>
    val controller: GameController<S, A, R>

    fun snapshot(): ModeSnapshot<S>
}
