package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.Outcome

/**
 * Win/loss evaluation. Win takes precedence over loss within the same step.
 *
 * Win: the target is empty, the queue is empty, and no blaster remains on the belt.
 * Loss requires all of:
 *  1. no win exists,
 *  2. no legal dispatch exists (queue empty or belt full), and
 *  3. no blaster currently on the belt can fire.
 *
 * A full belt whose blasters can still fire is not a loss, and neither is a no-fire
 * step while a legal dispatch remains.
 */
internal object PixelBlasterOutcome {
    fun hasLegalDispatch(state: PixelBlasterState): Boolean =
        state.queuedBlasters.isNotEmpty() && state.belt.any { it == null }

    /** A moving blaster can work if any lane contains an exposed matching pixel. */
    fun canFire(state: PixelBlasterState, blaster: Blaster): Boolean =
        (0 until state.target.width).any { lane ->
            LaneExposure.firstExposedInLane(
                state.target.pixels,
                state.target.width,
                state.target.height,
                lane,
                blaster.color,
            ) != null
        }

    fun evaluate(state: PixelBlasterState): Outcome {
        val pixels = state.target.pixels
        if (pixels.all { it == null } &&
            state.queuedBlasters.isEmpty() &&
            state.belt.all { it == null }
        ) {
            return Outcome.WON
        }
        if (hasLegalDispatch(state)) return Outcome.RUNNING
        if (state.belt.filterNotNull().any { blaster -> canFire(state, blaster) }) {
            return Outcome.RUNNING
        }
        return Outcome.LOST
    }
}
