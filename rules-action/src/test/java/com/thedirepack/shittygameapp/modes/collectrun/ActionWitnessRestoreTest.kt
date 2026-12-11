package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.*
import com.thedirepack.shittygameapp.modes.gatebattle.*
import com.thedirepack.shittygameapp.modes.roperelease.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionWitnessRestoreTest {
    private fun <S : ModeState, A, R> verify(mode: GameMode<S, A, R>, level: GameLevel<S, A>) {
        val direct = mode.create(level)
        for ((index, step) in level.witness.withIndex()) {
            val restored = mode.create(level, direct.state)
            when (step) {
                is GameWitnessStep.Action -> {
                    val a = direct.dispatch(step.action)
                    val b = restored.dispatch(step.action)
                    assertTrue("${level.gameId} seed=${level.seed} prefix=$index", a.accepted)
                    assertEquals(a, b)
                }
                GameWitnessStep.Work -> assertEquals(direct.step(), restored.step())
            }
            assertEquals(direct.state, restored.state)
        }
        assertEquals(Outcome.WON, direct.state.outcome)
    }

    @Test
    fun `every witness prefix resumes with identical behavior`() {
        for (seed in listOf(Long.MIN_VALUE, 0L, Long.MAX_VALUE)) {
            for (index in listOf(0, 1, 2, 12)) {
                verify(RopeReleaseMode(), RopeReleaseGenerator().generate(seed, index))
                verify(CollectRunMode(), CollectRunGenerator().generate(seed, index))
                verify(GateBattleMode(), GateBattleGenerator().generate(seed, index))
            }
        }
    }
}
