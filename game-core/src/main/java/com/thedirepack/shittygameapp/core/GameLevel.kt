package com.thedirepack.shittygameapp.core

data class GameLevel<S : ModeState, A>(
    val gameId: String,
    val rulesVersion: Int,
    val generatorId: String,
    val generatorVersion: Int,
    val seed: Long,
    val levelIndex: Int,
    val initialState: S,
    val witness: List<GameWitnessStep<A>>,
) {
    init {
        require(gameId.isNotBlank())
        require(rulesVersion > 0 && generatorVersion > 0)
        require(generatorId.isNotBlank())
        require(levelIndex >= 0)
        require(initialState.outcome == Outcome.RUNNING)
    }
}
