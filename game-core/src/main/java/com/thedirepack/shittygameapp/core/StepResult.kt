package com.thedirepack.shittygameapp.core

data class StepResult(
    val state: GameState,
    val removals: List<CellRemoval>,
)
