package com.thedirepack.shittygameapp.mechanics.grid

data class GridResult<T>(
    val accepted: Boolean,
    val board: GridBoard<T>,
    val rejectionCode: String? = null,
) {
    init {
        require(accepted == (rejectionCode == null))
    }
}
