package com.thedirepack.shittygameapp.modes.gatebattle

/**
 * Arithmetic modifier a gate applies to an in-flight group's integer strength.
 *
 * All operations use exact integer arithmetic; the only rounding step in the
 * rules is truncating integer division (toward zero, Kotlin `/` semantics).
 * Operand bounds keep every intermediate result far inside the `Int` range
 * for any legal state (strengths are always clamped to the level cap first).
 */
sealed interface GateOperation {
    /** Adds a fixed delta; negative deltas are allowed and can dissolve a group. */
    data class Add(val delta: Int) : GateOperation {
        init {
            require(delta in MIN_OPERAND..MAX_OPERAND) { "delta out of range: $delta" }
        }
    }

    /** Multiplies by a non-negative factor; the result is clamped to the strength cap. */
    data class Multiply(val factor: Int) : GateOperation {
        init {
            require(factor in 0..MAX_OPERAND) { "factor out of range: $factor" }
        }
    }

    /** Divides by a positive divisor, truncating toward zero (the defined rounding). */
    data class Divide(val divisor: Int) : GateOperation {
        init {
            require(divisor in 1..MAX_OPERAND) { "divisor out of range: $divisor" }
        }
    }

    companion object {
        const val MIN_OPERAND: Int = -1_000
        const val MAX_OPERAND: Int = 1_000
    }
}
