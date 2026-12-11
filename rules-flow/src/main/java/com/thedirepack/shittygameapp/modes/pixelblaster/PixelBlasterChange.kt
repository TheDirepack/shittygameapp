package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome

/** Stable change records emitted by a pixel_blaster step, in application order. */
sealed interface PixelBlasterChange {
    /** The belt loop advanced one slot (every blaster shifted one slot toward index 0, slot 0 wrapped to the end). */
    data object BeltAdvanced : PixelBlasterChange

    /** A shot removed one pixel. Ammo is consumed only on an actual hit. */
    data class TargetHit(
        val blasterId: String,
        val position: GridPosition,
        val color: ColorId,
        val remainingAmmo: Int,
    ) : PixelBlasterChange

    /** A blaster reached zero ammo and was removed from the belt. */
    data class BlasterExhausted(
        val blasterId: String,
        val color: ColorId,
    ) : PixelBlasterChange

    /** The run outcome changed as a result of this step. */
    data class OutcomeChanged(val outcome: Outcome) : PixelBlasterChange
}
