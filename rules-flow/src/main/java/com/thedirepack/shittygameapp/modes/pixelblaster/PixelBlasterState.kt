package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid

/**
 * Immutable state of a pixel_blaster run.
 *
 * [belt] is the continuous loop: one slot per target column (lane). Slot index is the
 * fired lane. Slot 0 is the front of the belt; every logical step shifts every blaster
 * one slot toward index 0 and wraps slot 0 around to the last slot, so a blaster
 * eventually passes through every lane. Newly dispatched blasters enter the lowest
 * free slot. A blaster rides the belt until its ammo is exhausted.
 */
data class PixelBlasterState(
    val target: PixelGrid,
    val queuedBlasters: List<Blaster>,
    val belt: List<Blaster?>,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(belt.size == target.width) { "belt must have exactly one slot per lane (column)" }
        val queuedIds = queuedBlasters.map { it.id }
        require(queuedIds.distinct().size == queuedIds.size) { "queued blaster ids must be unique" }
        val beltIds = belt.filterNotNull().map { it.id }
        require(beltIds.distinct().size == beltIds.size) { "belt blaster ids must be unique" }
        require(beltIds.none { it in queuedIds.toSet() }) { "a blaster may not be queued and on the belt" }
    }
}
