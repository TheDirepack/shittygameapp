package com.thedirepack.shittygameapp.core

interface AntArtController {
    val level: LevelSpec
    val state: GameState

    fun dispatch(sourceId: String): ActionResult

    /** Advances every eligible active job once in stable job order. */
    fun step(): StepResult
}
