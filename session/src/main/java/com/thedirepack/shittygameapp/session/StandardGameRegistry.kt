package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GameMode
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeGenerator
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeMode
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitGenerator
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitMode
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortGenerator
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortMode
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunGenerator
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunMode
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsGenerator
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsMode
import com.thedirepack.shittygameapp.modes.gatebattle.GateBattleGenerator
import com.thedirepack.shittygameapp.modes.gatebattle.GateBattleMode
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneGenerator
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneMode
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropGenerator
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropMode
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureGenerator
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureMode
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopGenerator
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopMode
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterGenerator
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterMode
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicGenerator
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicMode
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseGenerator
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseMode
import com.thedirepack.shittygameapp.modes.sandpits.SandPitsGenerator
import com.thedirepack.shittygameapp.modes.sandpits.SandPitsMode
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixGenerator
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixMode
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardGenerator
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardMode
import com.thedirepack.shittygameapp.modes.stacksort.StackSortGenerator
import com.thedirepack.shittygameapp.modes.stacksort.StackSortMode
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesGenerator
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesMode

object StandardGameRegistry {
    fun create(): DefaultGameRegistry = DefaultGameRegistry(
        listOf(
            bindingOf(AntArtMode(), AntArtLevelGeneratorAdapter(SymmetricArtGenerator())),
            bindingOf(StackSortMode, StackSortGenerator()),
            bindingOf(ArrowEscapeMode, ArrowEscapeGenerator()),
            bindingOf(BlockExitMode(), BlockExitGenerator()),
            bindingOf(ShapeBoardMode(), ShapeBoardGenerator()),
            bindingOf(TrayTriplesMode(), TrayTriplesGenerator()),
            bindingOf(ConnectPairsMode(), ConnectPairsGenerator()),
            bindingOf(RegionLogicMode(), RegionLogicGenerator()),
            bindingOf(MergeDropMode(), MergeDropGenerator()),
            bindingOf(ParkingLoopMode(), ParkingLoopGenerator()),
            bindingOf(PixelBlasterMode(), PixelBlasterGenerator()),
            bindingOf(CargoSortMode(), CargoSortGenerator()),
            bindingOf(SandPitsMode(), SandPitsGenerator()),
            bindingOf(RopeReleaseMode(), RopeReleaseGenerator()),
            bindingOf(CollectRunMode(), CollectRunGenerator()),
            bindingOf(GateBattleMode(), GateBattleGenerator()),
            bindingOf(CrowdLaneMode(), CrowdLaneGenerator()),
            bindingOf(SceneFixMode(), SceneFixGenerator()),
            bindingOf(NodeCaptureMode(), NodeCaptureGenerator()),
        ),
    )
}

private fun <S : ModeState, A, R> bindingOf(
    mode: GameMode<S, A, R>,
    generator: ModeLevelGenerator<S, A>,
): GameBinding<S, A, R> = GameBinding(mode, generator)
