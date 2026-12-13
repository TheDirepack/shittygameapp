package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.media.RasterImage
import com.thedirepack.shittygameapp.media.Rgba

/** One catalog illustration: stable id, display name, and its 12x12 raster. */
data class ArtTemplate(val id: String, val name: String, val image: RasterImage)

/**
 * Hand-drawn 12x12 RGB illustrations for media-quantized art levels.
 *
 * Every template is a shaded, realistic-color silhouette over a fully transparent
 * background (alpha 0), drawn with at least six distinct opaque colors so
 * [com.thedirepack.shittygameapp.media.KMeansMediaQuantizer] can quantize it cleanly
 * into any [com.thedirepack.shittygameapp.core.GenerationConfig.colorCount] (2..6):
 * clusters only ever merge visually similar shades. Each silhouette fills the middle
 * of the canvas, so resampling to smaller level sizes still leaves enough pixels.
 */
object ArtCatalog {
    /** Canvas edge length shared by every template. */
    const val TEMPLATE_SIZE: Int = 12

    private val heart = template(
        id = "heart",
        name = "Heart",
        palette = mapOf(
            'H' to Rgba(255, 138, 128), // highlight
            'R' to Rgba(239, 83, 80), // base red
            'M' to Rgba(211, 47, 47), // mid shade
            'D' to Rgba(183, 28, 28), // dark shade
            'V' to Rgba(142, 0, 0), // deepest tip
            'W' to Rgba(255, 255, 255), // sparkle
        ),
        rows = listOf(
            "............",
            "..HHH..RRR..",
            ".RWHRRRRRRD.",
            ".MHRRRRRRRD.",
            ".MRRRRRRRRD.",
            ".MRRRRRRRRD.",
            "..RRRRRRRD..",
            "...RRRRDD...",
            "....RRDD....",
            ".....VV.....",
            "............",
            "............",
        ),
    )

    private val apple = template(
        id = "apple",
        name = "Apple",
        palette = mapOf(
            'S' to Rgba(109, 76, 65), // stem
            'G' to Rgba(102, 187, 106), // leaf
            'H' to Rgba(255, 205, 210), // shine
            'R' to Rgba(211, 47, 47), // base red
            'L' to Rgba(229, 57, 53), // mid shade
            'D' to Rgba(183, 28, 28), // dark shade
        ),
        rows = listOf(
            "............",
            ".....S......",
            ".....S.GG...",
            "...HRRRRR...",
            "..HHRRRRRR..",
            ".RHRRRRRRRD.",
            ".RRRRRRRRRD.",
            ".LRRRRRRRDD.",
            "..LRRRRRDD..",
            "...RRRDD....",
            "............",
            "............",
        ),
    )

    private val duck = template(
        id = "duck",
        name = "Duck",
        palette = mapOf(
            'Y' to Rgba(255, 213, 79), // base yellow
            'H' to Rgba(255, 224, 130), // head highlight
            'W' to Rgba(249, 168, 37), // wing
            'O' to Rgba(251, 140, 0), // beak
            'E' to Rgba(38, 50, 56), // eye
            'B' to Rgba(255, 236, 179), // belly
        ),
        rows = listOf(
            "............",
            "............",
            "......HHYY..",
            "......YYEYO.",
            "......YYYYO.",
            "..YYYYYYY...",
            ".YYYWWWYYY..",
            ".YYYWWYYYY..",
            "..YBBYYYY...",
            "...YBBYY....",
            "....YYY.....",
            "............",
        ),
    )

    private val rocket = template(
        id = "rocket",
        name = "Rocket",
        palette = mapOf(
            'R' to Rgba(229, 57, 53), // nose and fins
            'S' to Rgba(198, 40, 40), // shaded nose and fins
            'W' to Rgba(236, 239, 241), // hull
            'B' to Rgba(66, 165, 245), // window
            'O' to Rgba(255, 112, 67), // flame
            'Y' to Rgba(255, 213, 79), // flame core
        ),
        rows = listOf(
            "............",
            ".....RR.....",
            "....SRRR....",
            "....SRRR....",
            "....WWWW....",
            "....WBBW....",
            "....WBBW....",
            "....WWWW....",
            "..RRWWWWRR..",
            ".SRRWWWWRRS.",
            "....OOOO....",
            ".....YY.....",
        ),
    )

