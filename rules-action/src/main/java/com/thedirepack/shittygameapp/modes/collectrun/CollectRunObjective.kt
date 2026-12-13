package com.thedirepack.shittygameapp.modes.collectrun

/** Completion policy for a collector level. Time is measured in logical steps. */
sealed interface CollectRunObjective {
    data object CollectAll : CollectRunObjective

    data class TimedScore(val target: Long, val timeLimitTicks: Long) : CollectRunObjective {
        init {
            require(target > 0) { "target must be positive" }
            require(timeLimitTicks > 0) { "time limit must be positive" }
        }
    }
}
