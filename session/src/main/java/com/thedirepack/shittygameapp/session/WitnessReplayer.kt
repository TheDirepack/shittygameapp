package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.WitnessReport

object WitnessReplayer {
    fun <S : ModeState, A, R> replay(
        mode: GameMode<S, A, R>,
        level: GameLevel<S, A>,
    ): WitnessReport {
        val controller = mode.create(level)
        for ((index, step) in level.witness.withIndex()) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    if (!result.accepted) {
                        return WitnessReport(false, index, "action rejected: ${result.rejectionCode}")
                    }
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        val outcome = controller.state.outcome
        return if (outcome == Outcome.WON) {
            WitnessReport(true, level.witness.size)
        } else {
            WitnessReport(false, level.witness.size, "witness ended in $outcome")
        }
    }
}
