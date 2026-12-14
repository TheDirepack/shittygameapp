package com.thedirepack.shittygameapp.core

/**
 * Advances every active job by one unit of work. Jobs are visited in stable job-list
 * order. For each job, the first workable matching pixel is removed and the job's
 * quota is decremented; a job whose quota reaches zero is removed immediately.
 * Workability is recomputed from the current grid after every removal, so two jobs in
 * one step can never consume the same pixel. A step with no eligible work returns an
 * equal [GameState] (only the outcome may change) and no removals.
 *
 * [physicsMode] selects the workability rule (see [AntArtPhysicsMode]):
 * CLASSIC_TOP_DOWN keeps the original row-major exposure scan;
 * PERIMETER_BOTTOM_UP scans bottom-up over perimeter-reachable pixels. In
 * PERIMETER_BOTTOM_UP, when [runtimePhysics] is given and the step removed at least
 * one pixel, the resulting grid is settled through it (per-color mass is conserved)
 * before the outcome is evaluated.
 */
internal object StepResolver {
    fun resolve(
        state: GameState,
        physicsMode: AntArtPhysicsMode = AntArtPhysicsMode.CLASSIC_TOP_DOWN,
        runtimePhysics: GridPhysics? = null,
    ): StepResult {
        val width = state.target.width
        val height = state.target.height
        val perimeterMode = physicsMode == AntArtPhysicsMode.PERIMETER_BOTTOM_UP
        val pixels = state.target.pixels.toMutableList()
        val removals = mutableListOf<CellRemoval>()
        val survivingJobs = mutableListOf<ActiveJob>()

        state.activeJobs.forEachIndexed { slotIndex, job ->
            val currentGrid = PixelGrid(width, height, pixels.toList())
            val slotCol = (slotIndex + 0.5) * width / state.maxActiveSlots.coerceAtLeast(1).toDouble()
            val target =
                if (perimeterMode) TargetExposure.nearestPerimeterReachable(
                    grid = currentGrid,
                    color = job.color,
                    originRow = height.toDouble(),
                    originCol = slotCol,
                )
                else TargetExposure.firstExposed(currentGrid, job.color)
            if (target == null) {
                survivingJobs += job
                return@forEachIndexed
            }
            pixels[target.row * width + target.column] = null
            removals += CellRemoval(target, job.color, job.sourceId)
            val remainingQuota = job.remainingQuota - 1
            if (remainingQuota > 0) {
                survivingJobs += job.copy(remainingQuota = remainingQuota)
            }
            // Quota exhausted: the job is complete and removed immediately.
        }

        val unsettled = PixelGrid(width, height, pixels.toList())
        val targetGrid =
            if (perimeterMode && runtimePhysics != null && removals.isNotEmpty()) runtimePhysics.settle(unsettled)
            else unsettled
        val updated = GameState(targetGrid, state.queuedSources, survivingJobs, state.maxActiveSlots)
        val outcome = OutcomeEvaluator.evaluate(updated, physicsMode)
        return StepResult(updated.copy(outcome = outcome), removals)
    }
}
