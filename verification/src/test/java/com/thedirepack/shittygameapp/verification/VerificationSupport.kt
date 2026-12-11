package com.thedirepack.shittygameapp.verification

import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GameState
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.core.SourceContainer
import com.thedirepack.shittygameapp.core.WitnessStep

/** Builds a hand-crafted, legal LevelSpec for black-box mechanics tests. */
fun handSpec(
    width: Int,
    height: Int,
    pixels: List<ColorId?>,
    sources: List<SourceContainer>,
    maxActiveSlots: Int = 2,
): LevelSpec {
    val grid = PixelGrid(width, height, pixels)
    val state = GameState(
        target = grid,
        queuedSources = sources,
        activeJobs = emptyList(),
        maxActiveSlots = maxActiveSlots,
    )
    return LevelSpec(
        seed = 42L,
        levelIndex = 0,
        generatorId = "verification-hand",
        generatorVersion = 1,
        fullArt = grid,
        initialState = state,
        witness = emptyList(),
    )
}

fun gridOf(width: Int, height: Int, vararg rows: String): List<ColorId?> {
    require(rows.size == height)
    val pixels = ArrayList<ColorId?>(width * height)
    for (row in rows) {
        require(row.length == width) { "row '$row' does not match width $width" }
        for (ch in row) {
            pixels += if (ch == '.') null else ColorId(ch.digitToInt())
        }
    }
    return pixels
}

fun source(id: String, color: Int, quota: Int) =
    SourceContainer(id, ColorId(color), quota)

/** Per-color mass of the remaining target. */
fun remainingMass(state: GameState): Map<Int, Int> =
    state.target.pixels.filterNotNull().groupingBy { it.value }.eachCount()

/** Per-color quota still outstanding across queued sources and active jobs. */
fun outstandingQuota(state: GameState): Map<Int, Int> {
    val totals = mutableMapOf<Int, Int>()
    for (s in state.queuedSources) totals.merge(s.color.value, s.quota, Int::plus)
    for (j in state.activeJobs) totals.merge(j.color.value, j.remainingQuota, Int::plus)
    return totals
}

/** Per-color initial mass of a spec's full art. */
fun initialMass(spec: LevelSpec): Map<Int, Int> =
    spec.fullArt.pixels.filterNotNull().groupingBy { it.value }.eachCount()

/**
 * Asserts the no-hidden-mass/quota-mismatch invariant. Every removal decrements both
 * the remaining target mass and the outstanding quota by exactly one, so per color:
 * remaining == outstanding <= initial mass. Both start equal to the initial mass and
 * drain together.
 */
fun assertMassInvariant(spec: LevelSpec, state: GameState) {
    val initial = initialMass(spec)
    val remaining = remainingMass(state)
    val outstanding = outstandingQuota(state)
    for ((color, mass) in initial) {
        val r = remaining[color] ?: 0
        val o = outstanding[color] ?: 0
        check(r == o) {
            "color $color: remaining=$r != outstanding=$o (initial=$mass)"
        }
        check(r <= mass) { "color $color: remaining=$r exceeds initial mass $mass" }
    }
    // No quota may remain for colors that never existed in the art, and no target
    // pixels may exist for colors without outstanding quota accounting for them.
    for ((color, quota) in outstanding) {
        check(color in initial) { "outstanding quota $quota for unknown color $color" }
    }
    for ((color, count) in remaining) {
        check(color in initial) { "remaining pixels $count for unknown color $color" }
    }
}

/**
 * Replays a spec's witness through the public controller API. Returns the game
 * for post-assertions. Throws AssertionError on any contract violation.
 */
fun replayWitness(spec: LevelSpec): AntArtGame {
    val game = AntArtGame(spec)
    for ((index, step) in spec.witness.withIndex()) {
        when (step) {
            is WitnessStep.Dispatch -> {
                val result = game.dispatch(step.sourceId)
                check(result.accepted) {
                    "witness dispatch #$index of '${step.sourceId}' rejected: ${result.rejectionReason}"
                }
            }
            WitnessStep.Work -> game.step()
        }
        assertMassInvariant(spec, game.state)
    }
    return game
}
