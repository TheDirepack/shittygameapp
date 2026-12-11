package com.thedirepack.shittygameapp.core

data class ActiveJob(
    val sourceId: String,
    val color: ColorId,
    val remainingQuota: Int,
) {
    init {
        require(sourceId.isNotBlank())
        require(remainingQuota > 0)
    }
}
