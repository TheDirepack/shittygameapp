package com.thedirepack.shittygameapp.core

data class GameActionResult<S : ModeState>(
    val accepted: Boolean,
    val state: S,
    val rejectionCode: String? = null,
) {
    init {
        require(accepted == (rejectionCode == null))
    }
}
