package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.DistanceConstraints
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.LineSegment
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RopeBarrierTetherTest {

    @Test
    fun `tethered swing contacting vertical wall neither penetrates nor stretches tether`() {
        val anchor = RopeAnchor("right", units(70), units(10))
        val wall = RopeBarrier("wall", units(58), units(15), units(62), units(80))
        val world = RopeFixtures.world(barriers = listOf(wall)).copy(
            anchors = listOf(RopeAnchor("left", units(30), units(10)), anchor),
        )
        val initial = RopeReleaseState(
            world = world,
            joints = listOf(RopeJoint("left", "left"), RopeJoint("right", "right")),
            payload = RopePayload(units(48), units(20)),
        )
        val controller = RopeFixtures.controllerFor(initial)
        assertTrue(controller.dispatch(RopeReleaseAction.CutJoint("left")).accepted)

        val tetherLength = controller.state.joints.first { it.id == "right" }.length!!
        var sawContact = false
        var restoredDuringContact: RopeReleaseController? = null

        repeat(90) { tickIndex ->
            val stepped = controller.step()
            if (restoredDuringContact != null) {
                restoredDuringContact.step()
                assertEquals("tick $tickIndex restore diverged", controller.state, restoredDuringContact.state)
            }
            if (stepped.changes.any { it is RopeReleaseChange.BarrierContact }) {
                sawContact = true
                if (restoredDuringContact == null) {
                    restoredDuringContact = RopeReleaseController(controller.level, stepped.state)
                }
            }
            val p = controller.state.payload
            val noWallPenetration =
                p.x <= wall.minX - world.payloadRadius ||
                    p.x >= wall.maxX + world.payloadRadius ||
                    p.y <= wall.minY - world.payloadRadius ||
                    p.y >= wall.maxY + world.payloadRadius
            assertTrue("payload penetrated wall at x=${p.x}, y=${p.y}", noWallPenetration)
            val dist = StrictMath.hypot((p.x - anchor.x).toDouble(), (p.y - anchor.y).toDouble())
            assertTrue("tether stretched: $dist > $tetherLength", dist <= tetherLength + 2.0)
        }
        assertTrue("expected barrier contact during swing", sawContact)
        assertTrue(restoredDuringContact != null)
    }

    @Test
    fun `tethered payload wedged between floor and taut tether stays safe and never penetrates`() {
        val anchor = RopeAnchor("top", units(50), units(10))
        val floor = RopeBarrier("floor", units(35), units(33), units(65), units(38))
        val world = RopeFixtures.world(barriers = listOf(floor)).copy(
            anchors = listOf(RopeAnchor("side", units(20), units(10)), anchor),
        )
        val initial = RopeReleaseState(
            world = world,
            joints = listOf(RopeJoint("side", "side"), RopeJoint("top", "top")),
            payload = RopePayload(units(60), units(28)),
        )
        val controller = RopeFixtures.controllerFor(initial)
        controller.dispatch(RopeReleaseAction.CutJoint("side"))
        val tetherLength = controller.state.joints.first { it.id == "top" }.length!!

        repeat(40) {
            controller.step()
            val p = controller.state.payload
            assertTrue("payload fell into floor: y=${p.y}", p.y <= floor.minY - world.payloadRadius)
            val dist = StrictMath.hypot((p.x - anchor.x).toDouble(), (p.y - anchor.y).toDouble())
            assertTrue("tether stretched on floor slide: $dist > $tetherLength", dist <= tetherLength + 2.0)
        }
    }

    @Test
    fun `dual tether wedge between horizontal barriers never violates either tether`() {
        val leftAnchor = RopeAnchor("a1", units(35), units(10))
        val rightAnchor = RopeAnchor("a2", units(65), units(10))
        val ceiling = RopeBarrier("ceil", units(40), units(10), units(60), units(14))
        val wall = RopeBarrier("wall", units(54), units(15), units(58), units(50))
        val world = RopeFixtures.world(barriers = listOf(ceiling, wall)).copy(
            anchors = listOf(RopeAnchor("a0", units(20), units(10)), leftAnchor, rightAnchor),
        )
        val initial = RopeReleaseState(
            world = world,
            joints = listOf(RopeJoint("j0", "a0"), RopeJoint("j1", "a1"), RopeJoint("j2", "a2")),
            payload = RopePayload(units(48), units(26)),
        )
        val controller = RopeFixtures.controllerFor(initial)
        controller.dispatch(RopeReleaseAction.CutJoint("j0"))
        val len1 = controller.state.joints[1].length!!
        val len2 = controller.state.joints[2].length!!

        repeat(30) {
            controller.step()
            val p = controller.state.payload
            val d1 = DistanceConstraints.distance(p.x, p.y, leftAnchor.x, leftAnchor.y)
            val d2 = DistanceConstraints.distance(p.x, p.y, rightAnchor.x, rightAnchor.y)
            assertTrue("d1=$d1 > $len1", d1 <= len1 + 2L)
            assertTrue("d2=$d2 > $len2", d2 <= len2 + 2L)
        }
    }

    @Test
    fun `collectibles collect once, survive restore, and are never double collected`() {
        val world = RopeFixtures.world(
            receiver = RopeReceiver("receiver", units(40), units(140), units(60), units(152)),
        ).copy(
            collectibles = listOf(
                RopeCollectible("c1", units(50), units(50)),
                RopeCollectible("c2", units(50), units(95)),
            ),
        )
        val controller = RopeFixtures.controllerFor(RopeFixtures.suspendedState(world, y = units(20)))
        controller.dispatch(RopeReleaseAction.CutJoint("j1"))

        val collectedChanges = ArrayList<RopeReleaseChange.CollectibleCollected>()
        var restoredAfterFirst: RopeReleaseController? = null

        while (controller.state.outcome == Outcome.RUNNING) {
            val step = controller.step()
            val hits = step.changes.filterIsInstance<RopeReleaseChange.CollectibleCollected>()
            collectedChanges += hits
            if (restoredAfterFirst == null && controller.state.collectedIds.contains("c1")) {
                restoredAfterFirst = RopeReleaseController(controller.level, controller.state)
            }
        }
        assertEquals(Outcome.WON, controller.state.outcome)
        assertEquals(setOf("c1", "c2"), controller.state.collectedIds)
        assertEquals(listOf("c1", "c2"), collectedChanges.map { it.collectibleId })
        assertEquals(listOf(1, 2), collectedChanges.map { it.collectedCount })

        val restored = restoredAfterFirst!!
        while (restored.state.outcome == Outcome.RUNNING) {
            restored.step()
        }
        assertEquals(controller.state, restored.state)
    }

    @Test
    fun `swipe maps to crossed uncut joints in traversal order and ignores already cut`() {
        val world = RopeFixtures.world(
            receiver = RopeReceiver("receiver", units(40), units(140), units(60), units(152)),
        ).copy(
            anchors = listOf(
                RopeAnchor("a1", units(25), units(10)),
                RopeAnchor("a2", units(50), units(10)),
                RopeAnchor("a3", units(75), units(10)),
            ),
        )
        val initial = RopeReleaseState(
            world = world,
            joints = listOf(RopeJoint("j1", "a1"), RopeJoint("j2", "a2"), RopeJoint("j3", "a3")),
            payload = RopePayload(units(50), units(40)),
        )
        val leftToRight = LineSegment(units(20).toDouble(), units(25).toDouble(), units(80).toDouble(), units(25).toDouble())
        val rightToLeft = LineSegment(units(80).toDouble(), units(25).toDouble(), units(20).toDouble(), units(25).toDouble())

        assertEquals(listOf("j1", "j2", "j3"), RopeSwipe.crossedJointIds(initial, leftToRight))
        assertEquals(listOf("j3", "j2", "j1"), RopeSwipe.crossedJointIds(initial, rightToLeft))

        val c1 = RopeFixtures.controllerFor(initial)
        val cutFirst = RopeSwipe.applySwipe(c1, LineSegment(units(20).toDouble(), units(25).toDouble(), units(45).toDouble(), units(25).toDouble()))
        assertEquals(listOf("j1"), cutFirst)
        assertEquals(RopePayloadPhase.SUSPENDED, c1.state.payload.phase)

        // Swiping across all three now cuts only the remaining two, ignoring already-cut j1.
        val cutRest = RopeSwipe.applySwipe(c1, rightToLeft)
        assertEquals(listOf("j3", "j2"), cutRest)
        assertEquals(RopePayloadPhase.FALLING, c1.state.payload.phase)
        assertFalse(RopeSwipe.applySwipe(c1, leftToRight).isNotEmpty())
    }

    @Test
    fun `pendulum swing template wins via interleaved cut work cut witness across 100 seeds`() {
        val generator = RopeReleaseGenerator()
        val mode = RopeReleaseMode()

        for (levelIndex in intArrayOf(3, 7)) {
            for (seed in 0L until 100L) {
                val level = generator.generate(seed, levelIndex)
                assertEquals(level, generator.generate(seed, levelIndex))
                val actions = level.witness.filterIsInstance<GameWitnessStep.Action<RopeReleaseAction>>()
                assertEquals(2, actions.size)
                assertEquals(RopeReleaseAction.CutJoint("j1"), actions[0].action)
                assertEquals(RopeReleaseAction.CutJoint("j2"), actions[1].action)
                assertTrue(
                    "expected swing ticks between cuts for seed=$seed index=$levelIndex",
                    level.witness.indexOf(actions[1]) > 1,
                )

                val controller = mode.create(level)
                val secondCutPos = level.witness.indexOf(actions[1])
                var restoredMidSwing: com.thedirepack.shittygameapp.core.GameController<RopeReleaseState, RopeReleaseAction, RopeReleaseChange>? = null

                for ((stepIdx, step) in level.witness.withIndex()) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(controller.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> controller.step()
                    }
                    if (stepIdx == secondCutPos - 1) {
                        assertEquals(RopePayloadPhase.SUSPENDED, controller.state.payload.phase)
                        assertTrue(controller.state.payload.vx != 0L || controller.state.payload.vy != 0L)
                        restoredMidSwing = mode.create(level, controller.state)
                        assertEquals(controller.state, restoredMidSwing.state)
                    }
                }
                assertEquals("seed=$seed index=$levelIndex", Outcome.WON, controller.state.outcome)
                assertTrue("expected stars collected", controller.state.collectedIds.isNotEmpty())

                val restored = restoredMidSwing!!
                for (step in level.witness.drop(secondCutPos)) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(restored.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> restored.step()
                    }
                }
                assertEquals("mid-swing restore diverged for seed=$seed index=$levelIndex", controller.state, restored.state)
            }
        }
    }
}
