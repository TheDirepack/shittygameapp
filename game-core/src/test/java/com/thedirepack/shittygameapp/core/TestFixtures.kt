package com.thedirepack.shittygameapp.core

/** '.' = empty, '1'..'9' = colors. */
internal fun art(vararg rows: String): PixelGrid {
    require(rows.isNotEmpty())
    val width = rows[0].length
    require(rows.all { it.length == width })
    val pixels = rows.flatMap { row -> row.map { ch -> if (ch == '.') null else ColorId(ch.digitToInt()) } }
    return PixelGrid(width, rows.size, pixels)
}

internal fun source(id: String, color: Int, quota: Int) = SourceContainer(id, ColorId(color), quota)

internal fun job(sourceId: String, color: Int, quota: Int) = ActiveJob(sourceId, ColorId(color), quota)

internal fun specOf(
    target: PixelGrid,
    queue: List<SourceContainer>,
    jobs: List<ActiveJob> = emptyList(),
    slots: Int = 2,
): LevelSpec = LevelSpec(
    seed = 42L,
    levelIndex = 0,
    generatorId = "test",
    generatorVersion = 1,
    fullArt = target,
    initialState = GameState(target, queue, jobs, slots, Outcome.RUNNING),
    witness = emptyList(),
)
