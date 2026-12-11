package com.thedirepack.shittygameapp.mechanics.drop

enum class DropDirection(val rowDelta: Int, val columnDelta: Int) {
    DOWN(1, 0),
    UP(-1, 0),
    LEFT(0, -1),
    RIGHT(0, 1),
}
