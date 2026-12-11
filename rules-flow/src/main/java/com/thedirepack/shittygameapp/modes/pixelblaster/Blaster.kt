package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.ColorId

/** A colored blaster with finite ammo riding the belt. */
data class Blaster(
    val id: String,
    val color: ColorId,
    val ammo: Int,
) {
    init {
        require(id.isNotBlank()) { "blaster id must not be blank" }
        require(ammo > 0) { "ammo must be positive" }
    }
}
