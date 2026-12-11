package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Deterministic generator for shape_board levels, pure in (id, version, seed,
 * levelIndex) with no platform random and only bounded scans.
 *
 * Variant rule, stable in the level index: even indices emit the default endless
 * score level — an empty square grid whose opening hand is drawn from the bag — and
 * odd indices emit the finite one-line puzzle: row 0 is pre-filled except a seeded
 * one-cell gap, the opening hand leads with the SINGLE that exactly fills that gap
 * plus two bag draws, and the target is [ShapeBoardTarget.Lines] with toWin 1.
 *
 * Every level carries a witness verified through the real controller before it is
 * returned: finite witnesses must reach [Outcome.WON], endless witnesses must stay
 * legal. The finite witness parks every non-keystone offer in rows 1.. without
 * completing any line (always possible for generator sizes 6..16) and then drops the
 * keystone into the gap, so the puzzle is guaranteed solvable by construction.
 */
class ShapeBoardGenerator(
    val size: Int = DEFAULT_SIZE,
) : ModeLevelGenerator<ShapeBoardState, ShapeBoardAction> {

    override val id: String = "shape_board"
    override val version: Int = 1

    init {
        require(size in GENERATOR_MIN_SIZE..ShapeBoardGrid.MAX_SIZE) {
            "generator size must be in $GENERATOR_MIN_SIZE..${ShapeBoardGrid.MAX_SIZE}, was $size"
        }
    }

    override fun generate(seed: Long, levelIndex: Int): GameLevel<ShapeBoardState, ShapeBoardAction> {
        require(levelIndex >= 0) { "levelIndex must be non-negative, was $levelIndex" }
        val bagSeed = ShapeBag.bagSeedFor(seed, levelIndex)
        val state = if (levelIndex % 2 == 0) endlessState(bagSeed) else finiteState(seed, levelIndex, bagSeed)
        val witness = witnessFor(state)
        val level = GameLevel(
            gameId = id,
            rulesVersion = RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = state,
            witness = witness.map { GameWitnessStep.Action(it) },
        )
        verify(level)
        return level
    }

    /** Empty endless board; the opening hand is the first [ShapeBag.HAND_SIZE] bag draws. */
    private fun endlessState(bagSeed: Long): ShapeBoardState =
        ShapeBoardState(
            grid = ShapeBoardGrid.empty(size),
            offers = openingHand(bagSeed, fromDraw = 0),
            nextBagIndex = ShapeBag.HAND_SIZE,
            target = ShapeBoardTarget.Endless,
        )

    /**
     * Row 0 pre-filled except one seeded gap cell; the hand leads with the keystone
     * SINGLE, followed by the first two bag draws. Two bag draws are consumed, so the
     * refill cursor starts at 2.
     */
    private fun finiteState(seed: Long, levelIndex: Int, bagSeed: Long): ShapeBoardState {
        val gapColumn = gapColumn(seed, levelIndex)
        val occupied = (0 until size).filter { it != gapColumn }.map { GridPosition(0, it) }.toSet()
        val hand = listOf(ShapeOffer(KEYSTONE_ID, ShapeId.SINGLE)) +
            (1 until ShapeBag.HAND_SIZE).map { slot ->
                ShapeOffer(id = "h$slot", shapeId = ShapeBag.shapeAt(bagSeed, slot - 1))
            }
        return ShapeBoardState(
            grid = ShapeBoardGrid(size, occupied),
            offers = hand,
            nextBagIndex = ShapeBag.HAND_SIZE - 1,
            target = ShapeBoardTarget.Lines(toWin = 1),
        )
    }

    private fun openingHand(bagSeed: Long, fromDraw: Int): List<ShapeOffer> =
        (0 until ShapeBag.HAND_SIZE).map { slot ->
            ShapeOffer(id = "h$slot", shapeId = ShapeBag.shapeAt(bagSeed, fromDraw + slot))
        }

    private fun witnessFor(state: ShapeBoardState): List<ShapeBoardAction> =
        if (state.target == ShapeBoardTarget.Endless) endlessWitness(state) else finiteWitness(state)

    /** One legal opening placement of the first offer, anchor-scanned in stable order. */
    private fun endlessWitness(state: ShapeBoardState): List<ShapeBoardAction> {
        val offer = state.offers.first()
        val placement = ShapeBoardRules.firstFit(state.grid, offer.shapeId)
            ?: error("opening offer ${offer.shapeId} does not fit an empty ${size}x$size grid")
        return listOf(ShapeBoardAction.Place(offer.id, placement.rotation, placement.row, placement.column))
    }

    /**
     * Park every non-keystone opening offer in rows 1.. on a spot that fits and
     * completes no line, then drop the keystone SINGLE into the row-0 gap: the row
     * completes, the target is reached and the game is won.
     */
    private fun finiteWitness(state: ShapeBoardState): List<ShapeBoardAction> {
        val actions = mutableListOf<ShapeBoardAction>()
        var grid = state.grid
        for (offer in state.offers.drop(1)) {
            val placement = park(grid, offer.shapeId)
                ?: error("no parking spot for ${offer.shapeId} on a ${size}x$size gap board")
            actions += ShapeBoardAction.Place(offer.id, placement.rotation, placement.row, placement.column)
            grid = ShapeBoardGrid(size, grid.occupied + placement.cells)
        }
        val gapColumn = (0 until size).first { column -> GridPosition(0, column) !in grid.occupied }
        actions += ShapeBoardAction.Place(KEYSTONE_ID, rotation = 0, row = 0, column = gapColumn)
        return actions
    }

    /**
     * First stable parking spot: rotations outer, anchors row-major within rows 1.. —
     * parking never touches row 0, which keeps the gap intact, and a spot that would
     * complete any line is skipped, which keeps [ShapeBoardState.linesCleared] at zero
     * until the keystone lands.
     */
    private fun park(grid: ShapeBoardGrid, shape: ShapeId): ShapeBoardRules.Placement? {
        for (rotation in 0..ShapeCatalog.MAX_ROTATION) {
            val footprint = ShapeCatalog.transformed(shape, rotation)
            for (row in 1 until grid.size) {
                for (column in 0 until grid.size) {
                    val cells = ShapeBoardRules.placementCells(footprint, GridPosition(row, column))
                    if (!ShapeBoardRules.allInside(grid, cells)) continue
                    if (cells.any { it in grid.occupied }) continue
                    if (completesAnyLine(grid, cells)) continue
                    return ShapeBoardRules.Placement(shape, rotation, row, column, cells)
                }
            }
        }
        return null
    }

    private fun completesAnyLine(grid: ShapeBoardGrid, cells: Set<GridPosition>): Boolean {
        val after = ShapeBoardGrid(grid.size, grid.occupied + cells)
        return ShapeBoardRules.fullRows(after).isNotEmpty() || ShapeBoardRules.fullColumns(after).isNotEmpty()
    }

    /**
     * Replay the witness through the real controller: every action must be accepted,
     * finite witnesses must win and endless witnesses must stay running.
     */
    private fun verify(level: GameLevel<ShapeBoardState, ShapeBoardAction>) {
        val controller = ShapeBoardMode().create(level)
        for (step in level.witness) {
            val action = (step as GameWitnessStep.Action<ShapeBoardAction>).action
            val result = controller.dispatch(action)
            check(result.accepted) {
                "generated witness action $action was rejected (${result.rejectionCode}) " +
                    "for seed=${level.seed} index=${level.levelIndex}"
            }
        }
        if (level.initialState.target is ShapeBoardTarget.Lines) {
            check(controller.state.outcome == Outcome.WON) {
                "finite witness must win through the real controller, was ${controller.state.outcome} " +
                    "for seed=${level.seed} index=${level.levelIndex}"
            }
        } else {
            check(controller.state.outcome == Outcome.RUNNING) {
                "endless opening witness must stay legal, was ${controller.state.outcome} " +
                    "for seed=${level.seed} index=${level.levelIndex}"
            }
        }
    }

    private fun gapColumn(seed: Long, levelIndex: Int): Int {
        val mixed = ShapeBag.mix64(seed.toULong() xor (levelIndex.toULong() + 1UL) * GAP_STEP)
        return (mixed % size.toULong()).toInt()
    }

    companion object {
        const val DEFAULT_SIZE = 9
        const val GENERATOR_MIN_SIZE = 6
        const val RULES_VERSION = 1
        const val KEYSTONE_ID = "h0"

        private val GAP_STEP: ULong = 0xA24BAED4963EE407UL
    }
}
