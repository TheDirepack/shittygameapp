package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameProgress
import org.junit.Assert
import org.junit.Test

/**
 * Progress-store behaviour: per-game starts, idempotent completion application,
 * cursor accounting, isolation between games, and rejection of blank IDs.
 */
class InMemoryProgressStoreTest {

    private val store = InMemoryProgressStore()

    @Test
    fun `progress starts empty for an unknown game`() {
        val progress = store.load("ant_art")
        Assert.assertEquals(GameProgress("ant_art"), progress)
        Assert.assertEquals(0, progress.levelCursor)
        Assert.assertTrue(progress.completedArtIds.isEmpty())
        Assert.assertTrue(progress.bestScores.isEmpty())
    }

    @Test
    fun `recording a completion advances the cursor once`() {
        val first = store.recordCompletion(store.load("stack_sort"), "level-0")
        Assert.assertEquals(1, first.levelCursor)
        Assert.assertEquals(setOf("level-0"), first.completedArtIds)
        val second = store.recordCompletion(first, "level-1")
        Assert.assertEquals(2, second.levelCursor)
        Assert.assertEquals(setOf("level-0", "level-1"), second.completedArtIds)
        Assert.assertEquals(second, store.load("stack_sort"))
    }

    @Test
    fun `recording the same completion repeatedly is idempotent`() {
        var progress = store.load("arrow_escape")
        repeat(5) { progress = store.recordCompletion(progress, "level-7") }
        Assert.assertEquals(1, progress.levelCursor)
        Assert.assertEquals(setOf("level-7"), progress.completedArtIds)
        // A re-recorded completion does not resurrect a stale cursor either.
        val repeated = store.recordCompletion(progress, "level-7")
        Assert.assertEquals(progress, repeated)
        Assert.assertEquals(1, store.load("arrow_escape").levelCursor)
    }

    @Test
    fun `distinct completion ids accumulate without changing the cursor twice`() {
        var progress = store.load("block_exit")
        val ids = (0 until 8).map { "seed-$it" }
        for (id in ids) progress = store.recordCompletion(progress, id)
        Assert.assertEquals(ids.toSet(), progress.completedArtIds)
        Assert.assertEquals(8, progress.levelCursor)
        for (id in ids) progress = store.recordCompletion(progress, id)
        Assert.assertEquals(8, progress.levelCursor)
        Assert.assertEquals(ids.toSet(), progress.completedArtIds)
    }

    @Test
    fun `progress is isolated per game`() {
        val a = store.recordCompletion(store.load("shape_board"), "level-0")
        val b = store.load("merge_drop")
        Assert.assertEquals(GameProgress("merge_drop"), b)
        Assert.assertEquals(0, b.levelCursor)
        Assert.assertEquals(1, a.levelCursor)
        Assert.assertEquals(a, store.load("shape_board"))
        val c = store.recordCompletion(store.load("shape_board"), "level-1")
        Assert.assertEquals(2, c.levelCursor)
        Assert.assertEquals(setOf("level-0", "level-1"), c.completedArtIds)
        Assert.assertEquals(GameProgress("merge_drop"), store.load("merge_drop"))
    }

    @Test
    fun `blank completion ids are rejected`() {
        val progress = store.load("scene_fix")
        Assert.assertThrows(IllegalArgumentException::class.java) { store.recordCompletion(progress, "") }
        Assert.assertThrows(IllegalArgumentException::class.java) { store.recordCompletion(progress, "   ") }
        Assert.assertEquals(progress, store.load("scene_fix"))
    }

    @Test
    fun `recording on any returned progress keeps the store consistent`() {
        val first = store.recordCompletion(store.load("cargo_sort"), "level-0")
        val stale = store.load("cargo_sort")
        val afterStale = store.recordCompletion(stale, "level-1")
        Assert.assertEquals(2, afterStale.levelCursor)
        // Completing an already-recorded id after new completions is still a no-op.
        val repeat = store.recordCompletion(afterStale, "level-0")
        Assert.assertEquals(afterStale, repeat)
        Assert.assertEquals(afterStale, store.load("cargo_sort"))
        // Progress objects built outside the store are accepted and become the stored one.
        val rebuilt = GameProgress(
            gameId = "parking_loop",
            levelCursor = 5,
            completedArtIds = setOf("a", "b", "c", "d", "e"),
        )
        val next = store.recordCompletion(rebuilt, "f")
        Assert.assertEquals(6, next.levelCursor)
        Assert.assertEquals(setOf("a", "b", "c", "d", "e", "f"), next.completedArtIds)
        Assert.assertEquals(next, store.load("parking_loop"))
        Assert.assertEquals(next, store.recordCompletion(next, "f"))
    }
}