package com.thedirepack.shittygameapp.modes.collectrun

/**
 * Player intents for collect_run. Dispatching an action only changes the declared intent;
 * logical movement happens exclusively inside [com.thedirepack.shittygameapp.core.GameController.step].
 */
sealed interface CollectRunAction {
    /** Set the direction the collector wants to move on subsequent steps. [CollectRunDirection.NONE] pauses. */
    data class SetIntent(val direction: CollectRunDirection) : CollectRunAction
}
