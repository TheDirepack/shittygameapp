package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/** Physical horizontal gate in normalized arena coordinates (`x, y in 0.0..1.0`). */
data class CrowdArenaGate(
    val id: String,
    val minX: Double,
    val maxX: Double,
    val y: Double,
    val operation: GateOperation,
) {
    init {
        require(id.isNotBlank())
        require(minX in 0.0..1.0 && maxX in 0.0..1.0 && minX < maxX)
        require(y in 0.0..1.0)
    }
}

/** Vertical wall divider separating corridor sides. */
data class CrowdArenaDivider(
    val x: Double,
    val minY: Double,
    val maxY: Double,
) {
    init {
        require(x in 0.0..1.0 && minY in 0.0..1.0 && maxY in 0.0..1.0 && minY < maxY)
    }
}

/** One active runner unit in the continuous crowd arena. */
data class CrowdArenaUnit(
    val id: Long,
    val x: Double,
    val y: Double,
    val passedGateIds: Set<String> = emptySet(),
)

data class CrowdArenaConfig(
    val gates: List<CrowdArenaGate>,
    val dividers: List<CrowdArenaDivider>,
    val fireIntervalTicks: Int = 5,
    val unitSpeed: Double = 0.0085,
    val barrierInitialY: Double = 0.28,
    val towerY: Double = 0.11,
    val barrierThreshold: Int = 30,
    val targetHealth: Int = 60,
    val ammunition: Int = 60,
    val maxActiveUnits: Int = 180,
) {
    init {
        require(fireIntervalTicks > 0 && unitSpeed > 0.0)
        require(towerY in 0.02..0.4 && barrierInitialY in towerY..0.6)
        require(barrierThreshold >= 0 && targetHealth > 0 && ammunition > 0 && maxActiveUnits >= 10)
    }
}

data class CrowdArenaState(
    val config: CrowdArenaConfig,
    val cannonX: Double = 0.5,
    val firing: Boolean = false,
    val cooldown: Int = 0,
    val ammunition: Int = config.ammunition,
    val nextUnitId: Long = 1L,
    val units: List<CrowdArenaUnit> = emptyList(),
    val barrierY: Double = config.barrierInitialY,
    val barrierProgress: Int = 0,
    val targetHealth: Int = config.targetHealth,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    val barrierOpen: Boolean get() = barrierProgress >= config.barrierThreshold
}

/**
 * Deterministic 60fps continuous 2D crowd-and-gate simulation.
 * Units stream upward from a movable horizontal cannon, multiply at gates,
 * push a physical barrier until it breaches and slides into the tower, and
 * damage the tower on impact.
 */
object CrowdArenaMechanic {
    const val CANNON_Y: Double = 0.88
    private const val MIN_CANNON_X = 0.10
    private const val MAX_CANNON_X = 0.90

    fun aim(state: CrowdArenaState, x: Double): CrowdArenaState {
        if (state.outcome != Outcome.RUNNING || !x.isFinite()) return state
        return state.copy(cannonX = x.coerceIn(MIN_CANNON_X, MAX_CANNON_X))
    }

    fun setFiring(state: CrowdArenaState, firing: Boolean): CrowdArenaState {
        if (state.outcome != Outcome.RUNNING) return state
        return state.copy(firing = firing)
    }

