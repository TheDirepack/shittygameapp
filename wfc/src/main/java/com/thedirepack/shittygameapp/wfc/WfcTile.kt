package com.thedirepack.shittygameapp.wfc

import com.thedirepack.shittygameapp.core.ColorId

data class WfcTile(
    val id: String,
    val color: ColorId?,
    val weight: Double = 1.0,
) {
    init {
        require(id.isNotBlank())
        require(weight > 0.0 && weight.isFinite())
    }
}
