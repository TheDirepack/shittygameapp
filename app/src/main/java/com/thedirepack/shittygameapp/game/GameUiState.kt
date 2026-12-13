package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.ActiveJob
import com.thedirepack.shittygameapp.core.CellRemoval
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.core.SourceContainer

data class StrategyOption(val id: String, val label: String)

data class GameUiState(
    val generatorId: String,
    val levelIndex: Int,
    val target: PixelGrid?,
    val queuedSources: List<SourceContainer>,
    val activeJobs: List<ActiveJob>,
    val maxActiveSlots: Int,
    val outcome: Outcome,
    val autoStep: Boolean,
    val strategies: List<StrategyOption>,
    val artName: String? = null,
    val recentRemovals: List<CellRemoval> = emptyList(),
    val removalNonce: Long = 0L,
) {
    val remainingPixels: Int
        get() = target?.pixels?.count { it != null } ?: 0
}
