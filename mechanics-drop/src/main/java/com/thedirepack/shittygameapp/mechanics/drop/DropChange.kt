package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.core.GridPosition

data class DropChange(
    val itemId: String,
    val fromCells: Set<GridPosition>,
    val toCells: Set<GridPosition>,
)
