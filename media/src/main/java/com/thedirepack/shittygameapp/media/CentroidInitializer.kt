package com.thedirepack.shittygameapp.media

/**
 * Deterministic weighted k-means++ initialization over distinct colors. Each step
 * samples a color with probability proportional to count x squared distance to the
 * nearest chosen centroid, so initialization is bounded by `clusterCount x colors`
 * work and always yields `clusterCount` distinct colors drawn from [colors].
 */
internal fun initializeCentroids(
    colors: List<Rgba>,
    counts: List<Long>,
    clusterCount: Int,
    rng: SeededRng,
): List<Rgba> {
    require(clusterCount in 1..colors.size) {
        "clusterCount $clusterCount outside 1..${colors.size}"
    }
    val chosen = BooleanArray(colors.size)
    val nearestSquared = LongArray(colors.size) { Long.MAX_VALUE }
    val centroids = ArrayList<Rgba>(clusterCount)

    repeat(clusterCount) {
        val totalWeight = totalWeight(colors, counts, chosen, nearestSquared)
        val index = if (totalWeight > 0L) {
            pickWeighted(colors, counts, chosen, nearestSquared, totalWeight, rng)
        } else {
            firstUnchosen(chosen)
        }
        chosen[index] = true
        centroids += colors[index]
        for (candidate in colors.indices) {
            val distance = rgbSquaredDistance(colors[candidate], colors[index]).toLong()
            if (distance < nearestSquared[candidate]) nearestSquared[candidate] = distance
        }
    }
    return centroids
}

private fun totalWeight(
    colors: List<Rgba>,
    counts: List<Long>,
    chosen: BooleanArray,
    nearestSquared: LongArray,
): Long {
    var total = 0L
    for (index in colors.indices) {
        if (!chosen[index]) total += counts[index] * nearestSquared[index]
    }
    return total
}

private fun pickWeighted(
    colors: List<Rgba>,
    counts: List<Long>,
    chosen: BooleanArray,
    nearestSquared: LongArray,
    totalWeight: Long,
    rng: SeededRng,
): Int {
    var threshold = rng.nextLong(totalWeight)
    for (index in colors.indices) {
        if (chosen[index]) continue
        threshold -= counts[index] * nearestSquared[index]
        if (threshold < 0L) return index
    }
    return firstUnchosen(chosen) // Defensive; unreachable while totalWeight is accurate.
}

private fun firstUnchosen(chosen: BooleanArray): Int {
    for (index in chosen.indices) {
        if (!chosen[index]) return index
    }
    throw IllegalStateException("no unchosen color remains")
}
