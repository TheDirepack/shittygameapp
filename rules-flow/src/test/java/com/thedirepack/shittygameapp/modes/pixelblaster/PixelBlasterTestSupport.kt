package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid

internal object PixelBlasterTestSupport {
    /** Builds a grid from row strings; '.' is empty, digits are color ids. */
    fun grid(rows: List<String>): PixelGrid {
        val height = rows.size
        val width = rows.first().length
        val pixels = buildList {
            for (row in rows) {
                require(row.length == width) { "ragged test grid" }
                for (ch in row) {
                    add(if (ch == '.') null else ColorId(ch.digitToInt()))
                }
            }
        }
        return PixelGrid(width, height, pixels)
    }

    fun blaster(id: String, color: Int, ammo: Int) = Blaster(id, ColorId(color), ammo)

    fun state(
        rows: List<String>,
        queue: List<Blaster> = emptyList(),
        belt: List<Blaster?> = emptyList(),
        outcome: Outcome = Outcome.RUNNING,
    ): PixelBlasterState {
        val target = grid(rows)
        val filledBelt = if (belt.isEmpty()) List(target.width) { null } else belt
        return PixelBlasterState(target, queue, filledBelt, outcome)
    }

    /** Builds a level only for RUNNING initial states (GameLevel requires it). */
    fun levelFor(
        initial: PixelBlasterState,
        seed: Long = 1L,
        levelIndex: Int = 0,
        witness: List<GameWitnessStep<PixelBlasterAction>> = emptyList(),
    ): GameLevel<PixelBlasterState, PixelBlasterAction> {
        require(initial.outcome == Outcome.RUNNING) { "GameLevel requires a RUNNING initial state" }
        return GameLevel(
            gameId = "pixel_blaster",
            rulesVersion = 1,
            generatorId = "pixel_blaster",
            generatorVersion = 1,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initial,
            witness = witness,
        )
    }

    /** Replays a witness through the real mode and returns the final outcome. */
    fun replay(level: GameLevel<PixelBlasterState, PixelBlasterAction>): Outcome {
        val controller = PixelBlasterMode().create(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    check(result.accepted) { "witness dispatch rejected at ${step.action}" }
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        return controller.state.outcome
    }
}
