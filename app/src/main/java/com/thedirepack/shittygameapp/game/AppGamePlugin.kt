package com.thedirepack.shittygameapp.game

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** High-level genre bucket for filtering the Mode Hub. */
enum class GameCategory(val label: String) {
    ALL("All"),
    PUZZLE("Puzzle"),
    PHYSICS("Physics"),
    STRATEGY("Strategy"),
    ACTION("Action"),
}

/**
 * Self-contained descriptor for a playable minigame vertical slice.
 * Adding a new game to the app only requires implementing its ViewModel + Screen and
 * registering one [AppGamePlugin] entry in [AppGameRegistry].
 */
interface AppGamePlugin {
    val mode: PlayableMode
    val category: GameCategory
    val accentColor: Color

    /** Renders the card thumbnail preview in the Mode Hub. */
    fun drawPreview(scope: DrawScope)

    /** Optional lightweight progress badge (e.g. "Lv 3") for the Mode Hub card. */
    fun progressBadge(context: Context): String? = null

    /**
     * Renders the active game screen and synchronizes foreground/background simulation state
     * with the host [ComponentActivity] lifecycle.
     */
    @Composable
    fun Screen(
        owner: ComponentActivity,
        isForeground: Boolean,
        onBack: () -> Unit,
    )
}
