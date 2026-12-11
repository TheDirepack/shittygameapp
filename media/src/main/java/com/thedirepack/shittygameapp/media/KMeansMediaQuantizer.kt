package com.thedirepack.shittygameapp.media

import com.thedirepack.shittygameapp.core.ColorId

/**
 * Deterministic bounded k-means quantizer. Alpha-zero pixels become transparent
 * (`null`); every other pixel is quantized by RGB only, forcing alpha to 255 in the
 * palette. The palette is capped at the number of distinct opaque source colors,
 * which is never more than the number of opaque source pixels. A fully transparent
 * image returns one transparent palette entry and only null pixels. The same seed
 * always yields the same output; the quantizer itself is stateless between calls.
 */
class KMeansMediaQuantizer(private val seed: Long = 0) : MediaQuantizer {
    override val id: String = "kmeans"

    override fun quantize(image: RasterImage, colorCount: Int): QuantizedImage {
        require(colorCount > 0) { "colorCount must be positive, was $colorCount" }

        val samples = ColorSamples.of(image)
        if (samples.isFullyTransparent) {
            return QuantizedImage(
                width = image.width,
                height = image.height,
                palette = listOf(TRANSPARENT_PLACEHOLDER),
                pixels = List(image.pixels.size) { null },
            )
        }

        val clusterCount = minOf(colorCount, samples.colors.size)
        val rng = SeededRng(seed)
        var centroids = initializeCentroids(samples.colors, samples.counts, clusterCount, rng)
            .toMutableList()
        var assignment = assignNearestCentroids(samples.colors, centroids)

        var iteration = 0
        while (iteration < MAX_ITERATIONS) {
            recoverEmptyClusters(samples.colors, assignment, centroids)
            val updated = computeClusterMeans(samples.colors, samples.counts, assignment, centroids)
            if (updated == centroids) break
            centroids = updated.toMutableList()
            assignment = assignNearestCentroids(samples.colors, centroids)
            iteration++
        }

        // Re-assign under the final centroids, then repair any cluster the final
        // assignment emptied. Each round recovers empties, re-assigns, and stops at
        // a stable nearest-consistent assignment; capped rounds keep work bounded
        // and the trailing recovery guarantees a nonempty final mapping.
        assignment = assignNearestCentroids(samples.colors, centroids)
        var repairRound = 0
        while (repairRound < clusterCount && hasEmptyCluster(assignment, clusterCount)) {
            recoverEmptyClusters(samples.colors, assignment, centroids)
            val reassigned = assignNearestCentroids(samples.colors, centroids)
            if (reassigned.contentEquals(assignment)) break
            reassigned.copyInto(assignment)
            repairRound++
        }
        if (hasEmptyCluster(assignment, clusterCount)) {
            recoverEmptyClusters(samples.colors, assignment, centroids)
        }

        return toQuantizedImage(image, samples, centroids, assignment)
    }

    private fun toQuantizedImage(
        image: RasterImage,
        samples: ColorSamples,
        centroids: List<Rgba>,
        assignment: IntArray,
    ): QuantizedImage {
        val pixels = List(image.pixels.size) { position ->
            val sample = samples.sampleIndex[position]
            if (sample < 0) null else ColorId(assignment[sample] + 1)
        }
        return QuantizedImage(image.width, image.height, centroids.toList(), pixels)
    }

    private companion object {
        private const val MAX_ITERATIONS = 64
        private val TRANSPARENT_PLACEHOLDER = Rgba(0, 0, 0, alpha = 0)
    }
}
