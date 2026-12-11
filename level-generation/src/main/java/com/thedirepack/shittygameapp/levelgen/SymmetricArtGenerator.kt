package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.LevelSpec

/**
 * Seeded horizontally symmetric pixel art: the left half (plus the center column on
 * odd widths) is scattered at random and mirrored to the right half; shared level
 * construction then makes the art sequentially clearable and emits the level.
 */
class SymmetricArtGenerator : LevelGenerator {
    override val id: String = "symmetric"
    override val version: Int = 1

    override fun generate(seed: Long, config: GenerationConfig): LevelSpec =
        LevelPlanBuilder.build(
            fullArt = ScatterArt.scatter(seed, config, horizontallySymmetric = true),
            seed = seed,
            config = config,
            generatorId = id,
            generatorVersion = version,
            horizontallySymmetric = true,
        )
}
