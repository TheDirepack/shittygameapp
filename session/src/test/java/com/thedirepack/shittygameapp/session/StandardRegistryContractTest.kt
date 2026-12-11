package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.levelgen.LevelSeeds
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import org.junit.Assert
import org.junit.Test

/**
 * Registry structure, binding metadata, and deterministic regeneration for every
 * mode in the canonical registry.
 */
class StandardRegistryContractTest {

    private val registry = StandardGameRegistry.create()

    /** Seeds x level indices used for the wide sweep: 360 generations per mode. */
    private val sweepSeeds = longArrayOf(7L, -5L, 0L, 1L, Long.MIN_VALUE, Long.MAX_VALUE, 0x51EED5L, 4242L)
    private val sweepIndices = intArrayOf(0, 1, 2, 3, 7, 9, 64, 1000)

    @Test
    fun `registry exposes exactly the documented 18 games`() {
        Assert.assertEquals(EXPECTED_GAME_IDS.toSet(), registry.games.keys)
        Assert.assertEquals(EXPECTED_GAME_IDS.size, registry.games.size)
        for (id in EXPECTED_GAME_IDS) {
            val binding = registry.get(id)
            Assert.assertNotNull("missing binding $id", binding)
            Assert.assertEquals(id, binding!!.mode.id)
            Assert.assertEquals(1, binding.mode.rulesVersion)
            Assert.assertEquals(1, binding.generator.version)
            Assert.assertTrue("generator id for $id is blank", binding.generator.id.isNotBlank())
        }
        Assert.assertNull(registry.get("not_a_game"))
    }

    @Test
    fun `generator ids are globally unique and fresh registries agree`() {
        val other = StandardGameRegistry.create()
        Assert.assertEquals(registry.games.keys, other.games.keys)
        val generatorIds = registry.games.values.map { it.generator.id }
        Assert.assertEquals(
            "duplicate generator ids: ${generatorIds.groupingBy { it }.eachCount().filter { it.value > 1 }}",
            generatorIds.size, generatorIds.distinct().size,
        )
        for ((id, binding) in registry.games) {
            val twin = other.get(id)!!
            Assert.assertEquals("fresh instance differs for $id", binding.mode.id, twin.mode.id)
            Assert.assertEquals(binding.mode.rulesVersion, twin.mode.rulesVersion)
            Assert.assertEquals(binding.generator.version, twin.generator.version)
            Assert.assertEquals(binding.generator.id, twin.generator.id)
        }
    }

    @Test
    fun `duplicate and blank registrations are rejected`() {
        val binding = registry.get("stack_sort")!!
        // Same instance twice.
        Assert.assertThrows(IllegalArgumentException::class.java) {
            DefaultGameRegistry(listOf(binding, binding))
        }
        // Distinct instances sharing a mode ID.
        val antArt = registry.get("ant_art")!!
        Assert.assertThrows(IllegalArgumentException::class.java) {
            DefaultGameRegistry(listOf(antArt, GameBinding(AntArtMode(), AntArtLevelGeneratorAdapter(SymmetricArtGenerator()))))
        }
        // Blank mode ID is refused instead of registered under "".
        Assert.assertThrows(IllegalArgumentException::class.java) {
            DefaultGameRegistry(listOf(blankIdBinding()))
        }
    }

    private fun blankIdBinding(): com.thedirepack.shittygameapp.core.GameBinding<
        com.thedirepack.shittygameapp.core.GameState,
        String,
        com.thedirepack.shittygameapp.core.CellRemoval,
        > = com.thedirepack.shittygameapp.core.GameBinding(
        object : com.thedirepack.shittygameapp.core.GameMode<
            com.thedirepack.shittygameapp.core.GameState,
            String,
            com.thedirepack.shittygameapp.core.CellRemoval,
            > {
            override val id: String = "   "
            override val rulesVersion: Int = 1

            override fun create(
                level: com.thedirepack.shittygameapp.core.GameLevel<
                    com.thedirepack.shittygameapp.core.GameState,
                    String,
                    >,
                restoredState: com.thedirepack.shittygameapp.core.GameState?,
            ): com.thedirepack.shittygameapp.core.GameController<
                com.thedirepack.shittygameapp.core.GameState,
                String,
                com.thedirepack.shittygameapp.core.CellRemoval,
                > = AntArtMode().create(level, restoredState)
        },
        AntArtLevelGeneratorAdapter(SymmetricArtGenerator()),
    )

    @Test
    fun `a fresh registry is an empty map and lookups are stable`() {
        val empty = DefaultGameRegistry(emptyList())
        Assert.assertTrue(empty.games.isEmpty())
        Assert.assertNull(empty.get("ant_art"))
    }

