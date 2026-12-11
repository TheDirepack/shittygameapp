package com.thedirepack.shittygameapp.modes.scenefix

import kotlin.math.abs

/**
 * Recognition is deliberately simple: a region "covers" a fix when the fraction of
 * the fix's target cells that lie inside the region is at least the fix tolerance.
 * No semantic understanding of the picture is involved.
 *
 * Comparisons use an absolute epsilon so that exact ratios of small integer counts
 * (for example 3/5 vs a 0.6 tolerance) behave deterministically.
 */
object SceneFixRecognition {
    const val EPSILON = 1e-9

    /** Fraction of [fix] target cells contained in [region], in [0.0, 1.0]. */
    fun coverage(region: SceneRegion, fix: FixSpec): Double =
        region.cells.count { it in fix.cells }.toDouble() / fix.cells.size

    fun meetsTolerance(coverage: Double, tolerance: Double): Boolean =
        coverage + EPSILON >= tolerance

    /**
     * The best unsatisfied fix that [toolId] applied to [region] completes, or null.
     *
     * Candidates must reference [toolId], not yet be completed, and meet their
     * tolerance. The winner is the highest coverage; ties break by the lower fix id,
     * which keeps resolution order stable and documented.
     */
    fun bestMatch(
        state: SceneFixState,
        toolId: String,
        region: SceneRegion,
    ): Pair<FixSpec, Double>? =
        state.fixes
            .asSequence()
            .filter { it.toolId == toolId && it.id !in state.completedFixIds }
            .map { fix -> fix to coverage(region, fix) }
            .filter { (fix, cov) -> meetsTolerance(cov, fix.tolerance) }
            .sortedWith(compareByDescending<Pair<FixSpec, Double>> { it.second }.thenBy { it.first.id })
            .firstOrNull()

    /** True when [coverage] is within [EPSILON] of [tolerance] from below: the exact boundary case. */
    fun isAtBoundary(coverage: Double, tolerance: Double): Boolean =
        abs(coverage - tolerance) <= EPSILON
}
