package com.thedirepack.shittygameapp.core

sealed interface WitnessStep {
    data class Dispatch(val sourceId: String) : WitnessStep

    data object Work : WitnessStep
}
