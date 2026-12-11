package com.thedirepack.shittygameapp.core

data class ActionResult(
    val accepted: Boolean,
    val state: GameState,
    val rejectionReason: RejectionReason? = null,
) {
    init {
        require(accepted == (rejectionReason == null))
    }
}
