package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome

internal fun cells(vararg coordinates: Pair<Int, Int>): Set<GridPosition> =
    coordinates.map { GridPosition(it.first, it.second) }.toSet()

internal fun hand(vararg offers: Pair<String, ShapeId>): List<ShapeOffer> =
    offers.map { ShapeOffer(it.first, it.second) }

internal fun testState(
    grid: ShapeBoardGrid,
    offers: List<ShapeOffer>,
    target: ShapeBoardTarget = ShapeBoardTarget.Endless,
    nextBagIndex: Int = 0,
    score: Long = 0L,
    linesCleared: Int = 0,
    placements: Int = 0,
    outcome: Outcome = Outcome.RUNNING,
): ShapeBoardState =
    ShapeBoardState(grid, offers, nextBagIndex, target, score, linesCleared, placements, outcome)

internal fun levelFor(
    state: ShapeBoardState,
    seed: Long = 4242L,
    levelIndex: Int = 0,
): GameLevel<ShapeBoardState, ShapeBoardAction> =
    GameLevel(
        gameId = "shape_board",
        rulesVersion = 1,
        generatorId = "shape_board",
        generatorVersion = 1,
        seed = seed,
        levelIndex = levelIndex,
        initialState = state,
        witness = emptyList(),
    )

internal fun controllerFor(
    state: ShapeBoardState,
    seed: Long = 4242L,
    levelIndex: Int = 0,
): GameController<ShapeBoardState, ShapeBoardAction, ShapeBoardChange> =
    ShapeBoardMode().create(levelFor(state, seed, levelIndex))

/** Deterministic first-fit action for [offerId] against [state], or null when it fits nowhere. */
internal fun firstFitAction(state: ShapeBoardState, offerId: String): ShapeBoardAction? {
    val offer = state.offers.firstOrNull { it.id == offerId } ?: return null
    val placement = ShapeBoardRules.firstFit(state.grid, offer.shapeId) ?: return null
    return ShapeBoardAction.Place(offer.id, placement.rotation, placement.row, placement.column)
}
