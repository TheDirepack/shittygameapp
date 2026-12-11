package com.thedirepack.shittygameapp.modes.collectrun

import kotlin.math.floor

/** Converts a continuous position into its containing zero-based board cell. */
internal fun floorCell(value: Double): Int = floor(value).toInt()
