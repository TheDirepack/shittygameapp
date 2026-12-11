package com.thedirepack.shittygameapp.media

/**
 * Assigns each color to the nearest centroid by squared RGB distance. Ties keep the
 * lowest centroid index because the comparison is strict.
 */
internal fun assignNearestCentroids(colors: List<Rgba>, centroids: List<Rgba>): IntArray {
    val assignment = IntArray(colors.size)
    for (index in colors.indices) {
        var best = 0
        var bestDistance = Int.MAX_VALUE
        for (cluster in centroids.indices) {
            val distance = rgbSquaredDistance(colors[index], centroids[cluster])
            if (distance < bestDistance) {
                bestDistance = distance
                best = cluster
            }
        }
        assignment[index] = best
    }
    return assignment
}
