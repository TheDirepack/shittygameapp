package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.ModeSnapshot
import com.thedirepack.shittygameapp.core.ModeState

class DefaultModeSession<S : ModeState, A, R>(
    override val binding: GameBinding<S, A, R>,
    override val level: GameLevel<S, A>,
    override val controller: GameController<S, A, R>,
) : ModeSession<S, A, R> {
    override fun snapshot(): ModeSnapshot<S> = ModeSnapshot(
        gameId = binding.mode.id,
        rulesVersion = binding.mode.rulesVersion,
        generatorId = binding.generator.id,
        generatorVersion = binding.generator.version,
        seed = level.seed,
        levelIndex = level.levelIndex,
        state = controller.state,
    )
}
