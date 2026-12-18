package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.DistanceConstraint
import com.thedirepack.shittygameapp.core.DistanceConstraints
import com.thedirepack.shittygameapp.core.MovingPoint
import com.thedirepack.shittygameapp.core.Outcome

/** One physics advance: the next state plus the change records observed during the tick. */
internal data class RopeAdvance(
    val state: RopeReleaseState,
    val changes: List<RopeReleaseChange>,
)

/**
 * Minimal fixed-step point-payload physics for `rope_release`.
 *
 * Per tick, in stable order:
 *  1. buoyancy is evaluated against the pre-move payload center, then gravity is
 *     applied to the vertical velocity (minus the bubble lift) and both components
 *     are clamped to the world speed cap,
 *  2. remaining tethers project the proposed position and outward velocity,
 *  3. horizontal and vertical barrier sweeps clamp movement and zero blocked velocity,
 *  4. when active tethers and a barrier conflict in the same tick, bounded re-projection
 *     passes resolve tether stretch against barriers, falling back to `(before.x, before.y)`
 *     with zero velocity if still wedged past tolerance,
 *  5. uncollected collectibles in reach are absorbed once in stable list order,
 *  6. capture is checked first (win takes precedence), then spike hazards, out-of-bounds,
 *     rest, and the flight budget.
 */
internal object RopePhysics {

    private const val TETHER_REPROJECTION_PASSES = 2
    private const val TETHER_TOLERANCE_MICROS = 2.0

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
        val recordedContacts = HashSet<Pair<String, RopeContactAxis>>()

        // Buoyancy is a pure function of the pre-move position, so replay is exact.
        val lift = bubbleLift(world, before.x, before.y)
        var vx = clampSpeed(before.vx, world.maxSpeed)
        var vy = clampSpeed(before.vy + tickDelta(world.gravityPerSecond) - lift, world.maxSpeed)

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

        fun applySweeps(targetX: Long, targetY: Long) {
            val dx = targetX - x
            if (dx != 0L) {
                val sweep = sweepX(x, dx, y, world)
                x = sweep.position
                val barrier = sweep.barrier
                if (barrier != null) {
                    vx = 0L
                    if (recordedContacts.add(barrier.id to RopeContactAxis.HORIZONTAL)) {
                        changes += RopeReleaseChange.BarrierContact(barrier.id, RopeContactAxis.HORIZONTAL, tick)
                    }
                }
            }
            val dy = targetY - y
            if (dy != 0L) {
                val sweep = sweepY(y, dy, x, world)
                y = sweep.position
                val barrier = sweep.barrier
                if (barrier != null) {
                    vy = 0L
                    if (recordedContacts.add(barrier.id to RopeContactAxis.VERTICAL)) {
                        changes += RopeReleaseChange.BarrierContact(barrier.id, RopeContactAxis.VERTICAL, tick)
                    }
                }
            }
        }

        applySweeps(resolved.x, resolved.y)

        if (constraints.isNotEmpty() && (x != resolved.x || y != resolved.y)) {
            repeat(TETHER_REPROJECTION_PASSES) {
                val reprojected = DistanceConstraints.resolve(MovingPoint(x, y, vx, vy), constraints)
                vx = reprojected.vx
                vy = reprojected.vy
                applySweeps(reprojected.x, reprojected.y)
            }
            if (tetherViolated(x, y, constraints)) {
                x = before.x
                y = before.y
                vx = 0L
                vy = 0L
            }
        }

        var collectedIds = state.collectedIds
        for (collectible in world.collectibles) {
            if (collectible.id in collectedIds) continue
            val dxC = x.toDouble() - collectible.x.toDouble()
            val dyC = y.toDouble() - collectible.y.toDouble()
            val reach = world.payloadRadius.toDouble() + collectible.radius.toDouble()
            if (dxC * dxC + dyC * dyC <= reach * reach) {
                collectedIds = collectedIds + collectible.id
                changes += RopeReleaseChange.CollectibleCollected(
                    collectibleId = collectible.id,
                    tick = tick,
                    collectedCount = collectedIds.size,
                )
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
                collectedIds = collectedIds,
            )
            return RopeAdvance(
                next,
                changes + RopeReleaseChange.PayloadCaptured(receiver.id, tick, flight),
            )
        }

        val spike = spikedBy(world, x, y)
        if (spike != null) {
            val payload = before.copy(x = x, y = y, vx = vx, vy = vy)
            val next = state.copy(
                payload = payload,
                joints = joints,
                ticksElapsed = tick,
                flightTicks = flight,
                restTicks = 0,
                outcome = Outcome.LOST,
                terminalReason = RopeLossReason.SPIKED,
                collectedIds = collectedIds,
            )
            return RopeAdvance(
                next,
                changes + RopeReleaseChange.PayloadLost(RopeLossReason.SPIKED, tick, flight),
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
                collectedIds = collectedIds,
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
                joints = joints,
                ticksElapsed = tick,
                flightTicks = flight,
                restTicks = restTicks,
                outcome = Outcome.LOST,
                terminalReason = RopeLossReason.RESTING,
                collectedIds = collectedIds,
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
                joints = joints,
                ticksElapsed = tick,
                flightTicks = flight,
                restTicks = restTicks,
                outcome = Outcome.LOST,
                terminalReason = RopeLossReason.FLIGHT_LIMIT,
                collectedIds = collectedIds,
            )
            return RopeAdvance(
                next,
                changes + RopeReleaseChange.PayloadLost(RopeLossReason.FLIGHT_LIMIT, tick, flight),
            )
        }

        val payload = before.copy(x = x, y = y, vx = vx, vy = vy)
        return RopeAdvance(
            state.copy(
                payload = payload,
                joints = joints,
                ticksElapsed = tick,
                flightTicks = flight,
                restTicks = restTicks,
                collectedIds = collectedIds,
            ),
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

    /** Total per-tick lift of every bubble containing the payload center. */
    private fun bubbleLift(world: RopeWorld, x: Long, y: Long): Long =
        world.bubbles.filter { it.contains(x, y) }.sumOf { tickDelta(it.liftPerSecond) }

    /** First spike hazard containing the payload center, in stable list order. */
    private fun spikedBy(world: RopeWorld, x: Long, y: Long): RopeSpike? =
        world.spikes.firstOrNull { it.contains(x, y) }

    private fun tetherViolated(x: Long, y: Long, constraints: List<DistanceConstraint>): Boolean =
        constraints.any { c ->
            val distance = StrictMath.hypot(x.toDouble() - c.x.toDouble(), y.toDouble() - c.y.toDouble())
            distance > c.maxDistance.toDouble() + TETHER_TOLERANCE_MICROS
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
