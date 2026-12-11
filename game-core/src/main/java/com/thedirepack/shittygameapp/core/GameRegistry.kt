package com.thedirepack.shittygameapp.core

interface GameRegistry {
    val games: Map<String, GameBinding<*, *, *>>

    fun get(gameId: String): GameBinding<*, *, *>?
}
