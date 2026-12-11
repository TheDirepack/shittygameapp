package com.thedirepack.shittygameapp.modes.gatebattle

/**
 * Rule helper shared by the controller (live ticks) and the generator
 * (backward level construction) so both compute gate math identically.
 *
 * Definitions locked here:
 * - Gate order is slot order: a gate applies to a group exactly once, as the
 *   group leaves its slot. An empty slot is the identity (pass-through).
 * - Caps: after any operation the strength is clamped to `[0, cap]`.
 * - Rounding: the only rounding is truncating integer division toward zero.
 * - Zero-strength: a processed strength of `0` is the dissolve signal; the
 *   caller removes the group without damage. Strength never goes negative.
 */
internal object GateMath {
    /** Applies [gate] (or the identity for an empty slot) and clamps to `[0, cap]`. */
    fun process(strength: Int, gate: GateDef?, cap: Int): Int {
        require(cap >= 1) { "cap must be positive" }
        val raw = when (val operation = gate?.operation) {
            null -> strength
            is GateOperation.Add -> strength + operation.delta
            is GateOperation.Multiply -> strength * operation.factor
            is GateOperation.Divide -> strength / operation.divisor
        }
        return raw.coerceIn(0, cap)
    }
}
