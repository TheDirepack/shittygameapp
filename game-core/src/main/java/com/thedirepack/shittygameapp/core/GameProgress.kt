package com.thedirepack.shittygameapp.core

data class GameProgress(
    val gameId: String,
    val levelCursor: Int = 0,
    val bestScores: Map<String, Long> = emptyMap(),
    val completedArtIds: Set<String> = emptySet(),
) {
    init {
        require(gameId.isNotBlank())
        require(levelCursor >= 0)
    }
}
