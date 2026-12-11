package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameLevel

/** Shared builders for hand-authored rope_release test worlds and states. */
internal object RopeFixtures {

    fun defaultBounds(): RopeBounds = RopeBounds(0L, 0L, units(100), units(160))

    /** Receiver parked in a corner far from the default drop line, for loss-path tests. */
    fun offPathReceiver(): RopeReceiver = RopeReceiver("receiver", 0L, 0L, units(5), units(5))

    fun world(
        receiver: RopeReceiver = offPathReceiver(),
        barriers: List<RopeBarrier> = emptyList(),
        bounds: RopeBounds = defaultBounds(),
        gravityPerSecond: Long = units(30),
        maxSpeed: Long = units(60),
        payloadRadius: Long = units(3),
        maxFlightTicks: Int = MAX_FLIGHT_TICKS,
        restTickLimit: Int = REST_TICK_LIMIT,
    ): RopeWorld = RopeWorld(
        bounds = bounds,
        gravityPerSecond = gravityPerSecond,
        maxSpeed = maxSpeed,
        payloadRadius = payloadRadius,
        barriers = barriers,
        receiver = receiver,
        maxFlightTicks = maxFlightTicks,
        restTickLimit = restTickLimit,
    )

    /** Anchors a0.. and joints j1.. aligned above the payload spawn. */
    fun suspension(jointIds: List<String>): Pair<List<RopeAnchor>, List<RopeJoint>> {
        val anchors = jointIds.mapIndexed { index, _ ->
            RopeAnchor("a$index", units(50), units(6) + index * units(2))
        }
        val joints = jointIds.mapIndexed { index, id -> RopeJoint(id, "a$index") }
        return anchors to joints
    }

    fun suspendedState(
        world: RopeWorld,
        x: Long = units(50),
        y: Long = units(20),
        jointIds: List<String> = listOf("j1"),
    ): RopeReleaseState {
        val (anchors, joints) = suspension(jointIds)
        return RopeReleaseState(
            world = world.copy(anchors = anchors),
            joints = joints,
            payload = RopePayload(x, y),
        )
    }

    fun fallingState(
        world: RopeWorld,
        x: Long = units(50),
        y: Long = units(20),
        vx: Long = 0L,
        vy: Long = 0L,
        jointIds: List<String> = listOf("j1"),
    ): RopeReleaseState {
        val (anchors, joints) = suspension(jointIds)
        return RopeReleaseState(
            world = world.copy(anchors = anchors),
            joints = joints.map { it.copy(cut = true) },
            payload = RopePayload(x, y, vx, vy, RopePayloadPhase.FALLING),
        )
    }

    fun controllerFor(state: RopeReleaseState): RopeReleaseController {
        val level = GameLevel<RopeReleaseState, RopeReleaseAction>(
            gameId = RopeReleaseMode.GAME_ID,
            rulesVersion = RopeReleaseMode.RULES_VERSION,
            generatorId = "rope_release",
            generatorVersion = RopeReleaseGenerator.GENERATOR_VERSION,
            seed = 0L,
            levelIndex = 0,
            initialState = state,
            witness = emptyList(),
        )
        return RopeReleaseController(level)
    }
}
