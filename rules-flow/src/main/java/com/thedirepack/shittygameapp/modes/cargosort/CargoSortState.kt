package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a cargo_sort run.
 *
 * The loop is [loopSize] ordered slots travelled in increasing index order, wrapping from
 * the last slot back to slot 0. [loop] holds one entry per slot — null for empty, otherwise
 * the single cargo box occupying it — so loop capacity is exactly one box per slot
 * ([loopOccupancy] is the flat color view). Every tick all boxes rotate one slot forward
 * synchronously, including a completely full ring (delegated to the canonical
 * `SynchronousTransportMechanic`).
 *
 * Sources and receivers are fixed structures whose only mutable parts travel inside them
 * (source queues and receiver delivered counts), so this one type carries the whole game:
 * restoring a snapshot preserves loop occupancy, box ids, queues, demand, tick, and
 * outcome verbatim. Loop-only behavior: there is no dock or holding area besides the loop
 * and the source queues.
 *
 * [outcome] is preserved verbatim on restore and is never recomputed by the controller
 * for a restored state. cargo_sort has no loss condition — a full but moving loop is not
 * a failure — so [Outcome.LOST] never occurs.
 */
data class CargoSortState(
    val loopSize: Int,
    val maxBatchSize: Int,
    val loop: List<CargoSortBox?>,
    val sources: List<CargoSortSource>,
    val receivers: List<CargoSortReceiver>,
    val nextBoxId: Int = 0,
    val tick: Long = 0,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {

    /** Color of the box on each slot, 0 for empty; same length and order as [loop]. */
    val loopOccupancy: List<Int>
        get() = loop.map { box -> box?.color ?: 0 }

    init {
        require(loopSize in MIN_LOOP_SIZE..MAX_LOOP_SIZE) {
            "loopSize must be in $MIN_LOOP_SIZE..$MAX_LOOP_SIZE but was $loopSize"
        }
        require(maxBatchSize in 1..loopSize) {
            "maxBatchSize must be in 1..loopSize ($loopSize) but was $maxBatchSize"
        }
        require(loop.size == loopSize) { "loop must hold $loopSize entries but held ${loop.size}" }
        require(loop.filterNotNull().map { it.id }.toSet().size == loop.count { it != null }) {
            "in-flight box ids must be unique"
        }
        require(loop.all { box -> box == null || box.color >= 1 }) {
            "loop boxes may only carry positive colors"
        }
        require(nextBoxId in 0..MAX_BOX_IDS) {
            "nextBoxId must be in 0..$MAX_BOX_IDS but was $nextBoxId"
        }
        require(nextBoxId >= loop.count { it != null }) {
            "nextBoxId must cover every in-flight box"
        }
        require(tick >= 0) { "tick must be >= 0 but was $tick" }

        require(sources.isNotEmpty()) { "at least one source is required" }
        require(sources.all { it.id.isNotBlank() }) { "source ids must not be blank" }
        require(sources.map { it.id }.toSet().size == sources.size) { "source ids must be unique" }
        require(sources.all { it.entranceSlot in 0 until loopSize }) { "entrance slot out of range" }
        require(sources.map { it.entranceSlot }.toSet().size == sources.size) {
            "entrance slots must be distinct"
        }
        for (source in sources) {
            require(source.queue.size <= MAX_QUEUE_LENGTH) {
                "source ${source.id} queue exceeds $MAX_QUEUE_LENGTH entries"
            }
            require(source.queue.all { it >= 1 }) {
                "source ${source.id} queue contains a non-positive color"
            }
        }

        require(receivers.isNotEmpty()) { "at least one receiver is required" }
        require(receivers.all { it.id.isNotBlank() }) { "receiver ids must not be blank" }
        require(receivers.map { it.id }.toSet().size == receivers.size) { "receiver ids must be unique" }
        require(receivers.all { it.slot in 0 until loopSize }) { "receiver slot out of range" }
        require(receivers.map { it.slot }.toSet().size == receivers.size) { "receiver slots must be distinct" }
        val entranceSlots = sources.map { it.entranceSlot }.toSet()
        require(receivers.none { it.slot in entranceSlots }) {
            "receiver slots must not coincide with source entrances"
        }
        for (receiver in receivers) {
            require(receiver.color >= 1) { "receiver ${receiver.id} color must be positive" }
            require(receiver.demand >= 0) { "receiver ${receiver.id} demand must be >= 0" }
            require(receiver.delivered in 0..receiver.demand) {
                "receiver ${receiver.id} delivered count out of range"
            }
        }

        checkConservation()

        when (outcome) {
            Outcome.RUNNING -> require(!CargoSortRules.isWon(this)) {
                "RUNNING state already satisfies the win condition"
            }
            Outcome.WON -> require(CargoSortRules.isWon(this)) {
                "WON state does not satisfy the win condition"
            }
            Outcome.LOST -> throw IllegalArgumentException("cargo_sort has no loss outcome")
        }
    }

    /** Per-color conservation: queued + in-flight cargo equals remaining receiver demand. */
    private fun checkConservation() {
        val supply = HashMap<Int, Int>()
        for (box in loop) if (box != null) supply.merge(box.color, 1, Int::plus)
        for (source in sources) for (color in source.queue) supply.merge(color, 1, Int::plus)
        val remaining = HashMap<Int, Int>()
        for (receiver in receivers) {
            remaining.merge(receiver.color, receiver.demand - receiver.delivered, Int::plus)
        }
        for (color in supply.keys + remaining.keys) {
            require((supply[color] ?: 0) == (remaining[color] ?: 0)) {
                "per-color conservation broken for color $color: " +
                    "queued+inFlight=${supply[color] ?: 0} remainingDemand=${remaining[color] ?: 0}"
            }
        }
    }

    companion object {
        /** Domain bounds for the loop; the generator works in the smaller 8..12 window. */
        const val MIN_LOOP_SIZE = 2
        const val MAX_LOOP_SIZE = 64

        /** Upper bound on a single source queue, keeping generated states bounded. */
        const val MAX_QUEUE_LENGTH = 64

        /** Upper bound on the box-id counter, keeping generated states bounded. */
        const val MAX_BOX_IDS = 1_000_000
    }
}
