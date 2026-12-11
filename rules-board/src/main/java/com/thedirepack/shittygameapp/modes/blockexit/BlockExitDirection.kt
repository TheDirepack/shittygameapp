package com.thedirepack.shittygameapp.modes.blockexit

/** Cardinal slide direction. Also selects the boundary side and exit orientation. */
enum class Direction(val rowDelta: Int, val columnDelta: Int) {
    UP(-1, 0),
    DOWN(1, 0),
    LEFT(0, -1),
    RIGHT(0, 1),
}
