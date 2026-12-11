package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeCaptureWitnessRestoreAdversarialTest {
    @Test
    fun `witness resumes identically from first in-flight packet across varied seeds and indices`() {
        for (seed in listOf(Long.MIN_VALUE, -1L, 0L, 1L, 42L, Long.MAX_VALUE)) {
            for (index in listOf(0, 1, 17, Int.MAX_VALUE)) {
                val level = NodeCaptureGenerator().generate(seed, index)
                val original = NodeCaptureMode().create(level)
                var restored: NodeCaptureController? = null
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> {
                            assertTrue("seed=$seed index=$index", original.dispatch(step.action).accepted)
                            restored?.let { assertTrue(it.dispatch(step.action).accepted) }
                        }
                        GameWitnessStep.Work -> {
                            val result = original.step()
                            restored?.let { assertEquals(result, it.step()) }
                        }
                    }
                    restored?.let { assertEquals("seed=$seed index=$index", original.state, it.state) }
                    if (restored == null && original.state.packets.isNotEmpty()) {
                        restored = NodeCaptureController(level, original.state)
                    }
                }
                assertTrue("no in-flight snapshot for seed=$seed index=$index", restored != null)
                assertEquals(Outcome.WON, original.state.outcome)
                assertEquals(original.state, restored!!.state)
            }
        }
    }
}
