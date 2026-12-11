package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/** stack_sort: sort mixed colored items into complete, homogeneous stacks. */
object StackSortMode : GameMode<StackSortState, StackSortAction, StackSortChange> {
    const val ID = "stack_sort"

    override val id: String = ID
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<StackSortState, StackSortAction>,
        restoredState: StackSortState?,
    ): GameController<StackSortState, StackSortAction, StackSortChange> =
        StackSortController(level, restoredState)
}
