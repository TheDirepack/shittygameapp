package com.thedirepack.shittygameapp.core

/**
 * Advances every active job by one unit of work. Jobs are visited in stable job-list
 * order. For each job, the first exposed matching pixel in row-major order is removed
 * and the job's quota is decremented; a job whose quota reaches zero is removed
 * immediately. Exposure is recomputed from the current grid after every removal, so
 * two jobs in one step can never consume the same pixel. A step with no eligible
 * work returns an equal [GameState] (only the outcome may change) and no removals.
 */
internal object StepResolver {
    fun resolve(state: GameState): StepResult {
        val width = state.target.width
        val height = state.target.height
        val pixels = state.target.pixels.toMutableList()
        val removals = mutableListOf<CellRemoval>()
        val survivingJobs = mutableListOf<ActiveJob>()

        for (job in state.activeJobs) {
            val currentGrid = PixelGrid(width, height, pixels.toList())
            val target = TargetExposure.firstExposed(currentGrid, job.color)
            if (target == null) {
                survivingJobs += job
                continue
            }
            pixels[target.row * width + target.column] = null
            removals += CellRemoval(target, job.color, job.sourceId)
            val remainingQuota = job.remainingQuota - 1
            if (remainingQuota > 0) {
                survivingJobs += job.copy(remainingQuota = remainingQuota)
            }
            // Quota exhausted: the job is complete and removed immediately.
        }

        val targetGrid = PixelGrid(width, height, pixels.toList())
        val updated = GameState(targetGrid, state.queuedSources, survivingJobs, state.maxActiveSlots)
        val outcome = OutcomeEvaluator.evaluate(updated)
        return StepResult(updated.copy(outcome = outcome), removals)
    }
}
