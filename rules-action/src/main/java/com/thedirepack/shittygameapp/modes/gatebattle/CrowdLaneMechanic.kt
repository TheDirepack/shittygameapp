package com.thedirepack.shittygameapp.modes.gatebattle

/** A fixed gate on a lane. Groups apply its operation when leaving its stage. */
data class CrowdLaneGate(val lane: Int, val stage: Int, val operation: GateOperation)

data class CrowdLaneGroup(val id: Long, val lane: Int, val stage: Int, val strength: Int)

/** Immutable configuration shared by games that route crowds through arithmetic gates. */
data class CrowdLaneConfig(
    val lanes: Int,
    val stages: Int,
    val gates: List<CrowdLaneGate>,
    val baseStrength: Int,
    val strengthCap: Int,
    val fireInterval: Int,
    val barrierThreshold: Int,
    val targetHealth: Int,
    val ammunition: Int,
) {
    init {
        require(lanes in 1..64 && stages in 1..64)
        require(baseStrength in 1..GateBattleState.MAX_BASE_STRENGTH)
        require(strengthCap in baseStrength..GateBattleState.MAX_STRENGTH_CAP)
        require(fireInterval > 0 && barrierThreshold >= 0 && targetHealth > 0 && ammunition > 0)
        require(gates.all { it.lane in 0 until lanes && it.stage in 0 until stages })
        require(gates.map { it.lane to it.stage }.distinct().size == gates.size)
    }
}

enum class CrowdLaneOutcome { RUNNING, WON, LOST }

/** All runtime information, including held input and firing cadence, is restorable. */
data class CrowdLaneState(
    val lane: Int,
    val firing: Boolean,
    val cooldown: Int,
    val ammunition: Int,
    val nextGroupId: Long,
    val groups: List<CrowdLaneGroup>,
    val barrierProgress: Int,
    val targetHealth: Int,
    val outcome: CrowdLaneOutcome,
)

/** Fixed-step lane routing, independent of rendering and input coordinates. */
class CrowdLaneMechanic(val config: CrowdLaneConfig) {
    fun initialState(): CrowdLaneState = CrowdLaneState(
        lane = 0,
        firing = false,
        cooldown = 0,
        ammunition = config.ammunition,
        nextGroupId = 0,
        groups = emptyList(),
        barrierProgress = 0,
        targetHealth = config.targetHealth,
        outcome = CrowdLaneOutcome.RUNNING,
    )

    /** Invalid lanes and input after completion leave the state unchanged. */
    fun aim(state: CrowdLaneState, lane: Int): CrowdLaneState =
        if (state.outcome == CrowdLaneOutcome.RUNNING && lane in 0 until config.lanes) {
            state.copy(lane = lane)
        } else {
            state
        }

    fun setFiring(state: CrowdLaneState, firing: Boolean): CrowdLaneState =
        if (state.outcome == CrowdLaneOutcome.RUNNING) state.copy(firing = firing) else state

    /**
     * Existing groups move once in stable creation order, then a held trigger
     * emits at most one new group. Barrier units are consumed up to its
     * threshold; any remaining strength damages the target. Once open, the
     * barrier stays open. Victory takes precedence over ammunition exhaustion.
     */
    fun step(state: CrowdLaneState): CrowdLaneState {
        if (state.outcome != CrowdLaneOutcome.RUNNING) return state
        var barrier = state.barrierProgress
        var health = state.targetHealth
        val groups = mutableListOf<CrowdLaneGroup>()
        for (group in state.groups) {
            val operation = config.gates.firstOrNull { it.lane == group.lane && it.stage == group.stage }
            val strength = GateMath.process(group.strength, operation?.let { GateDef("fixed", it.operation) }, config.strengthCap)
            if (strength == 0) continue
            if (group.stage + 1 < config.stages) {
                groups += group.copy(stage = group.stage + 1, strength = strength)
            } else {
                val absorbed = minOf(strength, config.barrierThreshold - barrier)
                barrier += absorbed
                health = (health.toLong() - (strength - absorbed)).coerceAtLeast(0).toInt()
            }
        }

        var ammunition = state.ammunition
        var nextId = state.nextGroupId
        var cooldown = (state.cooldown - 1).coerceAtLeast(0)
        if (health > 0 && state.firing && cooldown == 0 && ammunition > 0) {
            groups += CrowdLaneGroup(nextId, state.lane, 0, config.baseStrength)
            nextId += 1
            ammunition -= 1
            cooldown = config.fireInterval
        }
        val outcome = when {
            health == 0 -> CrowdLaneOutcome.WON
            ammunition == 0 && groups.isEmpty() -> CrowdLaneOutcome.LOST
            else -> CrowdLaneOutcome.RUNNING
        }
        return state.copy(
            cooldown = cooldown,
            ammunition = ammunition,
            nextGroupId = nextId,
            groups = if (outcome == CrowdLaneOutcome.WON) emptyList() else groups.toList(),
            barrierProgress = barrier,
            targetHealth = health,
            outcome = outcome,
        )
    }
}
