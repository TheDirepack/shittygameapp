package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.GridPhysics
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.LevelSpec

/**
 * Seeded scattered art settled into bottom-packed piles by [physics] (vertical
 * gravity by default); shared level construction then emits the level. The physics
 * strategy is interchangeable through [GridPhysics].
 */
class FallingArtGenerator(
    private val physics: GridPhysics = FallingPixelPhysics(),
) : LevelGenerator {
    override val id: String = "falling"
    override val version: Int = 1

    override fun generate(seed: Long, config: GenerationConfig): LevelSpec {
        val scattered = ScatterArt.scatter(seed, config, horizontallySymmetric = false)
        return LevelPlanBuilder.build(physics.settle(scattered), seed, config, id, version)
    }
}
