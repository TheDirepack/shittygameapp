package com.thedirepack.shittygameapp.core

/** Everything needed after regenerating the same level and restoring its mutable state. */
data class GameSnapshot(
    val generatorId: String,
    val generatorVersion: Int,
    val seed: Long,
    val levelIndex: Int,
    val state: GameState,
)
