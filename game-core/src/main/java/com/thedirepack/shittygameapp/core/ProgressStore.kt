package com.thedirepack.shittygameapp.core

interface ProgressStore {
    fun load(gameId: String): GameProgress

    /** Completion IDs must make repeated terminal persistence idempotent. */
    fun recordCompletion(progress: GameProgress, completionId: String): GameProgress
}
