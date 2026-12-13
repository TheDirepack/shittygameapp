package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GameSnapshot
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunAction
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunGenerator
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunMode
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunTimedGenerator
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneAction
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneGenerator
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneMode
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropAction
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropGenerator
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropMode
import com.thedirepack.shittygameapp.modes.roperelease.RopeLossReason
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseAction
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseGenerator
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseMode
import com.thedirepack.shittygameapp.modes.stacksort.StackSortAction
import com.thedirepack.shittygameapp.modes.stacksort.StackSortGenerator
import com.thedirepack.shittygameapp.modes.stacksort.StackSortMode
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ModeCodecsTest {

    private val factory = DefaultSessionFactory(0x51EED5L)

    @Test
    fun `ant art snapshot codec round trips active and terminal state`() {
        val generator = SymmetricArtGenerator()
        val spec = generator.generate(7L, GenerationConfig(levelIndex = 0))
        val game = AntArtGame(spec)
        val front = game.state.queuedSources.first()
        game.dispatch(front.id)
        game.step()

        val snap = GameSnapshot(
            generatorId = spec.generatorId,
            generatorVersion = spec.generatorVersion,
            seed = spec.seed,
            levelIndex = spec.levelIndex,
            state = game.state,
        )
        val decoded = GameSnapshotCodec.decode(GameSnapshotCodec.encode(snap))
        assertEquals(snap, decoded)

        val terminal = snap.copy(state = game.state.copy(outcome = Outcome.WON))
        assertEquals(terminal, GameSnapshotCodec.decode(GameSnapshotCodec.encode(terminal)))
    }

    @Test
    fun `rope release codec round trips mid swing collectibles and terminal states`() {
        val binding = GameBinding(RopeReleaseMode(), RopeReleaseGenerator())
        val session = factory.create(binding, 3, seed = 17L)
        session.controller.dispatch(RopeReleaseAction.CutJoint("j1"))
        repeat(25) { session.controller.step() }

        val snap = session.snapshot()
        val envelope = ModeSnapshotStore.encodeEnvelope(snap, RopeReleaseCodec)
        val decoded = ModeSnapshotStore.decodeEnvelope(envelope, RopeReleaseCodec)
        assertEquals(snap, decoded)

        val restored = factory.create(binding, 3, restoredSnapshot = decoded)
        assertEquals(session.controller.state, restored.controller.state)
        repeat(10) {
            assertEquals(session.controller.step().state, restored.controller.step().state)
        }

        val lost = snap.state.copy(
            joints = snap.state.joints.map { it.copy(cut = true) },
            payload = snap.state.payload.copy(phase = com.thedirepack.shittygameapp.modes.roperelease.RopePayloadPhase.FALLING),
            outcome = Outcome.LOST,
            terminalReason = RopeLossReason.FLIGHT_LIMIT,
        )
        assertEquals(lost, RopeReleaseCodec.decode(RopeReleaseCodec.encode(lost)))
    }

    @Test
    fun `collect run codec round trips collect all and timed vector intent states`() {
        val collectBinding = GameBinding(CollectRunMode(), CollectRunGenerator())
        val collectSession = factory.create(collectBinding, 0, seed = 7L)
        collectSession.controller.dispatch(CollectRunAction.SetVectorIntent(0.6, 0.8))
        repeat(3) { collectSession.controller.step() }
        val collectSnap = collectSession.snapshot()
        assertEquals(
            collectSnap,
            ModeSnapshotStore.decodeEnvelope(
                ModeSnapshotStore.encodeEnvelope(collectSnap, CollectRunCodec),
                CollectRunCodec,
            ),
        )

        val timedBinding = GameBinding(CollectRunMode(), CollectRunTimedGenerator())
        val timedSession = factory.create(timedBinding, 1, seed = 9L)
        timedSession.controller.dispatch(CollectRunAction.SetVectorIntent(-0.8, 0.6))
        repeat(4) { timedSession.controller.step() }

        val timedSnap = timedSession.snapshot()
        val decodedTimed = ModeSnapshotStore.decodeEnvelope(
            ModeSnapshotStore.encodeEnvelope(timedSnap, CollectRunCodec),
            CollectRunCodec,
        )
        assertEquals(timedSnap, decodedTimed)
        val restored = factory.create(timedBinding, 1, restoredSnapshot = decodedTimed)
        repeat(5) {
            assertEquals(timedSession.controller.step().state, restored.controller.step().state)
        }
    }

    @Test
    fun `crowd lane codec round trips firing groups barrier and terminal outcome`() {
        val binding = GameBinding(CrowdLaneMode(), CrowdLaneGenerator())
        val session = factory.create(binding, 2, seed = 5L)
        session.controller.dispatch(CrowdLaneAction.Aim(1))
        session.controller.dispatch(CrowdLaneAction.SetFiring(true))
        repeat(3) { session.controller.step() }

        val snap = session.snapshot()
        val decoded = ModeSnapshotStore.decodeEnvelope(
            ModeSnapshotStore.encodeEnvelope(snap, CrowdLaneCodec),
            CrowdLaneCodec,
        )
        assertEquals(snap, decoded)
        val restored = factory.create(binding, 2, restoredSnapshot = decoded)
        repeat(4) {
            assertEquals(session.controller.step().state, restored.controller.step().state)
        }

        // Also verify 60fps CrowdArenaCodec round-trip.
        var arena = com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaGenerator.generate(7L, 0)
        arena = com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaMechanic.setFiring(arena, true)
        repeat(15) { arena = com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaMechanic.step(arena) }
        assertEquals(arena, CrowdArenaCodec.decode(CrowdArenaCodec.encode(arena)))
    }

    @Test
    fun `stack sort codec round trips stacks undo history and win state`() {
        val binding = GameBinding(StackSortMode, StackSortGenerator())
        val session = factory.create(binding, 0, seed = 11L)
        val from = session.controller.state.stacks.indexOfFirst { it.isNotEmpty() }
        val to = session.controller.state.stacks.indexOfFirst { it.isEmpty() }
        session.controller.dispatch(StackSortAction.Transfer(from, to))

        val snap = session.snapshot()
        val decoded = ModeSnapshotStore.decodeEnvelope(
            ModeSnapshotStore.encodeEnvelope(snap, StackSortCodec),
            StackSortCodec,
        )
        assertEquals(snap, decoded)
        val restored = factory.create(binding, 0, restoredSnapshot = decoded)
        assertEquals(session.controller.state, restored.controller.state)
    }

    @Test
    fun `merge drop codec round trips board score rng undo and terminal loss`() {
        val binding = GameBinding(MergeDropMode(), MergeDropGenerator())
        val session = factory.create(binding, 0, seed = 13L)
        DropDirection.entries.first {
            session.controller.dispatch(MergeDropAction.Slide(it)).accepted
        }
        val snap = session.snapshot()
        val decoded = ModeSnapshotStore.decodeEnvelope(
            ModeSnapshotStore.encodeEnvelope(snap, MergeDropCodec),
            MergeDropCodec,
        )
        assertEquals(snap, decoded)
        val restored = factory.create(binding, 0, restoredSnapshot = decoded)
        assertEquals(session.controller.state, restored.controller.state)

        // Also round-trip a custom terminal state without undo.
        val terminal = snap.state.copy(
            board = GridBoard(
                4,
                4,
                listOf(GridItem("t1", setOf(GridPosition(0, 0)), 2048)),
            ),
            undo = null,
            outcome = Outcome.LOST,
        )
        assertEquals(terminal, MergeDropCodec.decode(MergeDropCodec.encode(terminal)))
        assertNotNull(snap.state.undo)
    }
}
