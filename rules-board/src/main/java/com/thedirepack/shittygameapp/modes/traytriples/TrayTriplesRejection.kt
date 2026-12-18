package com.thedirepack.shittygameapp.modes.traytriples

/** Why a [TrayTriplesAction] was rejected. Codes surface as [com.thedirepack.shittygameapp.core.GameActionResult.rejectionCode]. */
enum class TrayTriplesRejection {
    /** The game is already won or lost; terminal states reject gameplay actions. */
    GAME_FINISHED,

    /** No item with the requested id remains on the board. */
    ITEM_NOT_FOUND,

    /** The item exists but is still locked; every completed triple thaws locked items. */
    ITEM_LOCKED,

    /** The item exists but a higher-layer item covers it on its cell. */
    ITEM_NOT_EXPOSED,
}
