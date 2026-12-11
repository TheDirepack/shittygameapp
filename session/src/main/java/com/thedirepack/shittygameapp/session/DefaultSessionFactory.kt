package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.ModeSnapshot
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.SessionFactory
import com.thedirepack.shittygameapp.levelgen.LevelSeeds

class DefaultSessionFactory(
    private val baseSeed: Long = 0x51EED5L,
) : SessionFactory {
    override fun <S : ModeState, A, R> create(
        binding: GameBinding<S, A, R>,
        levelIndex: Int,
        seed: Long?,
        restoredSnapshot: ModeSnapshot<S>?,
    ): ModeSession<S, A, R> {
        require(levelIndex >= 0)
        if (restoredSnapshot != null) {
            require(restoredSnapshot.gameId == binding.mode.id) { "snapshot game ID mismatch" }
            require(restoredSnapshot.rulesVersion == binding.mode.rulesVersion) { "snapshot rules version mismatch" }
            require(restoredSnapshot.generatorId == binding.generator.id) { "snapshot generator ID mismatch" }
            require(restoredSnapshot.generatorVersion == binding.generator.version) { "snapshot generator version mismatch" }
            require(restoredSnapshot.levelIndex == levelIndex) { "snapshot level index mismatch" }
            require(seed == null || seed == restoredSnapshot.seed) { "explicit seed conflicts with snapshot" }
        }
        val actualSeed = restoredSnapshot?.seed ?: seed ?: LevelSeeds.forLevel(baseSeed, levelIndex)
        val level = binding.generator.generate(actualSeed, levelIndex)
        val controller = binding.mode.create(level, restoredSnapshot?.state)
        return DefaultModeSession(binding, level, controller)
    }
}
