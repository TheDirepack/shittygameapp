package com.thedirepack.shittygameapp.modes.collectrun

/** Four-way movement intent. [NONE] is an explicit pause: a step with [NONE] never moves. */
enum class CollectRunDirection(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0),
    NONE(0, 0),
}
