package com.thedirepack.shittygameapp.core

data class LevelSpec(
    val seed: Long,
    val levelIndex: Int,
    val generatorId: String,
    val generatorVersion: Int,
    val fullArt: PixelGrid,
    val initialState: GameState,
    val witness: List<WitnessStep>,
) {
    init {
        require(levelIndex >= 0)
        require(generatorId.isNotBlank())
        require(generatorVersion > 0)
        require(initialState.target == fullArt)
        require(initialState.outcome == Outcome.RUNNING)
    }
}
