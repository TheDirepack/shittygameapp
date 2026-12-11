package com.thedirepack.shittygameapp.core

data class SourceContainer(
    val id: String,
    val color: ColorId,
    val quota: Int,
) {
    init {
        require(id.isNotBlank())
        require(quota > 0)
    }
}
