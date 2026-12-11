package com.thedirepack.shittygameapp.mechanics.transfer

data class Container<T>(
    val id: String,
    val contents: List<T>,
    val capacity: Int,
) {
    init {
        require(id.isNotBlank())
        require(capacity >= 0)
        require(contents.size <= capacity)
    }
}
