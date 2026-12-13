package com.thedirepack.shittygameapp.core

data class SourceContainer(
    val id: String,
    val color: ColorId,
    val quota: Int,
    val lane: Int = 0,
) {
    init {
        require(id.isNotBlank())
        require(quota > 0)
        require(lane >= 0)
    }
}
