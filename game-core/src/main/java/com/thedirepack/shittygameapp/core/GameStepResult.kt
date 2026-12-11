package com.thedirepack.shittygameapp.core

data class GameStepResult<S : ModeState, R>(
    val state: S,
    val changes: List<R>,
)
