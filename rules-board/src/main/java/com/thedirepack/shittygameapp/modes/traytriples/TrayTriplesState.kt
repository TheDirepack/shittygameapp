package com.thedirepack.shittygameapp.modes.traytriples

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a tray-triples level.
 *
 * [boardItems] are the items still on the board (unexposed or exposed). [tray] holds
 * the tapped items in tap order; an item is removed from the board and appended to the
 * tray by a tap. The tray never contains a triple in a stable state — triples are
 * cleared atomically as part of the tap that completes them.
 *
 * The outcome is stored, not recomputed, so a restored state keeps whatever outcome it
 * was saved with.
 */
data class TrayTriplesState(
    val boardItems: List<TrayTriplesItem>,
    val tray: List<TrayTriplesItem>,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(boardItems.map { it.id }.distinct().size == boardItems.size) {
            "board item ids must be distinct"
        }
        require(tray.map { it.id }.distinct().size == tray.size) {
            "tray item ids must be distinct"
        }
        val boardIds = boardItems.mapTo(HashSet()) { it.id }
        require(tray.none { it.id in boardIds }) {
            "an item cannot be on the board and in the tray at the same time"
        }
        require(tray.size <= TrayTriplesRules.TRAY_CAPACITY) {
            "tray exceeds capacity ${TrayTriplesRules.TRAY_CAPACITY}"
        }
    }
}
