package com.thedirepack.shittygameapp.modes.stacksort

import java.util.Random

/**
 * Reverse construction of stack_sort puzzles: starting from a solved board, repeatedly
 * build a *checked legal predecessor* (a state from which one legal forward transfer
 * reaches the current state). Because every step is a real legal predecessor, the reverse
 * sequence forms a witness that replays to a win through the real controller. Naive
 * shuffling is never used.
 *
 * Predecessor construction for a current state B: pick a stack [d] with a top run of
 * color `c` of length `k`, a different stack [s] whose top differs from `c` (or is empty),
 * and a count `m <= minOf(k, capacity - s.size)`. Move `m` items of color `c` from [d] to
 * [s] to obtain A. The forward move Transfer(s, d) is then legal in A:
 *
 * - s's top run in A is exactly `m` items of color `c` (s's previous top differs from `c`),
 * - d in A has room for them (capacity - |d| + m >= m),
 * - d in A is empty or topped by `c` (if m < k the run remains; if m == k then d must have
 *   consisted solely of the run, so A's d is empty).
 *
 * Candidates that produce an already-won predecessor are discarded so the witness never
 * terminates early during replay. The exact inverse of the previous reverse step is
 * discarded when other candidates exist, which avoids oscillation.
 */
internal object StackSortScramble {

    private data class Candidate(val s: Int, val d: Int, val count: Int, val color: Int)

    /**
     * @return the scrambled stacks and the forward witness actions in replay order.
     */
    fun scramble(
        rng: Random,
        solved: List<List<Int>>,
        capacity: Int,
        steps: Int,
    ): Pair<List<List<Int>>, List<StackSortAction>> {
        var current = solved.map { it.toList() }
        val reverseSteps = ArrayList<Candidate>(steps)
        var previous: Candidate? = null
        var applied = 0
        while (applied < steps) {
            val candidates = mutableListOf<Candidate>()
            for (d in current.indices) {
                val dStack = current[d]
                if (dStack.isEmpty()) continue
                val runLength = StackSortRules.topRunLength(dStack)
                val color = dStack.last()
                for (s in current.indices) {
                    if (s == d) continue
                    val sStack = current[s]
                    if (sStack.lastOrNull() == color) continue
                    val room = capacity - sStack.size
                    if (room <= 0) continue
                    val maxMove = minOf(runLength, room)
                    for (m in 1..maxMove) {
                        if (m == runLength && dStack.size != runLength) continue
                        val newD = dStack.subList(0, dStack.size - m)
                        val newS = sStack + List(m) { color }
                        val trial = current.toMutableList().also { list ->
                            list[d] = newD.toList()
                            list[s] = newS
                        }
                        // Never step into a state that already satisfies the win rule;
                        // the forward witness must not terminate before the last action.
                        if (StackSortRules.isWon(trial, capacity)) continue
                        // Checked predecessor: the forward transfer must be legal in A.
                        val verdict = StackSortRules.checkTransfer(trial, capacity, s, d)
                        if (verdict !is StackSortRules.TransferCheck.Ok) continue
                        candidates += Candidate(s, d, m, color)
                    }
                }
            }
            if (candidates.isEmpty()) break
            val pool = if (previous != null && candidates.size > 1) {
                val prev = previous
                val filtered = candidates.filterNot { it.s == prev.d && it.d == prev.s && it.count == prev.count }
                filtered.ifEmpty { candidates }
            } else {
                candidates
            }
            val pick = pool[rng.nextInt(pool.size)]
            val newD = current[pick.d].subList(0, current[pick.d].size - pick.count).toList()
            val newS = current[pick.s] + List(pick.count) { pick.color }
            current = current.toMutableList().also { list ->
                list[pick.d] = newD
                list[pick.s] = newS
            }
            reverseSteps += pick
            previous = pick
            applied++
        }
        val witness: List<StackSortAction> = reverseSteps.asReversed().map { StackSortAction.Transfer(it.s, it.d) }
        return current to witness
    }

    /** Mixes [seed] and [levelIndex] into an uncorrelated 64-bit seed (splitmix64 finalizer). */
    fun mixSeed(seed: Long, levelIndex: Int): Long {
        var z = seed + -7046029254386353131L * (levelIndex.toLong() + 1L)
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }
}
