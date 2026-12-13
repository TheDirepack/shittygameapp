package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GameState
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.core.SourceContainer
import com.thedirepack.shittygameapp.core.WitnessStep

/**
 * Shared construction of a legal [LevelSpec] from finished art, used by every
 * generator strategy.
 *
 * The builder plans a sequentially clearable color order (repairing mutually
 * enclosed regions), splits each color's mass into source quotas bounded by
 * [GenerationConfig.maxQuota], orders the sources front-to-back in clear order, and
 * emits a witness of one Dispatch per source followed by exactly enough Work steps
 * to clear its quota. Every finished spec is replayed through [AntArtGame] before it
 * is returned, so generated levels are proven winnable without bypassing slots,
 * source access, quotas, or exposure.
 */
internal object LevelPlanBuilder {

    fun build(
        fullArt: PixelGrid,
        seed: Long,
        config: GenerationConfig,
        generatorId: String,
        generatorVersion: Int,
        horizontallySymmetric: Boolean = false,
    ): LevelSpec {
        require(fullArt.pixels.any { it != null }) { "art has no pixels to remove" }
        require(fullArt.pixels.all { pixel -> pixel == null || pixel.value in 1..config.colorCount }) {
            "art contains colors outside palette 1..${config.colorCount}"
        }
        val width = fullArt.width
        val height = fullArt.height
        val (pixels, order) =
            planClearableArt(toInts(fullArt), width, height, config.colorCount, horizontallySymmetric)
        val plannedArt = toGrid(pixels, width, height)
        val sources = buildSources(plannedArt, order, config.maxQuota, config.sourceLanes)
        val spec = LevelSpec(
            seed = seed,
            levelIndex = config.levelIndex,
            generatorId = generatorId,
            generatorVersion = generatorVersion,
            fullArt = plannedArt,
            initialState = GameState(
                target = plannedArt,
                queuedSources = sources,
                activeJobs = emptyList(),
                maxActiveSlots = config.activeSlots,
            ),
            witness = buildWitness(sources),
        )
        validateByReplay(spec)
        return spec
    }

    /**
     * Splits [mass] into per-source quotas, each in 1..[maxQuota], non-increasing,
     * using as few sources as possible.
     */
    internal fun splitQuota(mass: Int, maxQuota: Int): List<Int> {
        require(mass > 0) { "mass must be positive, was $mass" }
        require(maxQuota > 0) { "maxQuota must be positive, was $maxQuota" }
        val sourceCount = (mass + maxQuota - 1) / maxQuota
        val baseQuota = mass / sourceCount
        val largerQuotas = mass % sourceCount
        return List(sourceCount) { index -> if (index < largerQuotas) baseQuota + 1 else baseQuota }
    }

    private fun planClearableArt(
        art: IntArray,
        width: Int,
        height: Int,
        colorCount: Int,
        horizontallySymmetric: Boolean,
    ): Pair<IntArray, List<Int>> {
        val pixels = art
        var repairs = 0
        val repairCap = width * height + colorCount + 8
        while (true) {
            when (val plan = PhasePlanner.plan(pixels, width, height, colorCount)) {
                is PhasePlanner.ClearPlan.Complete -> return pixels to plan.order
                is PhasePlanner.ClearPlan.Stuck -> {
                    check(repairs < repairCap) { "phase planning did not converge after $repairs repairs" }
                    check(
                        PhasePlanner.repairOne(
                            pixels,
                            width,
                            height,
                            colorCount,
                            plan.clearedOrder,
                            horizontallySymmetric,
                        ),
                    ) { "stuck plan has no enclosed component to repair" }
                    repairs++
                }
            }
        }
    }

    private fun buildSources(
        art: PixelGrid,
        order: List<Int>,
        maxQuota: Int,
        sourceLanes: Int,
    ): List<SourceContainer> {
        val sources = ArrayList<SourceContainer>()
        var number = 1
        for (value in order) {
            val color = ColorId(value)
            val mass = art.count(color)
            check(mass > 0) { "planned color $value has no pixels" }
            for (quota in splitQuota(mass, maxQuota)) {
                val lane = (number - 1) % sourceLanes
                sources += SourceContainer(id = "src-$number", color = color, quota = quota, lane = lane)
                number++
            }
        }
        return sources
    }

    private fun buildWitness(sources: List<SourceContainer>): List<WitnessStep> = buildList {
        for (source in sources) {
            add(WitnessStep.Dispatch(source.id))
            repeat(source.quota) { add(WitnessStep.Work) }
        }
    }

    private fun validateByReplay(spec: LevelSpec) {
        val game = AntArtGame(spec)
        for (step in spec.witness) {
            when (step) {
                is WitnessStep.Dispatch -> {
                    val result = game.dispatch(step.sourceId)
                    check(result.accepted) {
                        "witness dispatch of ${step.sourceId} rejected with ${result.rejectionReason}"
                    }
                }
                WitnessStep.Work -> game.step()
            }
        }
        check(game.state.outcome == Outcome.WON) {
            "witness replay ended in ${game.state.outcome} instead of WON"
        }
    }

    private fun toInts(grid: PixelGrid): IntArray =
        IntArray(grid.pixels.size) { index -> grid.pixels[index]?.value ?: EMPTY_CELL }

    private fun toGrid(pixels: IntArray, width: Int, height: Int): PixelGrid =
        PixelGrid(
            width,
            height,
            List(pixels.size) { index -> if (pixels[index] == EMPTY_CELL) null else ColorId(pixels[index]) },
        )
}
