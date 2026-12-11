package com.thedirepack.shittygameapp.modes.scenefix

/**
 * Authored scene templates. Each template builds a complete scene on a 12x12 grid.
 *
 * Seeded variation: every shape is translated by an independent jitter in [-1, 1] on both
 * axes. Target cells and their intended region are translated by the *same* jitter, so
 * the authored tolerance is always satisfied. Distractor regions keep their own jitter.
 * If a translated shape would leave the grid, the untranslated shape is kept.
 *
 * Every template offers: two pencil draw fixes, one erase fix, one place fix, distractor
 * regions, and at least one distractor tool. `maxMistakes` is 3 everywhere.
 */
internal object SceneFixTemplates {

    const val WIDTH = 12
    const val HEIGHT = 12

    /** Builds a fresh scene for [rng]. Deterministic for a given rng stream position. */
    typealias SceneBuilder = (SceneFixRandom) -> SceneFixState

    val ALL: List<SceneBuilder> = listOf(::cottage, ::harbor, ::garden)

    private fun j(rng: SceneFixRandom): Pair<Int, Int> = rng.nextJitter(1) to rng.nextJitter(1)

    private fun shifted(cells: Set<SceneCell>, shift: Pair<Int, Int>): Set<SceneCell> =
        SceneGeometry.translate(cells, shift.first, shift.second, HEIGHT, WIDTH)

    private fun region(id: String, label: String, shape: String, cells: Set<SceneCell>): SceneRegion =
        SceneRegion(id, label, shape, cells)

    private fun pencil(id: String, colorId: Int) = SceneTool(id, SceneToolKind.PENCIL, colorId = colorId)
    private fun eraser(): SceneTool = SceneTool("eraser", SceneToolKind.ERASER)
    private fun place(id: String, itemId: String) = SceneTool(id, SceneToolKind.PLACE_ITEM, itemId = itemId)

    private fun state(
        templateId: String,
        tools: List<SceneTool>,
        regions: List<SceneRegion>,
        fixes: List<FixSpec>,
    ) = SceneFixState(
        templateId = templateId,
        width = WIDTH,
        height = HEIGHT,
        tools = tools,
        regions = regions,
        fixes = fixes,
        maxMistakes = 3,
    )

    // --- "The Cottage": draw the sun and a window, erase a scribble, place a star on the roof.

    private fun cottage(rng: SceneFixRandom): SceneFixState {
        val tools = listOf(
            pencil("pencil-yellow", 1),
            pencil("pencil-blue", 2),
            pencil("pencil-green", 3), // decoy: no fix requires it
            eraser(),
            place("place-star", "star"),
            place("place-bird", "bird"), // decoy
        )

        val s1 = j(rng)
        val sunTarget = shifted(SceneGeometry.plus(2, 2, 1), s1)
        val sunPatch = shifted(SceneGeometry.ellipse(2, 2, 2, 2), s1)

        val s2 = j(rng)
        val windowTarget = shifted(SceneGeometry.rect(5, 7, 6, 8), s2)
        val windowPatch = shifted(SceneGeometry.rect(4, 6, 7, 9), s2)

        val s3 = j(rng)
        val scribble = shifted(SceneGeometry.cells(SceneCell(6, 2), SceneCell(7, 3), SceneCell(8, 2)), s3)
        val scribbleZone = shifted(SceneGeometry.rect(6, 2, 8, 3), s3)

        val s4 = j(rng)
        val starTarget = shifted(SceneGeometry.plus(2, 8, 1), s4)
        val starZone = shifted(SceneGeometry.ellipse(2, 8, 2, 2), s4)

        val s5 = j(rng)
        val regions = listOf(
            region("sky", "Sky", "rect", SceneGeometry.rect(0, 0, 4, 11)),
            region("ground", "Ground", "rect", SceneGeometry.rect(8, 0, 11, 11)),
            region("tree", "Tree", "ellipse", shifted(SceneGeometry.ellipse(9, 1, 2, 1), s5)),
            region("sun_patch", "Sun patch", "ellipse", sunPatch),
            region("window_patch", "Window patch", "rect", windowPatch),
            region("scribble_zone", "Scribble", "rect", scribbleZone),
            region("star_zone", "Roof ridge", "ellipse", starZone),
        )
        val fixes = listOf(
            FixSpec("draw-sun", SceneFixKind.DRAW, "pencil-yellow", "sun_patch", sunTarget, 0.6),
            FixSpec("draw-window", SceneFixKind.DRAW, "pencil-blue", "window_patch", windowTarget, 0.5),
            FixSpec("erase-scribble", SceneFixKind.ERASE, "eraser", "scribble_zone", scribble, 0.6),
            FixSpec("place-star", SceneFixKind.PLACE, "place-star", "star_zone", starTarget, 0.6),
        )
        return state("cottage", tools, regions, fixes)
    }

    // --- "The Harbor": draw the sail and flag, erase a gull scribble, place a buoy.

