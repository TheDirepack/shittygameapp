package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.DistanceConstraint
import com.thedirepack.shittygameapp.core.DistanceConstraints
import com.thedirepack.shittygameapp.core.MovingPoint

/** One physics advance: the next state plus the change records observed during the tick. */
internal data class RopeAdvance(
    val state: RopeReleaseState,
    val changes: List<RopeReleaseChange>,
)

/**
 * Minimal fixed-step point-payload physics for `rope_release`.
 *
 * Per tick, in stable order:
 *  1. gravity is applied to the vertical velocity and both components are clamped
 *     to the world speed cap (the per-tick movement therefore never exceeds
 *     `maxSpeed / TICK_DENOMINATOR`, so axis sweeps cannot tunnel through barriers
 *     of at least that thickness),
 *  2. remaining tethers project the proposed position and outward velocity,
 *  3. the horizontal sweep clamps against the nearest binding barrier face and
 *     zeroes the horizontal velocity, recording one HORIZONTAL contact,
 *  4. the vertical sweep does the same, recording one VERTICAL contact,
 *  5. capture is checked first so win takes precedence over any loss in the same
 *     tick, then out-of-bounds, then rest (motionless for `restTickLimit` ticks),
 *     then the flight budget.
 *
 * Tethers use bounded ordered projection. Barrier faces are inclusive rectangles
 * expanded by the payload radius. A barrier may limit the projected movement.
 */
internal object RopePhysics {

    fun advance(state: RopeReleaseState): RopeAdvance {
        val world = state.world
        val before = state.payload
        require(before.phase in listOf(RopePayloadPhase.FALLING, RopePayloadPhase.SUSPENDED) && state.outcome == Outcome.RUNNING) {
            "advance requires a running payload"
        }

        val tick = state.ticksElapsed + 1
        val suspended = before.phase == RopePayloadPhase.SUSPENDED
        val flight = state.flightTicks + if (suspended) 0 else 1
        val changes = ArrayList<RopeReleaseChange>()

        var vx = clampSpeed(before.vx, world.maxSpeed)
        var vy = clampSpeed(before.vy + tickDelta(world.gravityPerSecond), world.maxSpeed)

        var x = before.x
        var y = before.y

        val anchors = world.anchors.associateBy { it.id }
        val joints = state.joints.map { joint ->
            val anchor = anchors.getValue(joint.anchorId)
            if (joint.length != null) joint else joint.copy(
                length = DistanceConstraints.distance(before.x, before.y, anchor.x, anchor.y),
            )
        }
        val constraints = joints.filterNot { it.cut }.map { joint ->
            val anchor = anchors.getValue(joint.anchorId)
            DistanceConstraint(anchor.x, anchor.y, requireNotNull(joint.length))
        }
        val resolved = DistanceConstraints.resolve(
            MovingPoint(x + tickDelta(vx), y + tickDelta(vy), vx, vy), constraints,
        )
        vx = resolved.vx
        vy = resolved.vy
        val dx = resolved.x - x
        if (dx != 0L) {
            val sweep = sweepX(x, dx, y, world)
            x = sweep.position
            val barrier = sweep.barrier
            if (barrier != null) {
                vx = 0L
                changes += RopeReleaseChange.BarrierContact(barrier.id, RopeContactAxis.HORIZONTAL, tick)
            }
        }
        val dy = resolved.y - y
        if (dy != 0L) {
            val sweep = sweepY(y, dy, x, world)
            y = sweep.position
            val barrier = sweep.barrier
            if (barrier != null) {
                vy = 0L
                changes += RopeReleaseChange.BarrierContact(barrier.id, RopeContactAxis.VERTICAL, tick)
            }
        }

        val receiver = world.receiver
        if (x >= receiver.minX && x <= receiver.maxX && y >= receiver.minY && y <= receiver.maxY) {
            val payload = before.copy(x = x, y = y, vx = vx, vy = vy, phase = RopePayloadPhase.CAPTURED)
            val next = state.copy(
                payload = payload,
                joints = joints,
                ticksElapsed = tick,
                flightTicks = flight,
                restTicks = 0,
                outcome = Outcome.WON,
                terminalReason = null,
            )
            return RopeAdvance(
                next,
                changes + RopeReleaseChange.PayloadCaptured(receiver.id, tick, flight),
            )
        }

        val bounds = world.bounds
        if (x < bounds.minX || x > bounds.maxX || y < bounds.minY || y > bounds.maxY) {
            val payload = before.copy(x = x, y = y, vx = vx, vy = vy, phase = RopePayloadPhase.GONE)
            val next = state.copy(
                payload = payload,
                joints = joints,
                ticksElapsed = tick,
                flightTicks = flight,
                restTicks = 0,
                outcome = Outcome.LOST,
                terminalReason = RopeLossReason.OUT_OF_BOUNDS,
            )
            return RopeAdvance(
                next,
                changes + RopeReleaseChange.PayloadLost(RopeLossReason.OUT_OF_BOUNDS, tick, flight),
            )
        }

        val resting = x == before.x && y == before.y && vx == 0L && vy == 0L
        val restTicks = if (resting) state.restTicks + 1 else 0
        if (!suspended && resting && restTicks >= world.restTickLimit) {
            val payload = before.copy(x = x, y = y, vx = vx, vy = vy)
            val next = state.copy(
                payload = payload,
                ticksElapsed = tick,
                flightTicks = flight,
                restTicks = restTicks,
                outcome = Outcome.LOST,
                terminalReason = RopeLossReason.RESTING,
            )
            return RopeAdvance(
                next,
                changes + RopeReleaseChange.PayloadLost(RopeLossReason.RESTING, tick, flight),
            )
        }
        if (!suspended && flight >= world.maxFlightTicks) {
            val payload = before.copy(x = x, y = y, vx = vx, vy = vy)
            val next = state.copy(
                payload = payload,
                ticksElapsed = tick,
                flightTicks = flight,
                restTicks = restTicks,
                outcome = Outcome.LOST,
                terminalReason = RopeLossReason.FLIGHT_LIMIT,
            )
            return RopeAdvance(
                next,
                changes + RopeReleaseChange.PayloadLost(RopeLossReason.FLIGHT_LIMIT, tick, flight),
            )
        }

        val payload = before.copy(x = x, y = y, vx = vx, vy = vy)
        return RopeAdvance(
            state.copy(payload = payload, joints = joints, ticksElapsed = tick, flightTicks = flight, restTicks = restTicks),
            changes,
        )
    }

