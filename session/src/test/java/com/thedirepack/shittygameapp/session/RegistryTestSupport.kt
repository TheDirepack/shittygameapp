package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeState

/**
 * Shared helpers for the cross-mode session/registry suites.
 *
 * Everything is expressed against the generic contracts only: no mode-specific
 * state, action, or change types are named, so the same code drives all 18
 * registered modes. Helpers take the binding of a single mode as their only
 * generic argument, which keeps the captured type parameters consistent.
 */

/** Every game ID the canonical registry must expose, from docs/GAME_MODES.md. */
val EXPECTED_GAME_IDS: List<String> = listOf(
    "ant_art", "stack_sort", "arrow_escape", "block_exit", "shape_board",
    "tray_triples", "connect_pairs", "region_logic", "merge_drop",
    "parking_loop", "pixel_blaster", "cargo_sort", "sand_pits",
    "rope_release", "collect_run", "gate_battle", "crowd_lanes", "scene_fix", "node_capture",
)

/**
 * shape_board alternates by level index: even indices are the default endless
 * score level, odd indices the finite one-line puzzle. merge_drop is endless at
 * every index. Both carry no solvability claim per docs/GAME_MODES.md.
 */
fun isEndlessLevel(gameId: String, levelIndex: Int): Boolean =
    gameId == "merge_drop" || (gameId == "shape_board" && levelIndex % 2 == 0)

/** Advances a controller over witness steps; returns the state after the last step. */
fun <S : ModeState, A, R> GameController<S, A, R>.play(steps: List<GameWitnessStep<A>>): S {
    for (step in steps) {
        when (step) {
            is GameWitnessStep.Action -> dispatch(step.action)
            GameWitnessStep.Work -> step()
        }
    }
    return state
}

/** Replays a full witness from a fresh controller and returns the terminal state. */
fun <S : ModeState, A, R> replayTerminal(
    binding: GameBinding<S, A, R>,
    level: GameLevel<S, A>,
): S = binding.mode.create(level).play(level.witness)

/**
 * Records the state after every witness step for a level: index 0 is the initial
 * state and index k is the state after the first k steps.
 */
fun <S : ModeState, A, R> witnessStates(
    binding: GameBinding<S, A, R>,
    level: GameLevel<S, A>,
): List<S> {
    val controller = binding.mode.create(level)
    val states = mutableListOf(controller.state)
    for (step in level.witness) {
        when (step) {
            is GameWitnessStep.Action -> controller.dispatch(step.action)
            GameWitnessStep.Work -> controller.step()
        }
        states += controller.state
    }
    return states
}

/** Prefixes worth restoring at: all of them for short witnesses, a stride otherwise. */
fun restorePrefixes(witnessSize: Int): List<Int> {
    require(witnessSize >= 0)
    if (witnessSize <= 40) return (0..witnessSize).toList()
    val sampled = (0..witnessSize step 7).toMutableList()
    sampled += witnessSize
    sampled += witnessSize - 1
    return sampled.distinct().sorted()
}
