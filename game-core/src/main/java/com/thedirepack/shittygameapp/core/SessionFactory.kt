package com.thedirepack.shittygameapp.core

interface SessionFactory {
    fun <S : ModeState, A, R> create(
        binding: GameBinding<S, A, R>,
        levelIndex: Int,
        seed: Long? = null,
        restoredSnapshot: ModeSnapshot<S>? = null,
    ): ModeSession<S, A, R>
}
