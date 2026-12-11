package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.ActiveJob
import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.core.WitnessStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Shared assertions for generated levels and the witness replay through AntArtGame. */
internal object GenerationTestSupport {

    /** Replays the witness through the real controller and returns the final outcome. */
    fun replay(spec: LevelSpec): Outcome {
        val game = AntArtGame(spec)
        for (step in spec.witness) {
            when (step) {
                is WitnessStep.Dispatch -> {
                    val result = game.dispatch(step.sourceId)
                    assertTrue("dispatch ${step.sourceId} rejected: ${result.rejectionReason}", result.accepted)
                }
                WitnessStep.Work -> game.step()
            }
        }
        return game.state.outcome
    }

    fun assertLegalSpec(spec: LevelSpec, config: GenerationConfig, generatorId: String, generatorVersion: Int) {
        assertEquals(generatorId, spec.generatorId)
        assertEquals(generatorVersion, spec.generatorVersion)
        assertEquals(config.levelIndex, spec.levelIndex)
        assertEquals(config.activeSlots, spec.initialState.maxActiveSlots)
        assertEquals(emptyList<ActiveJob>(), spec.initialState.activeJobs)
        assertEquals(Outcome.RUNNING, spec.initialState.outcome)
        assertEquals(spec.fullArt, spec.initialState.target)

        for (pixel in spec.fullArt.pixels) {
            assertTrue("palette color ${pixel?.value}", pixel == null || pixel.value in 1..config.colorCount)
        }

        val sources = spec.initialState.queuedSources
        assertTrue("sources must exist", sources.isNotEmpty())
        assertEquals("source ids must be unique", sources.size, sources.map { it.id }.distinct().size)
        val artColors = spec.fullArt.pixels.filterNotNull().map { it.value }.toSet()
        assertEquals("source colors must cover the art", artColors, sources.map { it.color.value }.toSet())
        for (colorValue in artColors) {
            val color = ColorId(colorValue)
            val mass = spec.fullArt.count(color)
            val colorSources = sources.filter { it.color == color }
            assertEquals("quota sum for color $colorValue", mass, colorSources.sumOf { it.quota })
            for (source in colorSources) {
                assertTrue(
                    "quota ${source.quota} of ${source.id} exceeds maxQuota ${config.maxQuota}",
                    source.quota in 1..config.maxQuota,
                )
            }
        }

        assertEquals(
            "witness dispatches the queue front to back",
            sources.map { it.id },
            spec.witness.filterIsInstance<WitnessStep.Dispatch>().map { it.sourceId },
        )
        var sourceIndex = -1
        var workCount = 0
        for (step in spec.witness) {
            when (step) {
                is WitnessStep.Dispatch -> {
                    if (sourceIndex >= 0) {
                        assertEquals("work steps for ${sources[sourceIndex].id}", sources[sourceIndex].quota, workCount)
                    }
                    sourceIndex++
                    workCount = 0
                }
                WitnessStep.Work -> workCount++
            }
        }
        assertEquals("work steps for ${sources[sourceIndex].id}", sources[sourceIndex].quota, workCount)
        val totalMass = spec.fullArt.pixels.count { it != null }
        assertEquals("total work equals total mass", totalMass, spec.witness.count { it is WitnessStep.Work })
    }

    fun assertNontrivialArt(spec: LevelSpec) {
        val minimum = ScatterArt.minimumPixels(spec.fullArt.width, spec.fullArt.height)
        val pixels = spec.fullArt.pixels.count { it != null }
        assertTrue("only $pixels pixels, need at least $minimum", pixels >= minimum)
    }

    fun assertHorizontallySymmetric(art: PixelGrid) {
        for (row in 0 until art.height) {
            for (column in 0 until art.width) {
                assertEquals(
                    "row $row column $column",
                    art.get(GridPosition(row, art.width - 1 - column)),
                    art.get(GridPosition(row, column)),
                )
            }
        }
    }

    /** Cross-product of representative extreme and ordinary configurations. */
    fun forEachSweepConfig(action: (GenerationConfig) -> Unit) {
        for (width in intArrayOf(3, 9, 16)) {
            for (height in intArrayOf(3, 9, 16)) {
                for (colorCount in intArrayOf(2, 6)) {
                    for (maxQuota in intArrayOf(1, 8)) {
                        for (activeSlots in intArrayOf(1, 8)) {
                            for (levelIndex in intArrayOf(0, 3)) {
                                action(
                                    GenerationConfig(
                                        levelIndex = levelIndex,
                                        width = width,
                                        height = height,
                                        colorCount = colorCount,
                                        maxQuota = maxQuota,
                                        activeSlots = activeSlots,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