    /**
     * Replays ticks through [advance] until a terminal outcome or the flight budget
     * is exhausted. Used by generation to validate that an authored layout is
     * solvable before a witness is emitted; the controller replays the identical
     * sequence, so validation and witness replay agree tick for tick.
     */
    fun simulateToTerminal(start: RopeReleaseState): RopeReleaseState {
        require(start.payload.phase == RopePayloadPhase.FALLING && start.outcome == Outcome.RUNNING) {
            "simulation requires a falling, running payload"
        }
        var current = start
        val cap = start.world.maxFlightTicks + 1
        var guard = 0
        while (current.outcome == Outcome.RUNNING && guard < cap) {
            current = advance(current).state
            guard++
        }
        return current
    }

    private data class RopeSweep(val position: Long, val barrier: RopeBarrier?)

    /** Clamps horizontal movement against the nearest binding barrier face, if any. */
    private fun sweepX(pos: Long, delta: Long, y: Long, world: RopeWorld): RopeSweep {
        if (delta == 0L) return RopeSweep(pos, null)
        val radius = world.payloadRadius
        var limit = delta
        var hit: RopeBarrier? = null
        for (barrier in world.barriers) {
            if (y < barrier.minY - radius || y > barrier.maxY + radius) continue
            if (delta > 0L) {
                val face = barrier.minX - radius
                if (pos <= face && pos + delta >= face) {
                    val distance = face - pos
                    if (distance < limit) {
                        limit = distance
                        hit = barrier
                    }
                }
            } else {
                val face = barrier.maxX + radius
                if (pos >= face && pos + delta <= face) {
                    val distance = face - pos
                    if (distance > limit) {
                        limit = distance
                        hit = barrier
                    }
                }
            }
        }
        return RopeSweep(pos + limit, hit)
    }

    /** Clamps vertical movement against the nearest binding barrier face, if any. */
    private fun sweepY(pos: Long, delta: Long, x: Long, world: RopeWorld): RopeSweep {
        if (delta == 0L) return RopeSweep(pos, null)
        val radius = world.payloadRadius
        var limit = delta
        var hit: RopeBarrier? = null
        for (barrier in world.barriers) {
            if (x < barrier.minX - radius || x > barrier.maxX + radius) continue
            if (delta > 0L) {
                val face = barrier.minY - radius
                if (pos <= face && pos + delta >= face) {
                    val distance = face - pos
                    if (distance < limit) {
                        limit = distance
                        hit = barrier
                    }
                }
            } else {
                val face = barrier.maxY + radius
                if (pos >= face && pos + delta <= face) {
                    val distance = face - pos
                    if (distance > limit) {
                        limit = distance
                        hit = barrier
                    }
                }
            }
        }
        return RopeSweep(pos + limit, hit)
    }
}
