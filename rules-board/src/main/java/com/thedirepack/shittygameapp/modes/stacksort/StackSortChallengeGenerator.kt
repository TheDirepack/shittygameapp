package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import java.util.Random

/**
 * High-difficulty stack_sort generator.
 *
 * Like [StackSortGenerator], levels are built by checked legal-predecessor construction
 * (see [StackSortScramble]), but this generator scales the color count faster (4 colors at
 * level 0 up to 9 colors from level 8), scrambles much deeper, and selects the most mixed
 * board from a bounded set of attempts instead of accepting the first result.
 *
 * A candidate is only usable when it starts with no already-solved stack and has a
 * non-trivial witness. Among usable candidates the highest mixing score wins, ordered by:
 *
 * 1. most color transitions between adjacent layers inside stacks,
 * 2. fewest stacks containing a contiguous run of 3+ identical colors,
 * 3. longest witness.
 *
 * Every returned level is validated by replaying its witness through the real controller.
 */
class StackSortChallengeGenerator : ModeLevelGenerator<StackSortState, StackSortAction> {

    override val id: String = "stack_sort_challenge"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<StackSortState, StackSortAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }

        val colorCount = colorCountFor(levelIndex)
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
        var best: Candidate? = null
        repeat(MAX_ATTEMPTS) {
            val (stacks, witnessActions) = StackSortScramble.scramble(rng, solved, COLOR_CAPACITY, scrambleSteps)
            val candidate = Candidate(
                stacks = stacks,
                witness = witnessActions,
                transitions = colorTransitions(stacks),
                longRunStacks = stacksWithLongRun(stacks),
            )
            if (!isUsable(candidate, colorCount)) return@repeat
            val current = best
            if (current == null || MIX_SCORE.compare(candidate, current) > 0) {
                best = candidate
            }
        }
        val selected = checkNotNull(best) {
            "no usable challenge board after $MAX_ATTEMPTS attempts " +
                "for seed=$seed levelIndex=$levelIndex"
        }

        val mysteryDepth = if (levelIndex >= 2) (1 + (levelIndex - 2) / 3).coerceAtMost(2) else 0
        val hiddenCounts = if (mysteryDepth == 0) {
            emptyList()
        } else {
            selected.stacks.map { stack ->
                if (stack.size <= 1) 0 else minOf(stack.size - 1, mysteryDepth)
            }
        }
        val initialState = StackSortState(
            stacks = selected.stacks,
            capacity = COLOR_CAPACITY,
            undoHistory = emptyList(),
            outcome = Outcome.RUNNING,
            hiddenCounts = hiddenCounts,
        )
        val witness = selected.witness.map { GameWitnessStep.Action(it) }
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

    private data class Candidate(
        val stacks: List<List<Int>>,
        val witness: List<StackSortAction>,
        val transitions: Int,
        val longRunStacks: Int,
    )

    private fun isUsable(candidate: Candidate, colorCount: Int): Boolean {
        val noSolvedStacks = candidate.stacks.none { StackSortRules.isComplete(it, COLOR_CAPACITY) }
        val nonTrivialWitness = candidate.witness.size >= colorCount * MIN_WITNESS_STEPS_PER_COLOR
        return noSolvedStacks && nonTrivialWitness
    }

    private companion object {
        const val COLOR_CAPACITY = 4
        const val BUFFER_STACKS = 2
        const val BASE_SCRAMBLE_STEPS = 40
        const val SCRAMBLE_STEPS_PER_LEVEL = 12
        const val MAX_SCRAMBLE_STEPS = 220
        const val MAX_ATTEMPTS = 8
        const val MIN_WITNESS_STEPS_PER_COLOR = 2

        /** Higher is a more mixed candidate: transitions, then fewer long runs, then longer witness. */
        val MIX_SCORE = compareBy<Candidate>(
            { it.transitions },
            { -it.longRunStacks },
            { it.witness.size },
        )

        fun colorCountFor(levelIndex: Int): Int = when (levelIndex) {
            0 -> 4
            1 -> 5
            in 2..3 -> 6
            in 4..5 -> 7
            in 6..7 -> 8
            else -> 9
        }

        /** Number of adjacent layer pairs inside stacks whose colors differ. */
        fun colorTransitions(stacks: List<List<Int>>): Int =
            stacks.sumOf { stack -> stack.zipWithNext().count { (below, above) -> below != above } }

        /** Number of stacks that contain a contiguous same-color run of 3+ layers. */
        fun stacksWithLongRun(stacks: List<List<Int>>): Int = stacks.count { stack ->
            var run = 1
            var found = false
            for (i in 1 until stack.size) {
                run = if (stack[i] == stack[i - 1]) run + 1 else 1
                if (run >= 3) {
                    found = true
                    break
                }
            }
            found
        }
    }
}
