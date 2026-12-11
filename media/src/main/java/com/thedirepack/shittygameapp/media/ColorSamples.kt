package com.thedirepack.shittygameapp.media

/**
 * Opaque pixels of a source image reduced to distinct canonical colors with counts.
 * Canonical colors force alpha to 255 because quantization preserves RGB only.
 * Entries keep first-occurrence (row-major) order; [sampleIndex] maps every source
 * pixel to its entry, or -1 for transparent pixels.
 */
internal class ColorSamples(
    val colors: List<Rgba>,
    val counts: List<Long>,
    val sampleIndex: IntArray,
) {
    val isFullyTransparent: Boolean get() = colors.isEmpty()

    companion object {
        fun of(image: RasterImage): ColorSamples {
            val indexByColor = HashMap<Rgba, Int>()
            val colors = ArrayList<Rgba>()
            val counts = ArrayList<Long>()
            val sampleIndex = IntArray(image.pixels.size)

            for (position in image.pixels.indices) {
                val pixel = image.pixels[position]
                if (pixel.isTransparent) {
                    sampleIndex[position] = -1
                    continue
                }
                val canonical = Rgba(pixel.red, pixel.green, pixel.blue)
                val existing = indexByColor[canonical]
                if (existing == null) {
                    indexByColor[canonical] = colors.size
                    sampleIndex[position] = colors.size
                    colors += canonical
                    counts += 1L
                } else {
                    sampleIndex[position] = existing
                    counts[existing] += 1L
                }
            }
            return ColorSamples(colors, counts, sampleIndex)
        }
    }
}
