package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep

/**
 * Shared fixtures for the scenefix tests: a tiny hand-authored 6x6 scene plus helpers
 * to build levels and replay witnesses through the real controller.
 */
internal object SceneFixFixtures {

    const val WIDTH = 6
    const val HEIGHT = 6

    /** Five target cells of the draw fix. */
    val drawTarget: Set<SceneCell> = setOf(
        SceneCell(0, 0),
        SceneCell(0, 1),
        SceneCell(1, 0),
        SceneCell(1, 1),
        SceneCell(2, 0),
    )

    fun tinyState(maxMistakes: Int = 3): SceneFixState {
        val tools = listOf(
            SceneTool("pencil-red", SceneToolKind.PENCIL, colorId = 1),
            SceneTool("pencil-blue", SceneToolKind.PENCIL, colorId = 2),
            SceneTool("eraser", SceneToolKind.ERASER),
            SceneTool("place-cup", SceneToolKind.PLACE_ITEM, itemId = "cup"),
        )
        val regions = listOf(
            SceneRegion("exact", "Exact", "custom", drawTarget),
            SceneRegion("four", "Four of five", "custom",
                setOf(SceneCell(0, 0), SceneCell(0, 1), SceneCell(1, 0), SceneCell(1, 1))),
            SceneRegion("three", "Three of five", "custom",
                setOf(SceneCell(0, 0), SceneCell(0, 1), SceneCell(1, 0))),
            SceneRegion("two", "Two of five", "custom", setOf(SceneCell(0, 0), SceneCell(0, 1))),
            SceneRegion("marks", "Marks", "custom", setOf(SceneCell(4, 0), SceneCell(4, 1))),
            SceneRegion("marks_partial", "Marks partial", "custom", setOf(SceneCell(4, 0))),
            SceneRegion("shelf", "Shelf", "custom", setOf(SceneCell(3, 3), SceneCell(3, 4))),
            SceneRegion("elsewhere", "Elsewhere", "custom", setOf(SceneCell(5, 5))),
        )
        val fixes = listOf(
            FixSpec("fix-draw", SceneFixKind.DRAW, "pencil-red", "exact", drawTarget, 0.6),
            FixSpec("fix-erase", SceneFixKind.ERASE, "eraser", "marks", setOf(SceneCell(4, 0), SceneCell(4, 1)), 1.0),
            FixSpec("fix-place", SceneFixKind.PLACE, "place-cup", "shelf", setOf(SceneCell(3, 3)), 1.0),
        )
        return SceneFixState(
            templateId = "tiny",
            width = WIDTH,
            height = HEIGHT,
            tools = tools,
            regions = regions,
            fixes = fixes,
            maxMistakes = maxMistakes,
        )
    }

    fun levelOf(
        state: SceneFixState,
        seed: Long = 42L,
        levelIndex: Int = 0,
        witness: List<GameWitnessStep<SceneFixAction>> = emptyList(),
    ): GameLevel<SceneFixState, SceneFixAction> = GameLevel(
        gameId = "scene_fix",
        rulesVersion = 1,
        generatorId = "scene_fix",
        generatorVersion = 1,
        seed = seed,
        levelIndex = levelIndex,
        initialState = state,
        witness = witness,
    )

    fun controller(
        maxMistakes: Int = 3,
        restoredState: SceneFixState? = null,
        witness: List<GameWitnessStep<SceneFixAction>> = emptyList(),
        state: SceneFixState = tinyState(maxMistakes),
    ): SceneFixController = SceneFixController(levelOf(state, witness = witness), restoredState)

    /** Applies every witness step through the real controller; returns the finished controller. */
    fun replay(
        level: GameLevel<SceneFixState, SceneFixAction>,
        mode: SceneFixMode = SceneFixMode(),
    ): GameController<SceneFixState, SceneFixAction, SceneFixChange> {
        val game = mode.create(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = game.dispatch(step.action)
                    require(result.accepted) { "witness action rejected: $step (${result.rejectionCode})" }
                }

                GameWitnessStep.Work -> game.step()
            }
        }
        return game
    }
}