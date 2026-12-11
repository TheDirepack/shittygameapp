package com.thedirepack.shittygameapp.modes.traytriples

/** Player intents. [Tap] moves an exposed board item into the tray. */
sealed interface TrayTriplesAction {
    data class Tap(val itemId: String) : TrayTriplesAction {
        init {
            require(itemId.isNotBlank()) { "item id must not be blank" }
        }
    }
}
