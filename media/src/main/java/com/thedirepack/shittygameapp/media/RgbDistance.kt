package com.thedirepack.shittygameapp.media

/** Squared Euclidean distance over RGB channels only; alpha is ignored. */
internal fun rgbSquaredDistance(a: Rgba, b: Rgba): Int {
    val redDelta = a.red - b.red
    val greenDelta = a.green - b.green
    val blueDelta = a.blue - b.blue
    return redDelta * redDelta + greenDelta * greenDelta + blueDelta * blueDelta
}
