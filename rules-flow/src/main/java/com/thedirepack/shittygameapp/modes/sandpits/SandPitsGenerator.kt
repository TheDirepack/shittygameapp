package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Deterministic generator for sand-pits puzzles.
 *
 * Layout: walled chambers (one per receiver), each holding grains of a single color above its
 * solution pit position; receiver starts are bounded, order-preserving scrambles of the solution.
 * The witness replays through the real mode: slide every receiver onto its solution column
 * (left-movers right-to-left, right-movers left-to-right, which never needs a pass over another
 * receiver), then settle with [SandPitsMode] step actions until the game reports a win.
 * Generation fails loudly rather than emitting an unwinnable level.
 *
 * The same (generator ID, version, seed, levelIndex) always yields the identical level.
 */
class SandPitsGenerator : ModeLevelGenerator<SandPitsState, SandPitsAction> {
    override val id: String = "sand_pits"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<SandPitsState, SandPitsAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val layout = ChamberLayoutBuilder.build(seed, levelIndex)
        val initialState = SandPitsState(
            width = layout.width,
            height = layout.height,
            cells = layout.cells,
            receivers = layout.receivers,
            grainsInitial = layout.grainCount,
            grainsReceived = 0,
            grainsLost = 0,
            outcome = Outcome.RUNNING,
        )
        val witness = recordWitness(layout, initialState, seed, levelIndex)
        return GameLevel(
            gameId = "sand_pits",
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = witness,
        )
    }

    private fun recordWitness(
        layout: ChamberLayout,
        initialState: SandPitsState,
        seed: Long,
        levelIndex: Int,
    ): List<GameWitnessStep<SandPitsAction>> {
        val provisional = GameLevel<SandPitsState, SandPitsAction>(
            gameId = "sand_pits",
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = emptyList(),
        )
        val controller = SandPitsMode().create(provisional, null)
        val steps = mutableListOf<GameWitnessStep<SandPitsAction>>()

        fun receiverColumn(id: String): Int =
            controller.state.receivers.first { it.id == id }.column

        fun slideTo(receiverId: String, targetColumn: Int) {
            var guard = 0
            while (receiverColumn(receiverId) != targetColumn) {
                val direction = if (receiverColumn(receiverId) < targetColumn) {
                    SlideDirection.RIGHT
                } else {
                    SlideDirection.LEFT
                }
                val action = SandPitsAction.MoveReceiver(receiverId, direction)
                val result = controller.dispatch(action)
                check(result.accepted) {
                    "witness slide rejected: ${result.rejectionCode} (receiver=$receiverId target=$targetColumn)"
                }
                steps += GameWitnessStep.Action(action)
                if (++guard > MAX_SLIDES) error("witness slide for $receiverId exceeded bound")
            }
        }

        // Right movers first (left to right), then left movers (right to left). Chamber order
        // guarantees neither pass ever needs to occupy another receiver's cells.
        for (chamber in layout.chambers) {
            val target = chamber.column
            val current = receiverColumn("pit-${chamber.index + 1}")
            if (current < target) slideTo("pit-${chamber.index + 1}", target)
        }
        for (chamber in layout.chambers.asReversed()) {
            val target = chamber.column
            val current = receiverColumn("pit-${chamber.index + 1}")
            if (current > target) slideTo("pit-${chamber.index + 1}", target)
        }

        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING) {
            controller.step()
            steps += GameWitnessStep.Work
            if (++guard > MAX_SETTLE_STEPS) error("witness settle exceeded bound")
        }
        check(controller.state.outcome == Outcome.WON) {
            "generated sand-pits level failed its own witness: ${controller.state.outcome}"
        }
        return steps
    }

    private companion object {
        const val MAX_SLIDES = 64
        const val MAX_SETTLE_STEPS = 4096
    }
}
