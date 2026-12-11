package com.thedirepack.shittygameapp.modes.pixelblaster

/** Player intents for pixel_blaster. Placement onto the belt is the only decision; firing is automatic. */
sealed interface PixelBlasterAction {
    /** Load the next queued blaster onto the belt. Only the first queued blaster may be dispatched. */
    data class Dispatch(val blasterId: String) : PixelBlasterAction
}
