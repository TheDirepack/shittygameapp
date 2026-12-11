package com.thedirepack.shittygameapp.core

/** Minimal shared state surface; each game keeps its own typed state model. */
interface ModeState {
    val outcome: Outcome
}
