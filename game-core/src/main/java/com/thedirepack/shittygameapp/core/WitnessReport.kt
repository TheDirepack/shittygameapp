package com.thedirepack.shittygameapp.core

data class WitnessReport(
    val valid: Boolean,
    val stepsExecuted: Int,
    val reason: String? = null,
)
