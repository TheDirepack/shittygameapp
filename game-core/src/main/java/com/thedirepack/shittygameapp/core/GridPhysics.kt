package com.thedirepack.shittygameapp.core

interface GridPhysics {
    val id: String

    /** Returns a settled grid without changing per-color mass. */
    fun settle(grid: PixelGrid): PixelGrid
}