    private val mushroom = template(
        id = "mushroom",
        name = "Mushroom",
        palette = mapOf(
            'H' to Rgba(229, 115, 115), // cap highlight
            'R' to Rgba(211, 47, 47), // cap
            'W' to Rgba(255, 255, 255), // spots
            'D' to Rgba(183, 28, 28), // under-cap shadow
            'S' to Rgba(239, 235, 224), // stem
            'T' to Rgba(215, 204, 200), // stem shade
        ),
        rows = listOf(
            "............",
            "....HRRR....",
            "..RRWRRRRR..",
            ".RRRRRRRWRR.",
            ".RWRRRRRRRR.",
            "..DDDDDDDD..",
            "....SSSS....",
            "....SSSS....",
            "....SSTS....",
            "...SSSSSS...",
            "............",
            "............",
        ),
    )

    private val crown = template(
        id = "crown",
        name = "Crown",
        palette = mapOf(
            'G' to Rgba(253, 216, 53), // gold
            'L' to Rgba(255, 241, 118), // gold highlight
            'D' to Rgba(249, 168, 37), // dark gold band
            'J' to Rgba(229, 57, 53), // ruby
            'B' to Rgba(66, 165, 245), // sapphire
            'W' to Rgba(255, 255, 255), // tip sparkle
        ),
        rows = listOf(
            "............",
            "............",
            "..W......W..",
            "..GG.GG.GG..",
            "..GG.GG.GG..",
            ".LLGGGGGGGG.",
            ".GGJGGBGGJG.",
            ".GGGGGGGGGG.",
            ".DDDDDDDDDD.",
            "............",
            "............",
            "............",
        ),
    )

    private val cat = template(
        id = "cat",
        name = "Cat",
        palette = mapOf(
            'O' to Rgba(240, 160, 80), // fur
            'W' to Rgba(255, 224, 178), // inner ears
            'D' to Rgba(200, 118, 58), // stripes
            'E' to Rgba(85, 139, 47), // eyes
            'N' to Rgba(240, 98, 146), // nose
            'K' to Rgba(93, 64, 55), // mouth
        ),
        rows = listOf(
            "............",
            "..O......O..",
            "..OW....WO..",
            "..OOOOOOOO..",
            "..OOODDOOO..",
            "..OEOOOOEO..",
            "..OOONNOOO..",
            "..OOOKKOOO..",
            "...OOOOOO...",
            "....OOOO....",
            "............",
            "............",
        ),
    )

    private val butterfly = template(
        id = "butterfly",
        name = "Butterfly",
        palette = mapOf(
            'P' to Rgba(142, 36, 170), // upper wings
            'W' to Rgba(255, 255, 255), // wing spots
            'L' to Rgba(206, 147, 216), // light wing patches
            'O' to Rgba(255, 179, 0), // lower wings
            'M' to Rgba(216, 27, 96), // magenta patches
            'B' to Rgba(62, 39, 35), // body and antennae
        ),
        rows = listOf(
            "............",
            "....B..B....",
            ".PPPPBBPPPP.",
            ".PWLPBBPLWP.",
            ".PPPPBBPPPP.",
            ".OPPPBBPPPO.",
            "..MMPBBPMM..",
            "..MMMBBMMM..",
            "...OOBBOO...",
            ".....BB.....",
            "............",
            "............",
        ),
    )

    private val tree = template(
        id = "tree",
        name = "Tree",
        palette = mapOf(
            'L' to Rgba(129, 199, 132), // canopy highlight
            'G' to Rgba(67, 160, 71), // canopy
            'R' to Rgba(229, 57, 53), // fruit
            'D' to Rgba(27, 94, 32), // canopy shade
            'B' to Rgba(109, 76, 65), // trunk
            'T' to Rgba(93, 64, 55), // trunk shade
        ),
        rows = listOf(
            "............",
            "...LLGGGG...",
            "..LLGRGGGG..",
            ".GGDGGGGDGG.",
            ".GGGGGDGGGG.",
            ".GGGGGGGGDD.",
            "..GGGGGGDD..",
            ".....BT.....",
            ".....BT.....",
            ".....BT.....",
            "....BBTT....",
            "............",
        ),
    )

