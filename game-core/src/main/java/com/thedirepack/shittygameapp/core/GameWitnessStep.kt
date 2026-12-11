package com.thedirepack.shittygameapp.core

sealed interface GameWitnessStep<out A> {
    data class Action<A>(val action: A) : GameWitnessStep<A>

    data object Work : GameWitnessStep<Nothing>
}
