package com.thedirepack.shittygameapp.wfc

import com.thedirepack.shittygameapp.core.PixelGrid
import kotlin.random.Random

/**
 * Seeded, bounded wave-function-collapse solver.
 *
 * Selection is deterministic: the lowest-entropy uncollapsed cell wins (ties by
 * row-major index), and the candidate tile order comes from a weighted draw driven
 * by the config's seed. Propagation enforces both sides of every orthogonal
 * adjacency pair. When propagation empties a cell's possibility set the current
 * branch is abandoned and the search backtracks to the last decision point. The
 * whole run is bounded by [maxSteps] work units (one per collapse decision and per
 * actual narrowing of a cell); on exhaustion it returns [WfcResult.Contradiction]
 * instead of looping or returning a partial grid.
 */
class BoundedWaveFunctionCollapse(private val maxSteps: Int = 10_000) : WaveFunctionCollapse {

    override fun generate(config: WfcConfig): WfcResult {
        if (maxSteps <= 0) {
            return WfcResult.Contradiction("work budget exhausted before any work could be performed (maxSteps=$maxSteps)")
        }
        val wave = WfcWave(config.width, config.height, config.tiles.size)
        val propagator = WfcPropagator(config)
        val selector = WfcSelector(config.tiles)
        val budget = WfcBudget(maxSteps)
        val rng = Random(config.seed)
        return try {
            // Full domains can still clash (every tile may forbid the same neighbor), so
            // arc consistency must hold before the first decision, not only after it.
            if (!propagator.propagate(wave, (0 until wave.cellCount).toList(), budget)) {
                return WfcResult.Contradiction("no assignment satisfies the adjacency rules")
            }
            if (search(wave, propagator, selector, budget, rng)) {
                success(config, wave)
            } else {
                WfcResult.Contradiction("no assignment satisfies the adjacency rules")
            }
        } catch (ignored: BudgetExhaustedException) {
            WfcResult.Contradiction("work budget exhausted after $maxSteps steps")
        }
    }

    private fun search(
        wave: WfcWave,
        propagator: WfcPropagator,
        selector: WfcSelector,
        budget: WfcBudget,
        rng: Random,
    ): Boolean {
        if (wave.allCollapsed()) return true
        val cell = selector.selectCell(wave)
        if (cell < 0) return true
        budget.consume()
        val candidates = selector.orderedCandidates(wave.possibilities(cell), rng)
        if (candidates.isEmpty()) return false
        val snapshot = wave.snapshot()
        for (candidate in candidates) {
            wave.restore(snapshot)
            wave.collapseTo(cell, candidate)
            if (propagator.propagate(wave, listOf(cell), budget)) {
                if (search(wave, propagator, selector, budget, rng)) return true
            }
        }
        wave.restore(snapshot)
        return false
    }

    private fun success(config: WfcConfig, wave: WfcWave): WfcResult.Success {
        val pixels = (0 until wave.cellCount).map { cell ->
            config.tiles[wave.collapsedTile(cell)].color
        }
        return WfcResult.Success(PixelGrid(config.width, config.height, pixels))
    }
}