    private val gem = template(
        id = "gem",
        name = "Gem",
        palette = mapOf(
            'C' to Rgba(38, 198, 218), // cyan body
            'W' to Rgba(255, 255, 255), // sparkle
            'L' to Rgba(178, 235, 242), // light facets
            'D' to Rgba(2, 119, 189), // dark facets
            'M' to Rgba(77, 208, 225), // mid facet
            'V' to Rgba(1, 87, 155), // deepest point
        ),
        rows = listOf(
            "............",
            "............",
            ".CCWCCCCCCC.",
            ".LCCCCCDDDD.",
            "..LCCCCDDD..",
            "...LCCCDD...",
            "....LMDD....",
            ".....LV.....",
            "............",
            "............",
            "............",
            "............",
        ),
    )

    private val fish = template(
        id = "fish",
        name = "Fish",
        palette = mapOf(
            'O' to Rgba(251, 140, 0), // body
            'W' to Rgba(255, 243, 224), // shine
            'E' to Rgba(38, 50, 56), // eye
            'D' to Rgba(230, 81, 0), // fin
            'T' to Rgba(255, 183, 77), // tail
            'B' to Rgba(255, 224, 178), // belly
        ),
        rows = listOf(
            "............",
            "............",
            "............",
            "..WOOOOO..T.",
            ".OEOOOOOOTT.",
            ".OODDOOOOTT.",
            ".OODDOOOOTT.",
            ".BOOOOOOOTT.",
            "..BBBBBB..T.",
            "............",
            "............",
            "............",
        ),
    )

    private val castle = template(
        id = "castle",
        name = "Castle",
        palette = mapOf(
            'L' to Rgba(207, 216, 220), // lit stone
            'S' to Rgba(176, 190, 197), // stone
            'T' to Rgba(144, 164, 174), // shaded stone
            'K' to Rgba(55, 71, 79), // window
            'D' to Rgba(78, 52, 46), // gate
            'B' to Rgba(141, 110, 99), // base
        ),
        rows = listOf(
            "............",
            ".LS..LS..LS.",
            ".LSSSSSSSST.",
            ".SSSSSSSSST.",
            ".SSSKKSSSST.",
            ".SSSSSSSSST.",
            ".SSSSSSSSST.",
            ".SSSDDDDSST.",
            ".SSSDDDDSST.",
            ".SSSDDDDSST.",
            ".BBBBBBBBBB.",
            "............",
        ),
    )

    val templates: List<ArtTemplate> = listOf(
        heart,
        apple,
        duck,
        rocket,
        mushroom,
        crown,
        cat,
        butterfly,
        tree,
        gem,
        fish,
        castle,
    )

    private fun template(id: String, name: String, palette: Map<Char, Rgba>, rows: List<String>): ArtTemplate =
        ArtTemplate(id, name, image(palette, rows))

    private fun image(palette: Map<Char, Rgba>, rows: List<String>): RasterImage {
        require(rows.size == TEMPLATE_SIZE) { "template needs $TEMPLATE_SIZE rows, has ${rows.size}" }
        val pixels = ArrayList<Rgba>(TEMPLATE_SIZE * TEMPLATE_SIZE)
        for (row in rows) {
            require(row.length == TEMPLATE_SIZE) { "template row must be $TEMPLATE_SIZE wide, was '${row}'" }
            for (char in row) {
                require(char == '.' || palette.containsKey(char)) { "unknown palette char '$char'" }
                pixels += if (char == '.') Rgba(0, 0, 0, alpha = 0) else palette.getValue(char)
            }
        }
        return RasterImage(TEMPLATE_SIZE, TEMPLATE_SIZE, pixels)
    }
}
