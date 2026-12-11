package com.thedirepack.shittygameapp.core

data class ModeSnapshot<S : ModeState>(
    val gameId: String,
    val rulesVersion: Int,
    val generatorId: String,
    val generatorVersion: Int,
    val seed: Long,
    val levelIndex: Int,
    val state: S,
)
