package com.thedirepack.shittygameapp.media

/**
 * Deterministic recovery for empty clusters: each empty cluster, in ascending index
 * order, adopts the worst-fit entry (largest squared distance to its current centroid;
 * ties keep the lowest entry index) taken from a cluster that keeps at least one other
 * entry. The adopted centroid becomes the adopted color, which keeps the moved entry
 * mapped to a zero-distance palette color. Pigeonhole over entries guarantees a donor
 * exists whenever an empty cluster does.
 */
internal fun recoverEmptyClusters(
    colors: List<Rgba>,
    assignment: IntArray,
    centroids: MutableList<Rgba>,
) {
    val clusterSizes = IntArray(centroids.size)
    for (index in colors.indices) clusterSizes[assignment[index]]++

    for (cluster in centroids.indices) {
        if (clusterSizes[cluster] > 0) continue
        val donor = findWorstFitDonor(colors, assignment, clusterSizes, centroids) ?: return
        clusterSizes[assignment[donor]]--
        assignment[donor] = cluster
        clusterSizes[cluster] = 1
        centroids[cluster] = colors[donor]
    }
}

internal fun hasEmptyCluster(assignment: IntArray, clusterCount: Int): Boolean {
    val occupied = BooleanArray(clusterCount)
    for (cluster in assignment) occupied[cluster] = true
    return occupied.any { !it }
}

private fun findWorstFitDonor(
    colors: List<Rgba>,
    assignment: IntArray,
    clusterSizes: IntArray,
    centroids: List<Rgba>,
): Int? {
    var worst = -1
    var worstDistance = -1
    for (index in colors.indices) {
        if (clusterSizes[assignment[index]] < 2) continue
        val distance = rgbSquaredDistance(colors[index], centroids[assignment[index]])
        if (distance > worstDistance) {
            worstDistance = distance
            worst = index
        }
    }
    return if (worst >= 0) worst else null
}
