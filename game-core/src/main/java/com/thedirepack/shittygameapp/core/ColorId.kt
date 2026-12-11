package com.thedirepack.shittygameapp.core

/** Palette index. Zero is not a color; null cells represent empty space. */
@JvmInline
value class ColorId(val value: Int) {
    init {
        require(value > 0)
    }
}
