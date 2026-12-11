package com.thedirepack.shittygameapp.modes.gatebattle

/**
 * A selectable arithmetic gate. Ids are stable within a level: witnesses,
 * track assignments, and change records all reference the gate by id.
 */
data class GateDef(
    val id: String,
    val operation: GateOperation,
) {
    init {
        require(id.isNotBlank()) { "gate id must not be blank" }
    }
}
