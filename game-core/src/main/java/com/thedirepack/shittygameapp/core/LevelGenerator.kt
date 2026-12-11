package com.thedirepack.shittygameapp.core

interface LevelGenerator {
    val id: String
    val version: Int

    fun generate(seed: Long, config: GenerationConfig = GenerationConfig()): LevelSpec
}
