package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.PixelGrid

/**
 * Advances the belt by one slot and fires every occupied slot once, in stable slot
 * order. The belt advances first: slot 1 moves to slot 0, slot 0 wraps to the last
 * slot, and so on, so every blaster eventually passes through every lane.
 *
 * Each occupied slot then fires at the first exposed matching pixel in its lane
 * (top to bottom). Exposure is recomputed from the pixels left by earlier fires in
 * this same step, so a hit can expose a pixel for a later slot, and no pixel is ever
 * hit twice (a removed pixel is empty for the rest of the step). Ammo is consumed
 * only on an actual hit; a blaster whose ammo reaches zero is removed from the belt.
 *
 * A terminal state is returned unchanged. The outcome is re-evaluated after all fires.
 */
internal object PixelBlasterStepResolver {
    fun resolve(state: PixelBlasterState): GameStepResult<PixelBlasterState, PixelBlasterChange> {
        val width = state.target.width
        val height = state.target.height
        val changes = mutableListOf<PixelBlasterChange>()
        changes += PixelBlasterChange.BeltAdvanced

        // Belt advance: slot i+1 -> slot i, slot 0 wraps to the last slot.
        val rotated = if (state.belt.isEmpty()) state.belt else state.belt.drop(1) + state.belt.first()
        val belt = rotated.toMutableList()
        val pixels = state.target.pixels.toMutableList()

        for (slot in belt.indices) {
            val blaster = belt[slot] ?: continue
            val target = LaneExposure.firstExposedInLane(pixels, width, height, slot, blaster.color)
                ?: continue
            pixels[target.row * width + slot] = null
            val remainingAmmo = blaster.ammo - 1
            changes += PixelBlasterChange.TargetHit(blaster.id, target, blaster.color, remainingAmmo)
            if (remainingAmmo == 0) {
                belt[slot] = null
                changes += PixelBlasterChange.BlasterExhausted(blaster.id, blaster.color)
            } else {
                belt[slot] = blaster.copy(ammo = remainingAmmo)
            }
        }

        var next = state.copy(
            target = PixelGrid(width, height, pixels.toList()),
            belt = belt.toList(),
        )
        val outcome = PixelBlasterOutcome.evaluate(next)
        if (outcome != state.outcome) {
            next = next.copy(outcome = outcome)
            changes += PixelBlasterChange.OutcomeChanged(outcome)
        }
        return GameStepResult(next, changes)
    }
}
