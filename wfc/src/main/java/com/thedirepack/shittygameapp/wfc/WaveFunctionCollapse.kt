package com.thedirepack.shittygameapp.wfc

interface WaveFunctionCollapse {
    /** Deterministically collapses a grid or reports a contradiction within bounded work. */
    fun generate(config: WfcConfig): WfcResult
}
