package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import kotlin.random.Random

/**
 * Seeded generator for pixel_blaster. Deterministic by (id, version, seed, levelIndex);
 * identical inputs always produce an identical level.
 *
 * The target is a seeded scatter of colored pixels on a 8x8 board (color count grows
 * from 3 to 4 with levelIndex parity). Per-color mass is split into blasters with
 * 3..6 ammo each (tails smaller), and blasters are dealt round-robin across colors so
 * the queue stays mixed. Per-color ammo always equals per-pixel mass, so an honest
 * player can clear the board.
 *
 * The witness is not asserted, it is verified: each attempt plays the candidate level
 * through the real controller. Attempts that reach a legal win keep their witness;
 * otherwise the generator retries with a derived seed (bounded attempts, still fully
 * deterministic). Mass conservation makes wins the overwhelmingly common outcome.
 */
class PixelBlasterGenerator : ModeLevelGenerator<PixelBlasterState, PixelBlasterAction> {
    override val id: String = "pixel_blaster"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<PixelBlasterState, PixelBlasterAction> {
        val master = Random(seed)
        repeat(MAX_ATTEMPTS) {
            val attemptSeed = master.nextLong()
            val initial = buildInitialState(attemptSeed, levelIndex) ?: return@repeat
            val witness = PixelBlasterWitness.simulate(
                initialState = initial,
                gameId = GAME_ID,
                generatorId = id,
                generatorVersion = version,
                seed = seed,
                levelIndex = levelIndex,
            ) ?: return@repeat
            return GameLevel(
                gameId = GAME_ID,
                rulesVersion = 1,
                generatorId = id,
                generatorVersion = version,
                seed = seed,
                levelIndex = levelIndex,
                initialState = initial,
                witness = witness,
            )
        }
        error("pixel_blaster generator failed to build a winnable level for seed=$seed levelIndex=$levelIndex after $MAX_ATTEMPTS attempts")
    }

    private fun buildInitialState(attemptSeed: Long, levelIndex: Int): PixelBlasterState? {
        val rng = Random(attemptSeed)
        val width = BOARD_SIZE
        val height = BOARD_SIZE
        val colorCount = 3 + (levelIndex % 2)
        val pixels = List(width * height) {
            if (rng.nextDouble() < FILL_FRACTION) ColorId(1 + rng.nextInt(colorCount)) else null
        }
        if (pixels.all { it == null }) return null

        val massByColor = sortedMapOf<Int, Int>()
        for (pixel in pixels) {
            if (pixel != null) massByColor[pixel.value] = (massByColor[pixel.value] ?: 0) + 1
        }

        // Chunk each color's mass into blasters with 3..6 ammo (tails keep their remainder).
        val chunksByColor = massByColor.mapValues { (_, mass) ->
            val chunks = mutableListOf<Int>()
            var remaining = mass
            while (remaining > 0) {
                val take = minOf(remaining, 3 + rng.nextInt(MAX_AMMO - 2))
                chunks += take
                remaining -= take
            }
            chunks
        }

        // Deal blasters round-robin across colors so the queue is mixed rather than color-blocked.
        val dealt = mutableListOf<Pair<Int, Int>>()
        val indices = chunksByColor.mapValues { 0 }.toMutableMap()
        while (true) {
            var dealtOne = false
            for ((color, chunks) in chunksByColor) {
                val i = indices.getValue(color)
                if (i < chunks.size) {
                    dealt += color to chunks[i]
                    indices[color] = i + 1
                    dealtOne = true
                }
            }
            if (!dealtOne) break
        }

        val blasters = dealt.mapIndexed { index, (color, ammo) ->
            Blaster(id = "blaster-%03d".format(index + 1), color = ColorId(color), ammo = ammo)
        }

        return PixelBlasterState(
            target = PixelGrid(width, height, pixels),
            queuedBlasters = blasters,
            belt = List(width) { null },
            outcome = Outcome.RUNNING,
        )
    }

    private companion object {
        const val GAME_ID = "pixel_blaster"
        const val BOARD_SIZE = 8
        const val FILL_FRACTION = 0.55
        const val MAX_AMMO = 6
        const val MAX_ATTEMPTS = 64
    }
}
