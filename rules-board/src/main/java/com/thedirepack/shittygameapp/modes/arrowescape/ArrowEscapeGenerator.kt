package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridOccupancyEngine
import java.util.Random

/**
 * Deterministic arrow_escape generator; output depends only on (id, version, seed, levelIndex).
 *
 * Levels are built by *reverse legal removal placement*: arrows are placed one at a time so
 * that each newly placed arrow has a fully clear swept path against the arrows already on
 * the board. Because the arrows already placed are exactly the ones still on the board when
 * the new arrow is tapped in the solution, replaying the placement order in reverse removes
 * every arrow legally. The witness is that reversed order, validated through the real
 * controller before the level is returned.
 *
 * Placement candidates are seeded and bounded: each trial draws a uniform direction, bar
 * length (1..[ArrowEscapeLevelConfig] bound of 3 cells) and anchor; a candidate is committed
 * only when the shared occupancy engine accepts the footprint and the swept path validates
 * clear. A deterministic row-major fallback guarantees at least one arrow, so no level is
 * ever born already won.
 *
 * From [ArrowEscapeLevelConfig.ICE_START] the earliest-placed arrows carry ice layers: the
 * witness taps each frozen arrow once per layer before the removal tap, so replay still
 * wins through the real controller.
 */
class ArrowEscapeGenerator : ModeLevelGenerator<ArrowEscapeState, ArrowEscapeAction> {

    override val id: String = ArrowEscapeMode.ID
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<ArrowEscapeState, ArrowEscapeAction> {
        val config = ArrowEscapeLevelConfig.forLevel(levelIndex)
        val rng = Random(mixSeed(seed, levelIndex))
        val placed = ArrayList<ArrowEscapeArrow>(config.targetArrows)
        var board = emptyBoard(config)
        var attempts = 0
        while (placed.size < config.targetArrows && attempts < config.maxPlacementAttempts) {
            attempts++
            val candidate = randomArrowCandidate(rng, placed.size, config) ?: continue
            val committed = placeLegally(board, candidate, config) ?: continue
            board = committed
            placed += candidate
        }
        if (placed.isEmpty()) {
            val fallback = ArrowEscapeArrow.of(FALLBACK_ID, ArrowEscapeDirection.UP, listOf(GridPosition(0, 0)))
            board = placeLegally(board, fallback, config) ?: error("no arrow fits an empty board")
            placed += fallback
        }
        // Freeze the earliest-placed arrows: they are removed last, so their extra ice
        // taps never gate a later arrow's sweep.
        val icedCount = config.maxIcedArrows.coerceAtMost(placed.size)
        val arrows = placed.mapIndexed { index, arrow ->
            if (index < icedCount) arrow.copy(iceRemaining = config.icePerArrow) else arrow
        }
        // A frozen arrow needs one tap per ice layer plus the removal tap.
        val witness: List<GameWitnessStep<ArrowEscapeAction>> =
            arrows.reversed().flatMap { arrow ->
                List(arrow.iceRemaining + 1) {
                    GameWitnessStep.Action<ArrowEscapeAction>(ArrowEscapeAction.Tap(arrow.id))
                }
            }
        val level = GameLevel(
            gameId = ArrowEscapeMode.ID,
            rulesVersion = ArrowEscapeMode.rulesVersion,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = ArrowEscapeState(
                width = config.width,
                height = config.height,
                arrows = arrows.toList(),
            ),
            witness = witness,
        )
        validateWitness(level)
        return level
    }

    /**
     * Replays the witness through the real controller and requires a win; reverse legal
     * removal placement guarantees this, so a failure is a generator defect, never a level
     * property.
     */
    private fun validateWitness(level: GameLevel<ArrowEscapeState, ArrowEscapeAction>) {
        val game = ArrowEscapeMode.create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = game.dispatch(step.action)
                    check(result.accepted) {
                        "witness action ${step.action} was rejected with ${result.rejectionCode} " +
                            "for seed=${level.seed} levelIndex=${level.levelIndex}"
                    }
                }
                GameWitnessStep.Work -> Unit
            }
        }
        check(game.state.outcome == Outcome.WON) {
            "witness did not reach a win for seed=${level.seed} levelIndex=${level.levelIndex}"
        }
    }

    private fun randomArrowCandidate(
        rng: Random,
        ordinal: Int,
        config: ArrowEscapeLevelConfig,
    ): ArrowEscapeArrow? {
        val direction = ArrowEscapeDirection.entries[rng.nextInt(ArrowEscapeDirection.entries.size)]
        val length = 1 + rng.nextInt(MAX_BAR_LENGTH)
        val horizontal = rng.nextBoolean()
        val row = rng.nextInt(config.height)
        val column = rng.nextInt(config.width)
        val cells = ArrayList<GridPosition>(length)
        for (offset in 0 until length) {
            val cellRow = if (horizontal) row else row + offset
            val cellColumn = if (horizontal) column + offset else column
            if (cellRow >= config.height || cellColumn >= config.width) return null
            cells += GridPosition(cellRow, cellColumn)
        }
        return ArrowEscapeArrow.of("a$ordinal", direction, cells)
    }

    /**
     * Validates one candidate against [board] without mutating it: the footprint must be
     * accepted by the shared occupancy engine and the swept path must validate clear. Only
     * then is the placement committed through the engine.
     */
    private fun placeLegally(
        board: GridBoard<ArrowEscapeArrow>,
        arrow: ArrowEscapeArrow,
        config: ArrowEscapeLevelConfig,
    ): GridBoard<ArrowEscapeArrow>? {
        val swept = ArrowEscapeRules.sweptCells(arrow, config.width, config.height)
        if (ArrowEscapeRules.sweepBlocked(board, swept)) return null
        val engine = GridOccupancyEngine(board)
        val result = engine.place(ArrowEscapeRules.gridItem(arrow), arrow.cells.toSet())
        if (!result.accepted) return null
        return result.board
    }

    private fun emptyBoard(config: ArrowEscapeLevelConfig): GridBoard<ArrowEscapeArrow> =
        GridBoard(config.width, config.height)

    /** Mixes [seed] and [levelIndex] into an uncorrelated 64-bit seed (splitmix64 finalizer). */
    private fun mixSeed(seed: Long, levelIndex: Int): Long {
        var z = seed + -7046029254386353131L * (levelIndex.toLong() + 1L)
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    private companion object {
        const val MAX_BAR_LENGTH = 3
        const val FALLBACK_ID = "a0"
    }
}
