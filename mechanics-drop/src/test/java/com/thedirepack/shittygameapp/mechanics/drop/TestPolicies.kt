package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/** Payload shared by both consumer policies in this module's tests. */
data class TestBlock(val loose: Boolean)

/** Consumer A, falling-blocks style: every body on the board is loose cargo. */
class FallingBlocksPolicy : DropPolicy<TestBlock> {
    override fun isMovable(item: GridItem<TestBlock>): Boolean = true
}

/** Consumer B, anchored-stack style: anchored bodies are bolted down and never move. */
class AnchoredStackPolicy : DropPolicy<TestBlock> {
    override fun isMovable(item: GridItem<TestBlock>): Boolean = item.value.loose
}
