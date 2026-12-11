package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ExposureTransitionTest {
    @Test fun laterJobCanRemovePixelExposedEarlierInTheSameStep() {
        val game = AntArtGame(specOf(
            art(".2.", "212", "222"),
            queue = emptyList(),
            jobs = listOf(job("outer", 2, 1), job("inner", 1, 1)),
        ))

        val result = game.step()

        assertEquals(
            listOf(
                CellRemoval(GridPosition(0, 1), ColorId(2), "outer"),
                CellRemoval(GridPosition(1, 1), ColorId(1), "inner"),
            ),
            result.removals,
        )
        assertEquals(Outcome.LOST, result.state.outcome)
    }
}
