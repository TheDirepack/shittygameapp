package com.thedirepack.shittygameapp.core

/** Game-specific persistence adapter; no arbitrary object-graph serialization. */
interface ModeStateCodec<S : ModeState> {
    fun encode(state: S): String

    fun decode(encoded: String): S
}
