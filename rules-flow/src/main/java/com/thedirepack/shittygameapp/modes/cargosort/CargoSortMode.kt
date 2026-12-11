package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * cargo_sort mode: cargo moves through a loop while receiving boxes remain fixed; source
 * queues release bounded batches and receivers accept matching cargo up to remaining
 * demand. Loop-only behavior — there is no dock.
 *
 * Restore semantics: a supplied [restoredState] is passed to the controller verbatim,
 * including its outcome, so resuming a saved game never diverges from the saved run.
 */
class CargoSortMode : GameMode<CargoSortState, CargoSortAction, CargoSortChange> {
    override val id: String = "cargo_sort"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<CargoSortState, CargoSortAction>,
        restoredState: CargoSortState?,
    ): GameController<CargoSortState, CargoSortAction, CargoSortChange> =
        CargoSortController(level, restoredState)
}
