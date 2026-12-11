package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Resolves one logical step of sand physics.
 *
 * Grains are processed strictly bottom-up (last row first, left-to-right within a row) so each
 * grain moves at most one cell per step and a grain never re-enters a processed row. Moves into
 * a cell vacated earlier in the same step by a lower grain are legal and intended. Grains leaving
 * through the bottom boundary are collected or declared lost atomically with the field update,
 * so the conservation equation holds at every step boundary.
 */
internal object SandPitsStepResolver {
    fun resolve(
        state: SandPitsState,
        motion: GrainMotionPolicy,
        collection: ReceiverCollectionPolicy,
    ): Pair<SandPitsState, List<SandPitsChange>> {
        require(state.outcome == Outcome.RUNNING) { "terminal states do not step" }
        val width = state.width
        val cells = state.cells.toMutableList()
        var receivers = state.receivers
        var received = state.grainsReceived
        var lost = state.grainsLost
        val changes = mutableListOf<SandPitsChange>()

        fun isFree(row: Int, column: Int): Boolean =
            row in 0 until state.height &&
                column in 0 until width &&
                cells[row * width + column] is SandPitsCell.Empty

        for (row in state.height - 1 downTo 0) {
            for (column in 0 until width) {
                val index = row * width + column
                val cell = cells[index]
                if (cell !is SandPitsCell.Grain) continue
                val from = GridPosition(row, column)
                when (val destination = motion.choose(from, width, state.height, ::isFree)) {
                    GrainDestination.Stay -> Unit
                    is GrainDestination.Move -> {
                        val target = destination.target
                        // A misbehaving policy may never teleport a grain; unresolvable
                        // destinations degrade to "stay" instead of corrupting the field.
                        if (target.row == row + 1 &&
                            target.column in 0 until width &&
                            cells[target.row * width + target.column] is SandPitsCell.Empty
                        ) {
                            cells[index] = SandPitsCell.Empty
                            cells[target.row * width + target.column] = cell
                            changes += SandPitsChange.GrainMoved(cell.color, from, target)
                        }
                    }
                    is GrainDestination.Exit -> {
                        cells[index] = SandPitsCell.Empty
                        when (val outcome = collection.onGrainExit(cell.color, destination.exitColumn, receivers)) {
                            is GrainCollection.Collected -> {
                                // Commit atomically: re-validate color and remaining capacity at the
                                // moment of collection so two grains in one step can never overfill
                                // a mouth. A proposal that no longer fits degrades to a declared loss.
                                val receiver = receivers.firstOrNull { it.id == outcome.receiverId }
                                if (receiver != null && receiver.color == cell.color && receiver.filled < receiver.capacity) {
                                    receivers = receivers.map { current ->
                                        if (current.id == receiver.id) current.copy(filled = current.filled + 1) else current
                                    }
                                    received += 1
                                    changes += SandPitsChange.GrainReceived(receiver.id, cell.color, destination.exitColumn)
                                } else {
                                    lost += 1
                                    changes += SandPitsChange.GrainLost(cell.color, destination.exitColumn)
                                }
                            }
                            GrainCollection.DeclaredLoss -> {
                                lost += 1
                                changes += SandPitsChange.GrainLost(cell.color, destination.exitColumn)
                            }
                        }
                    }
                }
            }
        }

        val updated = SandPitsState(
            width = width,
            height = state.height,
            cells = cells,
            receivers = receivers,
            grainsInitial = state.grainsInitial,
            grainsReceived = received,
            grainsLost = lost,
            outcome = Outcome.RUNNING,
        )
        val evaluated = updated.copy(outcome = SandPitsOutcome.evaluate(updated))
        return evaluated to changes
    }
}