    @Test
    fun `generated levels carry binding identity and a running initial state`() {
        for ((id, binding) in registry.games) {
            checkLevelMetadata(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkLevelMetadata(id: String, binding: GameBinding<S, A, R>) {
        for (levelIndex in intArrayOf(0, 3, 12)) {
            val level = binding.generator.generate(7L, levelIndex)
            Assert.assertEquals("$id gameId", binding.mode.id, level.gameId)
            Assert.assertEquals("$id rulesVersion", binding.mode.rulesVersion, level.rulesVersion)
            Assert.assertEquals("$id generatorId", binding.generator.id, level.generatorId)
            Assert.assertEquals("$id generatorVersion", binding.generator.version, level.generatorVersion)
            Assert.assertEquals("$id seed", 7L, level.seed)
            Assert.assertEquals("$id levelIndex", levelIndex, level.levelIndex)
            Assert.assertEquals(
                "$id initial outcome",
                com.thedirepack.shittygameapp.core.Outcome.RUNNING,
                level.initialState.outcome,
            )
        }
    }

    @Test
    fun `levels regenerate exactly from their own seed and index`() {
        for ((id, binding) in registry.games) {
            checkRegeneration(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkRegeneration(id: String, binding: GameBinding<S, A, R>) {
        val twin = StandardGameRegistry.create().get(id)!!
        for (seed in sweepSeeds) {
            for (levelIndex in sweepIndices) {
                val level = binding.generator.generate(seed, levelIndex)
                // Every level must carry the binding's own identity.
                Assert.assertEquals("$id gameId seed=$seed index=$levelIndex", binding.mode.id, level.gameId)
                Assert.assertEquals(
                    "$id rulesVersion seed=$seed index=$levelIndex",
                    binding.mode.rulesVersion, level.rulesVersion,
                )
                Assert.assertEquals(
                    "$id generatorId seed=$seed index=$levelIndex",
                    binding.generator.id, level.generatorId,
                )
                Assert.assertEquals(
                    "$id generatorVersion seed=$seed index=$levelIndex",
                    binding.generator.version, level.generatorVersion,
                )
                Assert.assertEquals("$id seed echo seed=$seed index=$levelIndex", seed, level.seed)
                Assert.assertEquals("$id index echo seed=$seed index=$levelIndex", levelIndex, level.levelIndex)
                Assert.assertEquals(
                    "$id initial outcome seed=$seed index=$levelIndex",
                    Outcome.RUNNING, level.initialState.outcome,
                )
                val again = binding.generator.generate(seed, levelIndex)
                Assert.assertEquals(
                    "$id regeneration differs for seed=$seed index=$levelIndex",
                    level, again,
                )
                val cross = twin.generator.generate(seed, levelIndex)
                Assert.assertEquals(
                    "$id cross-instance generation differs for seed=$seed index=$levelIndex",
                    level, cross,
                )
                val fromRecorded = binding.generator.generate(level.seed, level.levelIndex)
                Assert.assertEquals(
                    "$id seed/index in the level does not regenerate it for seed=$seed index=$levelIndex",
                    level, fromRecorded,
                )
            }
        }
    }

    @Test
    fun `generation stays bounded for large level indices`() {
        for ((id, binding) in registry.games) {
            val level = binding.generator.generate(11L, 10_000)
            Assert.assertEquals(id, level.gameId)
            Assert.assertEquals(10_000, level.levelIndex)
        }
    }

    @Test
    fun `session factory derives stable distinct seeds per level`() {
        val factory = DefaultSessionFactory()
        val binding = registry.get("stack_sort")!!
        for (levelIndex in 0..32) {
            val session = factory.create(binding, levelIndex)
            Assert.assertEquals(
                "derived seed for level $levelIndex",
                LevelSeeds.forLevel(0x51EED5L, levelIndex),
                session.level.seed,
            )
            val again = factory.create(binding, levelIndex)
            Assert.assertEquals(session.level, again.level)
        }
        val seeds = (0..64).map { factory.create(binding, it).level.seed }
        Assert.assertEquals("derived seeds must be distinct per level", seeds.size, seeds.toSet().size)
    }

    @Test
    fun `session factory honours an explicit seed and its base seed`() {
        val explicit = DefaultSessionFactory()
        val binding = registry.get("arrow_escape")!!
        val session = explicit.create(binding, 4, seed = -987654321L)
        Assert.assertEquals(-987654321L, session.level.seed)
        Assert.assertEquals(4, session.level.levelIndex)

        val customBase = DefaultSessionFactory(baseSeed = 99L)
        val derived = customBase.create(binding, 5)
        Assert.assertEquals(LevelSeeds.forLevel(99L, 5), derived.level.seed)
    }

    @Test
    fun `session factory rejects a negative level index`() {
        Assert.assertThrows(IllegalArgumentException::class.java) {
            DefaultSessionFactory().create(registry.get("ant_art")!!, -1)
        }
    }

    @Test
    fun `session snapshot echoes binding and level metadata`() {
        for ((id, binding) in registry.games) {
            checkSnapshotMetadata(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkSnapshotMetadata(id: String, binding: GameBinding<S, A, R>) {
        val factory = DefaultSessionFactory()
        val session = factory.create(binding, 2, seed = 31337L)
        val snapshot = session.snapshot()
        Assert.assertEquals(binding.mode.id, snapshot.gameId)
        Assert.assertEquals(binding.mode.rulesVersion, snapshot.rulesVersion)
        Assert.assertEquals(binding.generator.id, snapshot.generatorId)
        Assert.assertEquals(binding.generator.version, snapshot.generatorVersion)
        Assert.assertEquals(session.level.seed, snapshot.seed)
        Assert.assertEquals(session.level.levelIndex, snapshot.levelIndex)
        Assert.assertEquals(session.controller.state, snapshot.state)
        Assert.assertEquals(binding, session.binding)
        Assert.assertEquals(session.level, session.controller.level)
    }
}