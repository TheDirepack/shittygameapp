package com.thedirepack.shittygameapp.modes.scenefix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneFixRecognitionTest {

    @Test
    fun `coverage is the intersected fraction of fix target cells`() {
        val state = SceneFixFixtures.tinyState()
        val drawFix = state.fixes.first { it.id == "fix-draw" }

        assertEquals(1.0, SceneFixRecognition.coverage(state.regionById("exact")!!, drawFix), 0.0)
        assertEquals(0.8, SceneFixRecognition.coverage(state.regionById("four")!!, drawFix), 0.0)
        assertEquals(0.6, SceneFixRecognition.coverage(state.regionById("three")!!, drawFix), 0.0)
        assertEquals(0.4, SceneFixRecognition.coverage(state.regionById("two")!!, drawFix), 0.0)
        assertEquals(0.0, SceneFixRecognition.coverage(state.regionById("elsewhere")!!, drawFix), 0.0)
    }

    @Test
    fun `tolerance comparison is exact at the boundary`() {
        assertTrue(SceneFixRecognition.meetsTolerance(0.6, 0.6))
        assertTrue(SceneFixRecognition.meetsTolerance(3.0 / 5.0, 0.6))
        assertFalse(SceneFixRecognition.meetsTolerance(0.59999, 0.6))
        assertTrue(SceneFixRecognition.meetsTolerance(1.0, 1.0))
        assertFalse(SceneFixRecognition.meetsTolerance(0.99999999, 1.0))
        assertFalse(SceneFixRecognition.meetsTolerance(0.4, 0.5))

        assertTrue(SceneFixRecognition.isAtBoundary(0.6, 0.6))
        assertFalse(SceneFixRecognition.isAtBoundary(0.8, 0.6))
    }

    @Test
    fun `bestMatch excludes completed fixes`() {
        val state = SceneFixFixtures.tinyState().copy(completedFixIds = listOf("fix-draw"))

        assertNull(SceneFixRecognition.bestMatch(state, "pencil-red", state.regionById("exact")!!))
    }

    @Test
    fun `bestMatch ignores fixes owned by a different tool`() {
        val state = SceneFixFixtures.tinyState()

        // pencil-blue exists but requires no fix; applying it matches nothing.
        assertNull(SceneFixRecognition.bestMatch(state, "pencil-blue", state.regionById("exact")!!))
    }

    @Test
    fun `bestMatch prefers the strongest coverage and breaks ties by fix id`() {
        val state = SceneFixFixtures.tinyState().copy(
            fixes = listOf(
                FixSpec("fix-wide", SceneFixKind.DRAW, "pencil-red", "exact", SceneFixFixtures.drawTarget, 0.6),
                FixSpec("fix-single", SceneFixKind.DRAW, "pencil-red", "elsewhere", setOf(SceneCell(5, 5)), 1.0),
                FixSpec("fix-mirror", SceneFixKind.DRAW, "pencil-red", "elsewhere", setOf(SceneCell(5, 5)), 1.0),
            ),
        )
        val region = state.regionById("elsewhere")!!

        // fix-single and fix-mirror tie at 1.0; the lower id ("fix-mirror") wins.
        val match = SceneFixRecognition.bestMatch(state, "pencil-red", region)

        assertNotNull(match)
        assertEquals("fix-mirror", match!!.first.id)
        assertEquals(1.0, match.second, 0.0)
    }

    @Test
    fun `intended region of a fix always satisfies its own tolerance`() {
        // Pinned at the fixtures, but the same invariant is checked across generated levels.
        val state = SceneFixFixtures.tinyState()
        for (fix in state.fixes) {
            val region = state.regionById(fix.regionId)!!
            assertTrue(SceneFixRecognition.meetsTolerance(SceneFixRecognition.coverage(region, fix), fix.tolerance))
        }
    }

    @Test
    fun `state rejects fixes referencing unknown tools`() {
        val base = SceneFixFixtures.tinyState()

        val error = runCatching {
            base.copy(
                fixes = listOf(
                    FixSpec("fix-draw", SceneFixKind.DRAW, "pencil-black", "exact", SceneFixFixtures.drawTarget, 0.6),
                ),
            )
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `state rejects fixes referencing unknown regions`() {
        val base = SceneFixFixtures.tinyState()

        val error = runCatching {
            base.copy(
                fixes = listOf(
                    FixSpec("fix-draw", SceneFixKind.DRAW, "eraser", "nowhere", SceneFixFixtures.drawTarget, 0.6),
                ),
            )
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `state rejects duplicated ids and out-of-bound cells`() {
        val base = SceneFixFixtures.tinyState()

        val duplicateRegion = runCatching {
            base.copy(regions = base.regions + base.regions.first())
        }.exceptionOrNull()
        assertTrue(duplicateRegion is IllegalArgumentException)

        val duplicateFix = runCatching {
            base.copy(fixes = base.fixes + base.fixes.first())
        }.exceptionOrNull()
        assertTrue(duplicateFix is IllegalArgumentException)

        val outOfBounds = runCatching {
            SceneFixState(
                templateId = "tiny",
                width = 3,
                height = 3,
                tools = base.tools,
                regions = listOf(SceneRegion("exact", "Exact", "custom", setOf(SceneCell(5, 5)))),
                fixes = listOf(FixSpec("fix-x", SceneFixKind.DRAW, "pencil-red", "exact", setOf(SceneCell(0, 0)), 1.0)),
                maxMistakes = 3,
            )
        }.exceptionOrNull()
        assertTrue(outOfBounds is IllegalArgumentException)
    }

    @Test
    fun `state rejects inconsistent mistake bookkeeping`() {
        val base = SceneFixFixtures.tinyState()

        assertTrue(
            runCatching { base.copy(mistakes = 1) }.exceptionOrNull() is IllegalArgumentException,
        )
        assertTrue(
            runCatching {
                base.copy(mistakes = 4, smudges = List(4) { SceneSmudge("eraser", "elsewhere") })
            }.exceptionOrNull() is IllegalArgumentException,
        )
        assertTrue(
            runCatching { base.copy(completedFixIds = listOf("fix-unknown")) }
                .exceptionOrNull() is IllegalArgumentException,
        )
    }
}