    fun step(state: CrowdArenaState): CrowdArenaState {
        if (state.outcome != Outcome.RUNNING) return state
        val cfg = state.config
        var nextId = state.nextUnitId
        var barrierProgress = state.barrierProgress
        var barrierY = state.barrierY
        var health = state.targetHealth
        val surviving = ArrayList<CrowdArenaUnit>(state.units.size + 8)

        if (barrierProgress >= cfg.barrierThreshold && barrierY > cfg.towerY) {
            barrierY = (barrierY - cfg.unitSpeed * 0.55).coerceAtLeast(cfg.towerY)
        }

        for (unit in state.units) {
            val prevY = unit.y
            val nextY = prevY - cfg.unitSpeed
            var nextX = unit.x
            if (nextY < cfg.barrierInitialY + 0.08) {
                // Gently funnel crowd toward the tower center once past the gates.
                nextX += (0.5 - nextX) * 0.04
            }

            // Check gate crossing (at most once per gate id).
            var passed = unit.passedGateIds
            var survived = true
            val spawned = ArrayList<CrowdArenaUnit>()
            for (gate in cfg.gates) {
                if (gate.id in passed) continue
                if (prevY >= gate.y && nextY <= gate.y && nextX in gate.minX..gate.maxX) {
                    passed = passed + gate.id
                    when (val op = gate.operation) {
                        is GateOperation.Multiply -> {
                            val extras = (op.factor - 1).coerceAtLeast(0)
                            if (op.factor == 0) {
                                survived = false
                            } else {
                                repeat(extras) { idx ->
                                    if (surviving.size + spawned.size < cfg.maxActiveUnits) {
                                        val span = (gate.maxX - gate.minX - 0.06).coerceAtLeast(0.02)
                                        val offset = (((nextId + idx) % 7L) / 6.0) * span
                                        val sx = (gate.minX + 0.03 + offset).coerceIn(gate.minX + 0.02, gate.maxX - 0.02)
                                        spawned += CrowdArenaUnit(nextId++, sx, nextY, passed)
                                    }
                                }
                            }
                        }
                        is GateOperation.Add -> {
                            if (op.delta > 0) {
                                repeat(op.delta) { idx ->
                                    if (surviving.size + spawned.size < cfg.maxActiveUnits) {
                                        val span = (gate.maxX - gate.minX - 0.06).coerceAtLeast(0.02)
                                        val offset = (((nextId + idx) % 7L) / 6.0) * span
                                        val sx = (gate.minX + 0.03 + offset).coerceIn(gate.minX + 0.02, gate.maxX - 0.02)
                                        spawned += CrowdArenaUnit(nextId++, sx, nextY, passed)
                                    }
                                }
                            } else if (op.delta < 0 && unit.id % 2L == 0L) {
                                survived = false
                            }
                        }
                        is GateOperation.Divide -> {
                            if (op.divisor > 1 && unit.id % op.divisor.toLong() != 0L) {
                                survived = false
                            }
                        }
                    }
                    if (!survived) break
                }
            }
            if (!survived) continue

            val candidates = ArrayList<CrowdArenaUnit>(1 + spawned.size)
            candidates += unit.copy(x = nextX, y = nextY, passedGateIds = passed)
            candidates += spawned

            for (c in candidates) {
                if (barrierProgress < cfg.barrierThreshold && c.y <= barrierY) {
                    barrierProgress += 1
                    continue
                }
                if (c.y <= cfg.towerY) {
                    if (health > 0) health -= 1
                    continue
                }
                if (surviving.size < cfg.maxActiveUnits) {
                    surviving += c
                }
            }
        }

        var ammo = state.ammunition
        var cooldown = (state.cooldown - 1).coerceAtLeast(0)
        if (health > 0 && state.firing && cooldown == 0 && ammo > 0) {
            val jitter = ((nextId % 5L) - 2L) * 0.008
            val sx = (state.cannonX + jitter).coerceIn(0.06, 0.94)
            surviving += CrowdArenaUnit(nextId++, sx, CANNON_Y - 0.03)
            ammo -= 1
            cooldown = cfg.fireIntervalTicks
        }

        val outcome = when {
            health == 0 -> Outcome.WON
            ammo == 0 && surviving.isEmpty() -> Outcome.LOST
            else -> Outcome.RUNNING
        }

        return state.copy(
            cooldown = cooldown,
            ammunition = ammo,
            nextUnitId = nextId,
            units = if (outcome == Outcome.WON) emptyList() else surviving,
            barrierY = barrierY,
            barrierProgress = barrierProgress,
            targetHealth = health,
            outcome = outcome,
        )
    }
}
