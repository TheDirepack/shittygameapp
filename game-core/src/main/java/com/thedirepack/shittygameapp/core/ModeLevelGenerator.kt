package com.thedirepack.shittygameapp.core

interface ModeLevelGenerator<S : ModeState, A> {
    val id: String
    val version: Int

    fun generate(seed: Long, levelIndex: Int): GameLevel<S, A>
}
