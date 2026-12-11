package com.thedirepack.shittygameapp.modes.arrowescape

/** The four sweep directions an arrow can point in. */
enum class ArrowEscapeDirection(val rowDelta: Int, val columnDelta: Int) {
    UP(-1, 0),
    DOWN(1, 0),
    LEFT(0, -1),
    RIGHT(0, 1),
    ;
}
