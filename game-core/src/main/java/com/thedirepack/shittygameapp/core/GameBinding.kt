package com.thedirepack.shittygameapp.core

data class GameBinding<S : ModeState, A, R>(
    val mode: GameMode<S, A, R>,
    val generator: ModeLevelGenerator<S, A>,
    val stateCodec: ModeStateCodec<S>? = null,
)
