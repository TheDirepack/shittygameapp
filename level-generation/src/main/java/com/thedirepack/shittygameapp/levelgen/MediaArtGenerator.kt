package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.media.KMeansMediaQuantizer
import com.thedirepack.shittygameapp.media.RasterImage
import com.thedirepack.shittygameapp.media.Rgba

/**
 * Recognizable art from the [ArtCatalog] illustrations: the seed picks a template,
 * its raster is resampled to the requested dimensions, and
 * [KMeansMediaQuantizer] quantizes it into palette ids 1..colorCount. Transparent
 * background pixels become empty cells. Shared level construction
 * ([LevelPlanBuilder]) then plans a clearable color order and replays the level
 * through [com.thedirepack.shittygameapp.core.AntArtGame], so every emitted spec is
 * proven winnable. The same seed always yields the same level and artwork name.
 */
class MediaArtGenerator : LevelGenerator {
    override val id: String = "media-art"
    override val version: Int = 1

    override fun generate(seed: Long, config: GenerationConfig): LevelSpec {
        val template = templateFor(seed)
        val raster = resized(template.image, config.width, config.height)
        val quantized = KMeansMediaQuantizer(seed).quantize(raster, config.colorCount)
        return LevelPlanBuilder.build(
            fullArt = quantized.toPixelGrid(),
            seed = seed,
            config = config,
            generatorId = id,
            generatorVersion = version,
        )
    }

    /** Deterministic artwork name for [seed], matching the template [generate] picks. */
    fun artNameForSeed(seed: Long): String = templateFor(seed).name

    private fun templateFor(seed: Long): ArtTemplate =
        ArtCatalog.templates[Math.floorMod(seed, ArtCatalog.templates.size)]

    /** Nearest-neighbor resample of [image] to width x height; deterministic. */
    private fun resized(image: RasterImage, width: Int, height: Int): RasterImage {
        if (image.width == width && image.height == height) return image
        val pixels = ArrayList<Rgba>(width * height)
        for (row in 0 until height) {
            val sourceRow = row * image.height / height
            for (column in 0 until width) {
                val sourceColumn = column * image.width / width
                pixels += image.pixels[sourceRow * image.width + sourceColumn]
            }
        }
        return RasterImage(width, height, pixels)
    }
}
