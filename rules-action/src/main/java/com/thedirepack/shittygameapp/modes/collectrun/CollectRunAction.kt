package com.thedirepack.shittygameapp.modes.collectrun

/**
 * Player intents for collect_run. Dispatching an action only changes the declared intent;
 * logical movement happens exclusively inside [com.thedirepack.shittygameapp.core.GameController.step].
 */
sealed interface CollectRunAction {
    /** Set the direction the collector wants to move on subsequent steps. [CollectRunDirection.NONE] pauses. */
    data class SetIntent(val direction: CollectRunDirection) : CollectRunAction

    /** Set a two-axis movement intent with magnitude at most one. Zero stops movement. */
    data class SetVectorIntent(val x: Double, val y: Double) : CollectRunAction {
        init {
            require(x.isFinite() && y.isFinite() && x * x + y * y <= 1.0 + 1e-12) {
                "movement intent must be finite and have magnitude at most one"
            }
        }
    }
}
