package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable `rope_release` state. World, joints and payload form one snapshot;
 * every accepted dispatch or step produces a fresh value and previous snapshots
 * stay valid. Restoring passes a snapshot back verbatim, preserving ticksElapsed,
 * flightTicks, restTicks and any terminal outcome exactly.
 */
data class RopeReleaseState(
    val world: RopeWorld,
    val joints: List<RopeJoint>,
    val payload: RopePayload,
    val flightTicks: Int = 0,
    val restTicks: Int = 0,
    val ticksElapsed: Int = 0,
    override val outcome: Outcome = Outcome.RUNNING,
    val terminalReason: RopeLossReason? = null,
    val collectedIds: Set<String> = emptySet(),
) : ModeState {
    init {
        require(joints.isNotEmpty()) { "at least one joint is required" }
        require(joints.size == joints.map { it.id }.toSet().size) { "duplicate joint id" }
        val anchorIds = world.anchors.map { it.id }.toSet()
        require(joints.all { it.anchorId in anchorIds }) { "joint references unknown anchor" }
        val collectibleIds = world.collectibles.map { it.id }.toSet()
        require(collectedIds.all { it in collectibleIds }) { "collectedIds references unknown collectible" }
        require(ticksElapsed >= 0 && flightTicks >= 0 && restTicks >= 0) {
            "tick counters must be non-negative"
        }
        require((outcome == Outcome.LOST) == (terminalReason != null)) {
            "loss reason must match a lost outcome"
        }
        when (payload.phase) {
            RopePayloadPhase.SUSPENDED -> {
                require(joints.any { !it.cut }) { "suspended payload needs an uncut joint" }
                require(outcome == Outcome.RUNNING) { "suspended payload must be running" }
            }
            RopePayloadPhase.FALLING -> {
                require(joints.all { it.cut }) { "falling payload needs every joint cut" }
                require(
                    outcome == Outcome.RUNNING ||
                        terminalReason == RopeLossReason.RESTING ||
                        terminalReason == RopeLossReason.FLIGHT_LIMIT ||
                        terminalReason == RopeLossReason.SPIKED,
                ) { "falling payload outcome mismatch" }
            }
            RopePayloadPhase.CAPTURED -> {
                require(outcome == Outcome.WON && terminalReason == null) {
                    "captured payload must be a won outcome"
                }
            }
            RopePayloadPhase.GONE -> {
                require(outcome == Outcome.LOST && terminalReason == RopeLossReason.OUT_OF_BOUNDS) {
                    "gone payload must be lost out of bounds"
                }
            }
        }
    }
}
