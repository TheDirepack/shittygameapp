package com.thedirepack.shittygameapp.modes.cargosort

/**
 * A fixed receiving box on the loop. Cargo of [color] that arrives at [slot] is consumed
 * while [demand] minus [delivered] is still positive, exactly once per box.
 *
 * [demand] and [slot] never change; [delivered] counts accepted deliveries and is the only
 * mutable part of a receiver. Remaining demand is therefore always
 * `demand - delivered` (see [CargoSortRules.remainingDemand]).
 */
data class CargoSortReceiver(
    val id: String,
    val slot: Int,
    val color: Int,
    val demand: Int,
    val delivered: Int = 0,
)
