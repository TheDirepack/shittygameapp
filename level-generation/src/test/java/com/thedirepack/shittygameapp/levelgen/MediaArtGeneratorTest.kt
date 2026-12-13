package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaArtGeneratorTest {
    private val generator = MediaArtGenerator()

    @Test fun exposesStableIdentity() {
        assertEquals("media-art", generator.id)
        assertEquals(1, generator.version)
    }

    @Test fun catalogHoldsTwelveDistinctShadedTemplates() {
        assertEquals(12, ArtCatalog.templates.size)
        assertEquals("template ids must be unique", 12, ArtCatalog.templates.map { it.id }.distinct().size)
        assertEquals("template names must be unique", 12, ArtCatalog.templates.map { it.name }.distinct().size)
        for (template in ArtCatalog.templates) {
            assertEquals("template ${template.id} width", ArtCatalog.TEMPLATE_SIZE, template.image.width)
            assertEquals("template ${template.id} height", ArtCatalog.TEMPLATE_SIZE, template.image.height)
            val transparent = template.image.pixels.count { it.isTransparent }
            assertTrue("template ${template.id} needs a transparent background", transparent > 0)
            val opaque = template.image.pixels.count { !it.isTransparent }
            assertTrue("template ${template.id} is too sparse: $opaque pixels", opaque >= 36)
            val colors = template.image.pixels
                .filter { !it.isTransparent }
                .map { Triple(it.red, it.green, it.blue) }
                .toSet()
            assertTrue("template ${template.id} needs at least 6 shaded colors, has ${colors.size}", colors.size >= 6)
        }
    }

    @Test fun isDeterministicPerSeedAndConfig() {
        for (seed in 0L until 60L) assertEquals(generator.generate(seed), generator.generate(seed))
        for (seed in 0L until 3L) {
            GenerationTestSupport.forEachSweepConfig { config ->
                assertEquals("seed $seed config $config", generator.generate(seed, config), generator.generate(seed, config))
            }
        }
    }

    @Test fun artNamesAreDeterministicAndCoverTheCatalog() {
        for (seed in 0L until 60L) {
            assertEquals(generator.artNameForSeed(seed), generator.artNameForSeed(seed))
            assertTrue(
                "art name for seed $seed must be a catalog name",
                ArtCatalog.templates.any { it.name == generator.artNameForSeed(seed) },
            )
        }
        assertEquals(
            "seeds 0..11 must name all twelve artworks",
            12,
            (0L until 12L).map { generator.artNameForSeed(it) }.distinct().size,
        )
    }

    @Test fun paletteIdsStayWithinConfiguredCount() {
        for (colorCount in 3..6) {
            for (seed in 0L until 24L) {
                val config = GenerationConfig(width = 16, height = 16, colorCount = colorCount)
                val art = generator.generate(seed, config).fullArt
                for (pixel in art.pixels) {
                    assertTrue(
                        "seed $seed palette color ${pixel?.value} outside 1..$colorCount",
                        pixel == null || pixel.value in 1..colorCount,
                    )
                }
            }
        }
    }

    @Test fun everyTemplateProducesNontrivialArt() {
        for (seed in 0L until 12L) {
            val config = GenerationConfig(width = 12, height = 12, colorCount = 4)
            val spec = generator.generate(seed, config)
            GenerationTestSupport.assertLegalSpec(spec, config, generator.id, generator.version)
            GenerationTestSupport.assertNontrivialArt(spec)
        }
        val arts = (0L until 12L).map {
            generator.generate(it, GenerationConfig(width = 16, height = 16, colorCount = 5)).fullArt
        }
        assertEquals("twelve templates must yield twelve distinct artworks", 12, arts.distinct().size)
    }

    @Test fun conservesQuotasExactly() {
        for (seed in 0L until 24L) {
            val spec = generator.generate(seed)
            val sources = spec.initialState.queuedSources
            for (colorValue in spec.fullArt.pixels.filterNotNull().map { it.value }.toSet()) {
                val color = com.thedirepack.shittygameapp.core.ColorId(colorValue)
                assertEquals(
                    "seed $seed quota sum for color $colorValue",
                    spec.fullArt.count(color),
                    sources.filter { it.color == color }.sumOf { it.quota },
                )
            }
            assertEquals(
                "seed $seed total quota must equal total mass",
                spec.fullArt.pixels.count { it != null },
                sources.sumOf { it.quota },
            )
        }
    }

    @Test fun witnessReplayWinsThroughAntArtGame() {
        for (seed in 0L until 60L) {
            assertEquals("seed $seed", Outcome.WON, GenerationTestSupport.replay(generator.generate(seed)))
        }
        GenerationTestSupport.forEachSweepConfig { config ->
            for (seed in 0L until 3L) {
                val spec = generator.generate(seed, config)
                assertEquals("seed $seed config $config", Outcome.WON, GenerationTestSupport.replay(spec))
            }
        }
        for (colorCount in 3..6) {
            val spec = generator.generate(7L, GenerationConfig(width = 10, height = 10, colorCount = colorCount))
            assertEquals("colorCount $colorCount", Outcome.WON, GenerationTestSupport.replay(spec))
        }
    }
}
