package com.thedirepack.shittygameapp.modes.traytriples

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Tray-triples entry point.
 *
 * Restore semantics: a supplied [restoredState] is taken exactly as given — its outcome
 * is preserved and never recomputed. The restore is validated against the level so a
 * state from another level or a torn save is rejected loudly instead of corrupting a
 * run:
 *
 * - board ∪ tray item ids are a subset of the level's ids; cleared items may be absent,
 * - every restored item's definition (id, category, cell, layer) equals the level's
 *   definition,
 * - tray capacity and per-collection uniqueness are enforced by [TrayTriplesState].
 *
 * [TrayTriplesItem.lockRemaining] is mutable gameplay state (a completed triple thaws
 * locked items), so a restored item may carry a lower lock count than the level's.
 *
 * This game keeps no hidden RNG in its state (all randomness lives in the generator),
 * so restoring the state is sufficient to continue play identically.
 */
class TrayTriplesMode : GameMode<TrayTriplesState, TrayTriplesAction, Unit> {
    override val id: String = TrayTriplesGenerator.GAME_ID
    override val rulesVersion: Int = RULES_VERSION

    override fun create(
        level: GameLevel<TrayTriplesState, TrayTriplesAction>,
        restoredState: TrayTriplesState?,
    ): TrayTriplesController {
        if (restoredState != null) {
            validateRestored(level, restoredState)
        }
        return TrayTriplesController(level, restoredState)
    }

    private fun validateRestored(
        level: GameLevel<TrayTriplesState, TrayTriplesAction>,
        restored: TrayTriplesState,
    ) {
        val expected = (level.initialState.boardItems + level.initialState.tray).associateBy { it.id }
        val actual = (restored.boardItems + restored.tray).associateBy { it.id }
        require(actual.keys.all { it in expected.keys }) {
            "restored item set does not match the level"
        }
        for ((itemId, item) in actual) {
            val definition = expected[itemId]
            require(definition != null && item.sameDefinitionAs(definition)) {
                "restored item $itemId does not match the level definition"
            }
        }
    }

    companion object {
        const val RULES_VERSION: Int = 1
    }
}