    private fun harbor(rng: SceneFixRandom): SceneFixState {
        val tools = listOf(
            pencil("pencil-white", 4),
            pencil("pencil-red", 5),
            pencil("pencil-slate", 8), // decoy
            eraser(),
            place("place-buoy", "buoy"),
            place("place-gull", "gull"), // decoy
        )

        val s1 = j(rng)
        val sailTarget = shifted(SceneGeometry.diamond(3, 3, 2), s1)
        val sailPatch = shifted(SceneGeometry.rect(1, 1, 5, 5), s1)

        val s2 = j(rng)
        val flagTarget = shifted(SceneGeometry.diamond(1, 8, 1), s2)
        val flagZone = shifted(SceneGeometry.rect(0, 7, 2, 9), s2)

        val s3 = j(rng)
        val gullScribble = shifted(SceneGeometry.cells(SceneCell(4, 7), SceneCell(5, 8), SceneCell(6, 7)), s3)
        val gullZone = shifted(SceneGeometry.rect(4, 7, 6, 8), s3)

        val s4 = j(rng)
        val buoyTarget = shifted(SceneGeometry.ellipse(9, 9, 1, 1), s4)
        val buoyZone = shifted(SceneGeometry.ellipse(9, 9, 2, 2), s4)

        val s5 = j(rng)
        val s6 = j(rng)
        val regions = listOf(
            region("sky", "Sky", "rect", SceneGeometry.rect(0, 0, 6, 11)),
            region("sea", "Sea", "rect", SceneGeometry.rect(7, 0, 11, 11)),
            region("dock", "Dock", "rect", shifted(SceneGeometry.rect(9, 1, 11, 4), s5)),
            region("lighthouse", "Lighthouse", "rect", shifted(SceneGeometry.rect(1, 10, 6, 11), s6)),
            region("sail_patch", "Sail", "rect", sailPatch),
            region("flag_zone", "Flag", "rect", flagZone),
            region("gull_zone", "Gull scribble", "rect", gullZone),
            region("buoy_zone", "Buoy spot", "ellipse", buoyZone),
        )
        val fixes = listOf(
            FixSpec("draw-sail", SceneFixKind.DRAW, "pencil-white", "sail_patch", sailTarget, 0.7),
            FixSpec("draw-flag", SceneFixKind.DRAW, "pencil-red", "flag_zone", flagTarget, 0.6),
            FixSpec("erase-gull", SceneFixKind.ERASE, "eraser", "gull_zone", gullScribble, 0.6),
            FixSpec("place-buoy", SceneFixKind.PLACE, "place-buoy", "buoy_zone", buoyTarget, 0.6),
        )
        return state("harbor", tools, regions, fixes)
    }

    // --- "The Garden": draw the stem and bloom, erase a mud splat, place a pot.

    private fun garden(rng: SceneFixRandom): SceneFixState {
        val tools = listOf(
            pencil("pencil-green", 3),
            pencil("pencil-pink", 6),
            pencil("pencil-slate", 8), // decoy
            eraser(),
            place("place-pot", "pot"),
            place("place-trowel", "trowel"), // decoy
        )

        val s1 = j(rng)
        val stemTarget = shifted(SceneGeometry.rect(4, 5, 7, 6), s1)
        val stemPatch = shifted(SceneGeometry.rect(3, 5, 8, 6), s1)

        val s2 = j(rng)
        val bloomTarget = shifted(SceneGeometry.plus(3, 5, 1), s2)
        val bloomZone = shifted(SceneGeometry.ellipse(3, 5, 2, 2), s2)

        val s3 = j(rng)
        val mud = shifted(SceneGeometry.cells(SceneCell(9, 8), SceneCell(9, 9), SceneCell(10, 8)), s3)
        val mudZone = shifted(SceneGeometry.rect(9, 8, 10, 9), s3)

        val s4 = j(rng)
        val potTarget = shifted(SceneGeometry.rect(9, 2, 10, 4), s4)
        val potZone = shifted(SceneGeometry.rect(8, 1, 11, 5), s4)

        val s5 = j(rng)
        val regions = listOf(
            region("hedge", "Hedge", "rect", SceneGeometry.rect(0, 0, 2, 11)),
            region("soil", "Soil", "rect", SceneGeometry.rect(8, 0, 11, 11)),
            region("sunflower", "Sunflower", "ellipse", shifted(SceneGeometry.ellipse(1, 9, 1, 1), s5)),
            region("stem_patch", "Stem", "rect", stemPatch),
            region("bloom_zone", "Bloom", "ellipse", bloomZone),
            region("mud_zone", "Mud splat", "rect", mudZone),
            region("pot_zone", "Flower pot", "rect", potZone),
        )
        val fixes = listOf(
            FixSpec("draw-stem", SceneFixKind.DRAW, "pencil-green", "stem_patch", stemTarget, 0.5),
            FixSpec("draw-bloom", SceneFixKind.DRAW, "pencil-pink", "bloom_zone", bloomTarget, 0.6),
            FixSpec("erase-mud", SceneFixKind.ERASE, "eraser", "mud_zone", mud, 0.6),
            FixSpec("place-pot", SceneFixKind.PLACE, "place-pot", "pot_zone", potTarget, 0.5),
        )
        return state("garden", tools, regions, fixes)
    }
}
