package com.thedirepack.shittygameapp.modes.gatebattle

import java.util.Random

/** Deterministic arena generator producing Mob Control style multiplier-gate corridors. */
object CrowdArenaGenerator {

    fun generate(seed: Long, levelIndex: Int): CrowdArenaState {
        require(levelIndex >= 0)
        val rng = Random(seed xor (levelIndex.toLong() * -0x61c8864680b583ebL))
        val winRight = rng.nextBoolean()
        val winRange = if (winRight) 0.54 to 0.94 else 0.06 to 0.46
        val altRange = if (winRight) 0.06 to 0.46 else 0.54 to 0.94

        val gates = buildList {
            // Stacked multiplier gates on the winning side (like Mob Control's x2 chain).
            add(CrowdArenaGate("g_w1", winRange.first, winRange.second, 0.68, GateOperation.Multiply(2)))
            add(CrowdArenaGate("g_w2", winRange.first, winRange.second, 0.52, GateOperation.Multiply(2)))
            if (levelIndex >= 1) {
                add(CrowdArenaGate("g_w3", winRange.first, winRange.second, 0.38, GateOperation.Add(2)))
            }
            // Contrast gates on the alternate side.
            add(CrowdArenaGate("g_a1", altRange.first, altRange.second, 0.68, GateOperation.Add(1)))
            add(CrowdArenaGate("g_a2", altRange.first, altRange.second, 0.48, GateOperation.Divide(2)))
        }

        val dividers = listOf(CrowdArenaDivider(x = 0.50, minY = 0.35, maxY = 0.74))
        val barrierThreshold = 24 + minOf(levelIndex * 6, 36)
        val targetHealth = 48 + minOf(levelIndex * 14, 90)
        val ammo = 55 + minOf(levelIndex * 5, 30)

        val config = CrowdArenaConfig(
            gates = gates,
            dividers = dividers,
            fireIntervalTicks = 5,
            unitSpeed = 0.0085,
            barrierInitialY = 0.26,
            towerY = 0.11,
            barrierThreshold = barrierThreshold,
            targetHealth = targetHealth,
            ammunition = ammo,
        )
        return CrowdArenaState(config = config)
    }
}
