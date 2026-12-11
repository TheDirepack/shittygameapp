package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome

/** ASCII grid helper: '.' empty, '#' wall, digits '1'..'6' grains of that color. */
fun testCells(rows: List<String>): Pair<Int, List<SandPitsCell>> {
    val width = rows.maxOf { it.length }
    require(rows.all { it.length == width }) { "all rows must have equal width" }
    val cells = ArrayList<SandPitsCell>(width * rows.size)
    for (row in rows) {
        for (ch in row) {
            cells += when (ch) {
                '.' -> SandPitsCell.Empty
                '#' -> SandPitsCell.Wall
                in '1'..'6' -> SandPitsCell.Grain(ch - '0')
                else -> throw IllegalArgumentException("unsupported cell character: $ch")
            }
        }
    }
    return width to cells
}

fun testState(
    rows: List<String>,
    receivers: List<PitReceiver> = emptyList(),
    grainsReceived: Int = 0,
    grainsLost: Int = 0,
    outcome: Outcome = Outcome.RUNNING,
): SandPitsState {
    val (width, cells) = testCells(rows)
    val grainCount = cells.count { it is SandPitsCell.Grain }
    return SandPitsState(
        width = width,
        height = rows.size,
        cells = cells,
        receivers = receivers.sortedBy { it.column },
        grainsInitial = grainCount + grainsReceived + grainsLost,
        grainsReceived = grainsReceived,
        grainsLost = grainsLost,
        outcome = outcome,
    )
}

fun receiver(
    id: String,
    color: Int,
    column: Int,
    mouthWidth: Int = 1,
    capacity: Int = 1,
    filled: Int = 0,
): PitReceiver = PitReceiver(id = id, color = color, column = column, mouthWidth = mouthWidth, capacity = capacity, filled = filled)

fun testLevel(state: SandPitsState, witness: List<GameWitnessStep<SandPitsAction>> = emptyList()): GameLevel<SandPitsState, SandPitsAction> =
    GameLevel(
        gameId = "sand_pits",
        rulesVersion = 1,
        generatorId = "sand_pits",
        generatorVersion = 1,
        seed = 42L,
        levelIndex = 0,
        initialState = state,
        witness = witness,
    )

fun countGrains(state: SandPitsState): Int = state.cells.count { it is SandPitsCell.Grain }
