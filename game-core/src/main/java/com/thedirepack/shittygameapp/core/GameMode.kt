package com.thedirepack.shittygameapp.core

interface GameMode<S : ModeState, A, R> {
    val id: String
    val rulesVersion: Int

    fun create(level: GameLevel<S, A>, restoredState: S? = null): GameController<S, A, R>
}
