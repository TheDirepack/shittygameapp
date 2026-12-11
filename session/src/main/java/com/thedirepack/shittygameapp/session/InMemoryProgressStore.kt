package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameProgress
import com.thedirepack.shittygameapp.core.ProgressStore

class InMemoryProgressStore : ProgressStore {
    private val progressByGame = mutableMapOf<String, GameProgress>()

    override fun load(gameId: String): GameProgress =
        progressByGame[gameId] ?: GameProgress(gameId)

    override fun recordCompletion(progress: GameProgress, completionId: String): GameProgress {
        require(completionId.isNotBlank())
        if (completionId in progress.completedArtIds) return progress
        val updated = progress.copy(
            levelCursor = progress.levelCursor + 1,
            completedArtIds = progress.completedArtIds + completionId,
        )
        progressByGame[progress.gameId] = updated
        return updated
    }
}
