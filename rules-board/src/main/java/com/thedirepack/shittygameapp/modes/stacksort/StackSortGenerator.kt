package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import java.util.Random

/**
 * Deterministic stack_sort generator.
 *
 * Levels scale with [levelIndex]: the color count grows from 3 (levels 0-1) to at most 6,
 * and the number of reverse-scramble steps grows with the level. Every level has
 * [COLOR_CAPACITY] slots per stack and two empty buffer stacks in addition to one stack
 * per color.
 *
 * Generation builds checked legal predecessors from a solved board (see [StackSortScramble]),
 * then validates the forward witness by replaying it through the real controller. The
 * generated level is only returned if the witness wins.
 */
class StackSortGenerator : ModeLevelGenerator<StackSortState, StackSortAction> {

    override val id: String = StackSortMode.ID
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<StackSortState, StackSortAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }

        val colorCount = (3 + levelIndex / 2).coerceAtMost(MAX_COLORS)
        val scrambleSteps = (BASE_SCRAMBLE_STEPS + levelIndex.toLong() * SCRAMBLE_STEPS_PER_LEVEL)
            .coerceAtMost(MAX_SCRAMBLE_STEPS.toLong())
            .toInt()

        val solved = buildList {
            for (color in 1..colorCount) {
                add(List(COLOR_CAPACITY) { color })
            }
            repeat(BUFFER_STACKS) { add(emptyList()) }
        }

        val rng = Random(StackSortScramble.mixSeed(seed, levelIndex))
        val (stacks, witnessActions) = StackSortScramble.scramble(rng, solved, COLOR_CAPACITY, scrambleSteps)
        val initialState = StackSortState(
            stacks = stacks,
            capacity = COLOR_CAPACITY,
            undoHistory = emptyList(),
            outcome = Outcome.RUNNING,
        )
        val witness = witnessActions.map { GameWitnessStep.Action(it) }
        val level = GameLevel(
            gameId = StackSortMode.ID,
            rulesVersion = StackSortMode.rulesVersion,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = witness,
        )
        validateWitness(level)
        return level
    }

    /** Replays the witness through the real controller and requires a win. */
    private fun validateWitness(level: GameLevel<StackSortState, StackSortAction>) {
        val game = StackSortMode.create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = game.dispatch(step.action)
                    check(result.accepted) {
                        "witness action ${step.action} was rejected with ${result.rejectionCode}"
                    }
                }
                GameWitnessStep.Work -> Unit
            }
        }
        check(game.state.outcome == Outcome.WON) {
            "witness did not reach a win for seed=${level.seed} levelIndex=${level.levelIndex}"
        }
    }

    private companion object {
        const val COLOR_CAPACITY = 4
        const val BUFFER_STACKS = 2
        const val MAX_COLORS = 6
        const val BASE_SCRAMBLE_STEPS = 24
        const val SCRAMBLE_STEPS_PER_LEVEL = 6
        const val MAX_SCRAMBLE_STEPS = 120
    }
}
