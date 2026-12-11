package com.thedirepack.shittygameapp.media

/**
 * Recomputes each centroid as the count-weighted RGB mean of its members, rounding
 * half up with integer arithmetic so results are exact and platform-independent.
 * An empty cluster keeps its previous centroid; recovery normally removes empties
 * before this runs.
 */
internal fun computeClusterMeans(
    colors: List<Rgba>,
    counts: List<Long>,
    assignment: IntArray,
    previous: List<Rgba>,
): List<Rgba> {
    val redSums = LongArray(previous.size)
    val greenSums = LongArray(previous.size)
    val blueSums = LongArray(previous.size)
    val totals = LongArray(previous.size)

    for (index in colors.indices) {
        val cluster = assignment[index]
        val count = counts[index]
        redSums[cluster] += colors[index].red.toLong() * count
        greenSums[cluster] += colors[index].green.toLong() * count
        blueSums[cluster] += colors[index].blue.toLong() * count
        totals[cluster] += count
    }

    return List(previous.size) { cluster ->
        val total = totals[cluster]
        if (total == 0L) {
            previous[cluster]
        } else {
            Rgba(
                red = roundHalfUp(redSums[cluster], total),
                green = roundHalfUp(greenSums[cluster], total),
                blue = roundHalfUp(blueSums[cluster], total),
            )
        }
    }
}

private fun roundHalfUp(sum: Long, total: Long): Int = ((sum * 2L + total) / (total * 2L)).toInt()
