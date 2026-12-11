package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.*
import org.junit.Test

class ParkingLoopAdversarialTest {
    @Test fun extremeSeedsRestoreAndDeliverExactlyOnce() {
        for (seed in listOf(Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE)) for (index in listOf(0, 1, 2, 3, Int.MAX_VALUE)) {
            val level = ParkingLoopGenerator().generate(seed, index)
            val game = ParkingLoopMode().create(level, null)
            val deliveries = mutableListOf<String>()
            for ((i, step) in level.witness.withIndex()) {
                val restored = ParkingLoopMode().create(level, game.state)
                when (step) {
                    is GameWitnessStep.Action -> {
                        val a = game.dispatch(step.action)
                        assertTrue("seed=$seed index=$index step=$i", a.accepted)
                        assertEquals(a, restored.dispatch(step.action))
                    }
                    GameWitnessStep.Work -> {
                        val result = game.step()
                        assertEquals(result, restored.step())
                        deliveries += result.changes.filterIsInstance<ParkingLoopChange.CarDelivered>().map { it.carId }
                    }
                }
            }
            assertEquals(Outcome.WON, game.state.outcome)
            assertEquals(level.initialState.sourceQueue.map { it.id }.sorted(), deliveries.sorted())
        }
    }
}
