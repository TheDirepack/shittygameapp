package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Complete, immutable state of a gate battle.
 *
 * Every fact needed to continue a game is carried here (gate pool, track
 * assignments, remaining waves, shot budget, in-flight pipeline, tick), so
 * restoring this state reproduces all future behavior exactly.
 *
 * Invariants enforced in [init]:
 * - gate ids are unique; track assignments reference pool gates;
 * - at most one in-flight group per slot, strengths within `[1, cap]`;
 * - `firedCount == shotsTotal - shotsRemaining`;
 * - WON means every wave is destroyed with an empty pipeline; LOST means
 *   waves remain with no shots and nothing in flight; a RUNNING state can
 *   still change the outcome (a shot is left or something is in flight).
 */
data class GateBattleState(
    val availableGates: List<GateDef>,
    val trackSlots: Int,
    val assignedGates: List<String?>,
    val waveDefenses: List<Int>,
    val shotsTotal: Int,
    val shotsRemaining: Int,
    val baseStrength: Int,
    val strengthCap: Int,
    val groups: List<InFlightGroup> = emptyList(),
    val firedCount: Int = 0,
    val wavesDestroyed: Int = 0,
    val damageDealt: Long = 0L,
    val dissolvedCount: Int = 0,
    val tick: Long = 0L,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {

    init {
        require(availableGates.isNotEmpty() && availableGates.size <= MAX_GATES) {
            "gate pool must hold 1..$MAX_GATES gates"
        }
        require(availableGates.map { it.id }.distinct().size == availableGates.size) {
            "gate ids must be unique"
        }
        require(trackSlots in MIN_TRACK_SLOTS..MAX_TRACK_SLOTS) {
            "track slots out of range: $trackSlots"
        }
        require(assignedGates.size == trackSlots) { "assignment size must match track slots" }
        require(assignedGates.all { gateId -> gateId == null || availableGates.any { it.id == gateId } }) {
            "assigned gates must reference pool gates"
        }
        require(waveDefenses.size <= MAX_WAVES) {
            "waves must hold at most $MAX_WAVES defenses"
        }
        require(waveDefenses.all { it in 1..MAX_WAVE_DEFENSE }) {
            "wave defense out of range"
        }
        require(shotsTotal in 1..MAX_SHOTS) { "shots total out of range: $shotsTotal" }
        require(shotsRemaining in 0..shotsTotal) { "shots remaining out of range" }
        require(baseStrength in 1..MAX_BASE_STRENGTH) { "base strength out of range" }
        require(strengthCap in baseStrength..MAX_STRENGTH_CAP) {
            "cap must be at least the base strength"
        }
        require(groups.size <= trackSlots) { "more groups than track slots" }
        require(groups.map { it.slot }.distinct().size == groups.size) {
            "at most one group per slot"
        }
        require(groups.all { it.slot in 0 until trackSlots && it.strength <= strengthCap }) {
            "group slot or strength out of range"
        }
        require(firedCount == shotsTotal - shotsRemaining) {
            "firedCount must equal shotsTotal - shotsRemaining"
        }
        when (outcome) {
            Outcome.WON -> {
                require(waveDefenses.isEmpty()) { "won state must have every wave destroyed" }
                require(groups.isEmpty()) { "won state must have an empty pipeline" }
            }
            Outcome.LOST -> {
                require(waveDefenses.isNotEmpty()) { "lost state must still face waves" }
                require(shotsRemaining == 0 && groups.isEmpty()) {
                    "lost state must be out of shots with nothing in flight"
                }
            }
            Outcome.RUNNING -> {
                require(waveDefenses.isNotEmpty()) { "running state must still face waves" }
                require(shotsRemaining > 0 || groups.isNotEmpty()) {
                    "running state must have a shot left or something in flight"
                }
            }
        }
    }

    /** Waves still standing, in attack order; the head is the current target. */
    val currentDefense: Int?
        get() = waveDefenses.firstOrNull()

    companion object {
        const val MIN_TRACK_SLOTS: Int = 1
        const val MAX_TRACK_SLOTS: Int = 4
        const val MAX_GATES: Int = 12
        const val MAX_WAVES: Int = 8
        const val MAX_WAVE_DEFENSE: Int = 100_000
        const val MAX_SHOTS: Int = 64
        const val MAX_BASE_STRENGTH: Int = 1_000
        const val MAX_STRENGTH_CAP: Int = 100_000

        /** The slot a fired group enters; it must be free when firing. */
        const val ENTRANCE_SLOT: Int = 0
    }
}
