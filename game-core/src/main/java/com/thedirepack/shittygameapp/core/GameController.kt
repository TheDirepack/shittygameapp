package com.thedirepack.shittygameapp.core

interface GameController<S : ModeState, A, R> {
    val level: GameLevel<S, A>
    val state: S

    fun dispatch(action: A): GameActionResult<S>

    fun step(): GameStepResult<S, R>
}
