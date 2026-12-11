package com.thedirepack.shittygameapp.wfc

import com.thedirepack.shittygameapp.core.PixelGrid

sealed interface WfcResult {
    data class Success(val grid: PixelGrid) : WfcResult

    data class Contradiction(val reason: String) : WfcResult
}
