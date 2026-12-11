package com.thedirepack.shittygameapp.core

/** A queued source and an active job can never own the same source simultaneously. */
data class GameState(
    val target: PixelGrid,
    val queuedSources: List<SourceContainer>,
    val activeJobs: List<ActiveJob>,
    val maxActiveSlots: Int,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(maxActiveSlots > 0)
        require(activeJobs.size <= maxActiveSlots)
        require(queuedSources.map { it.id }.distinct().size == queuedSources.size)
        require(activeJobs.map { it.sourceId }.distinct().size == activeJobs.size)
        require(queuedSources.none { source -> activeJobs.any { it.sourceId == source.id } })
    }
}
