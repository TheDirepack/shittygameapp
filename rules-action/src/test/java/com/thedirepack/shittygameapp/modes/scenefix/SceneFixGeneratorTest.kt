package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneFixGeneratorTest {

    private val generator = SceneFixGenerator()
    private val mode = SceneFixMode()

    @Test
    fun `mode and generator metadata match the id contract`() {
        assertEquals("scene_fix", mode.id)
        assertEquals(1, mode.rulesVersion)
        assertEquals("scene_fix", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `generation is deterministic for the same seed and level index`() {
        val a = generator.generate(123, 4)
        val b = generator.generate(123, 4)

        assertEquals(a, b)
        assertEquals(a.initialState, b.initialState)
        assertEquals(a.witness, b.witness)
    }

    @Test
    fun `level records the requested seed and level index`() {
        val level = generator.generate(-77L, 3)

        assertEquals(-77L, level.seed)
        assertEquals(3, level.levelIndex)
        assertEquals("scene_fix", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("scene_fix", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
    }

    @Test
    fun `the same seed with a different level index produces a different scene`() {
        val first = generator.generate(2024L, 0)
        val second = generator.generate(2024L, 1)

        assertNotEquals(first.levelIndex, second.levelIndex)
        assertNotEquals(first.initialState, second.initialState)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative level index is rejected`() {
        generator.generate(5L, -1)
    }

    @Test
    fun `witness replays through the real controller and wins for 150 seeds`() {
        for (seed in 0L until 150L) {
            val level = generator.generate(seed, 0)
            val game = SceneFixFixtures.replay(level, mode)

            assertEquals("seed $seed", Outcome.WON, game.state.outcome)
            assertEquals("seed $seed", 0, game.state.mistakes)
            assertEquals("seed $seed", level.initialState.fixes.size, game.state.completedFixIds.size)
        }
    }

    @Test
    fun `witness replays for consecutive level indices`() {
        for (seed in 0L until 15L) {
            for (levelIndex in 0 until 4) {
                val level = generator.generate(seed, levelIndex)
                val game = SceneFixFixtures.replay(level, mode)

                assertTrue(game.state.outcome == Outcome.WON)
                assertEquals("witness mistakes for seed $seed index $levelIndex", 0, game.state.mistakes)
            }
        }
    }

    @Test
    fun `generated scenes satisfy every structural invariant across seeds`() {
        val templates = mutableSetOf<String>()
        for (seed in 0L until 100L) {
            val level = generator.generate(seed, 0)
            val state = level.initialState
            templates += state.templateId

            assertTrue("tools for seed $seed", state.tools.isNotEmpty())
            assertTrue("regions for seed $seed", state.regions.isNotEmpty())
            assertTrue("fixes for seed $seed", state.fixes.isNotEmpty())
            assertEquals(
                "distinct tools for seed $seed",
                state.tools.map { it.id }.distinct().size,
                state.tools.size,
            )
            assertEquals(
                "distinct regions for seed $seed",
                state.regions.map { it.id }.distinct().size,
                state.regions.size,
            )

            val regionIds = state.regions.map { it.id }.toSet()
            val toolIds = state.tools.map { it.id }.toSet()
            for (fix in state.fixes) {
                assertTrue("fix tool for seed $seed", fix.toolId in toolIds)
                assertTrue("fix region for seed $seed", fix.regionId in regionIds)
                assertTrue("fix in bounds for seed $seed", fix.cells.all { it.row in 0 until state.height && it.col in 0 until state.width })
                val intended = state.regionById(fix.regionId)!!
                val coverage = SceneFixRecognition.coverage(intended, fix)
                assertTrue(
                    "intended region meets tolerance for seed $seed fix ${fix.id}",
                    SceneFixRecognition.meetsTolerance(coverage, fix.tolerance),
                )
            }

            assertEquals("witness size for seed $seed", state.fixes.size, level.witness.size)
            level.witness.zip(state.fixes).forEach { (step, fix) ->
                val action = ((step as GameWitnessStep.Action).action as SceneFixAction.ApplyTool)
                assertEquals("witness tool for seed $seed", fix.toolId, action.toolId)
                assertEquals("witness region for seed $seed", fix.regionId, action.regionId)
            }

            assertTrue("maxMistakes for seed $seed", state.maxMistakes >= 1)
        }
        // Seeded template selection must exercise more than one authored template.
        assertTrue("templates exercised: $templates", templates.size >= 2)
    }

    @Test
    fun `wrong tool never completes a fix on generated levels`() {
        for (seed in 0L until 50L) {
            val level = generator.generate(seed, 0)
            val state = level.initialState
            val referenced = state.fixes.map { it.toolId }.toSet()
            val decoys = state.tools.filter { it.id !in referenced }
            assertTrue("decoy tool for seed $seed", decoys.isNotEmpty())

            val game = mode.create(level)
            val target = state.regions.firstOrNull { region -> region.id in state.fixes.map { it.regionId } }
            val result = game.dispatch(SceneFixAction.ApplyTool(decoys.first().id, target!!.id))

            assertTrue("seed $seed", result.accepted)
            assertEquals("seed $seed", 1, result.state.mistakes)
            assertTrue("seed $seed", result.state.completedFixIds.isEmpty())
            assertEquals("seed $seed", 0, result.state.history.filterIsInstance<SceneFixChange.FixCompleted>().size)
        }
    }

    @Test
    fun `generated levels vary their geometry within bounds`() {
        // Different seeds must yield at least one different cell layout for each template.
        val layouts = mutableMapOf<String, MutableSet<Set<SceneCell>>>()
        for (seed in 0L until 60L) {
            val state = generator.generate(seed, 0).initialState
            layouts.getOrPut(state.templateId) { mutableSetOf() } += state.regions.map { it.cells }.toSet()
        }
        for ((templateId, variants) in layouts) {
            assertTrue("template $templateId geometry must vary with the seed", variants.size > 1)
        }
    }
}