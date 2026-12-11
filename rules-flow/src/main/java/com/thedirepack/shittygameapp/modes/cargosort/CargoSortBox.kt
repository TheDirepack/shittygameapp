package com.thedirepack.shittygameapp.modes.cargosort

/**
 * A single cargo box in flight on the loop. The [id] is minted from the state's box
 * counter at release time and never reused, so the canonical transport mechanic can
 * track the box across ticks and restored runs keep box identity stable.
 */
data class CargoSortBox(
    val id: String,
    val color: Int,
)