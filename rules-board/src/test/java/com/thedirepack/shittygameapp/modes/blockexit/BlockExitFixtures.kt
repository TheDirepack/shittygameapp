package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome

internal object BlockExitFixtures {
    fun piece(id: String, color: Int, vararg cells: Pair<Int, Int>, required: Boolean = true): BlockExitPiece =
        BlockExitPiece.of(
            id = id,
            color = ColorId(color),
            required = required,
            cells = cells.map { GridPosition(it.first, it.second) },
        )

    fun exit(id: String, color: Int, side: Direction, index: Int): Exit =
        Exit(id = id, color = ColorId(color), side = side, index = index)

    fun state(
        width: Int = 6,
        height: Int = 6,
        exits: List<Exit>,
        pieces: List<BlockExitPiece>,
        outcome: Outcome = Outcome.RUNNING,
    ): BlockExitState = BlockExitState(
        width = width,
        height = height,
        exits = exits,
        pieces = pieces,
        outcome = outcome,
    )

    fun level(
        exits: List<Exit>,
        pieces: List<BlockExitPiece>,
        width: Int = 6,
        height: Int = 6,
        witness: List<BlockExitAction> = emptyList(),
        seed: Long = 42L,
        levelIndex: Int = 0,
    ): GameLevel<BlockExitState, BlockExitAction> {
        val initialState = state(width, height, exits, pieces)
        return GameLevel(
            gameId = "block_exit",
            rulesVersion = 1,
            generatorId = "block_exit",
            generatorVersion = 1,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = witness.map { GameWitnessStep.Action(it) },
        )
    }

    fun controller(
        exits: List<Exit>,
        pieces: List<BlockExitPiece>,
        width: Int = 6,
        height: Int = 6,
    ): BlockExitController =
        BlockExitController(level(exits, pieces, width, height))
}
