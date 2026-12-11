package com.thedirepack.shittygameapp.core

data class CellRemoval(
    val position: GridPosition,
    val color: ColorId,
    val sourceId: String,
)
