package com.thedirepack.shittygameapp.media

interface MediaQuantizer {
    val id: String

    /** Converts transparent pixels to null and opaque pixels to one-based palette IDs. */
    fun quantize(image: RasterImage, colorCount: Int): QuantizedImage
}
