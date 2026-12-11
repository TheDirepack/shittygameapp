package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a parking-loop level.
 *
 * The ring holds [slotCount] ordered slots; a tick advances every car one slot forward
 * with wrap-around, synchronously. [ring] is indexed by slot; null is a free slot.
 * [entrances] are the ring slots that accept dispatched cars. [ports] keeps the stable
 * port order used when consuming cars. [sourceQueue] holds the waiting cars in dispatch
 * order; the access predicate only ever exposes its head.
 *
 * Conservation invariant: for every color, the total remaining port demand equals the
 * number of cars of that color still on the ring or in the queue. Every accepted
 * transition preserves it, so demand can never exceed supply and the game always ends
 * in WON once every car has been delivered. There is no loss condition: a full ring
 * that keeps circulating is not a failure and never ends the game.
 *
 * [outcome] is stored, never recomputed, so a restored state keeps whatever outcome it
 * was saved with.
 */
data class ParkingLoopState(
    val slotCount: Int,
    val entrances: List<Int>,
    val ports: List<ParkingLoopPort>,
    val ring: List<ParkingLoopCar?>,
    val sourceQueue: List<ParkingLoopCar>,
    val tick: Int = 0,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(slotCount >= 1) { "slotCount must be >= 1" }
        require(ring.size == slotCount) { "ring must hold exactly slotCount slots" }
        require(entrances.all { it in 0 until slotCount }) { "entrance slot out of range" }
        require(entrances.distinct().size == entrances.size) { "entrance slots must be distinct" }
        require(ports.map { it.id }.distinct().size == ports.size) { "port ids must be distinct" }
        require(ports.all { it.slot in 0 until slotCount }) { "port slot out of range" }
        val ringCars = ring.filterNotNull()
        require(ringCars.map { it.id }.distinct().size == ringCars.size) {
            "ring car ids must be distinct"
        }
        require(sourceQueue.map { it.id }.distinct().size == sourceQueue.size) {
            "queue car ids must be distinct"
        }
        val ringIds = ringCars.mapTo(HashSet()) { it.id }
        require(sourceQueue.none { it.id in ringIds }) {
            "a car cannot circulate and wait at the same time"
        }
        val demandByColor = HashMap<Int, Int>()
        for (port in ports) demandByColor.merge(port.color, port.remainingDemand, Int::plus)
        val carsByColor = HashMap<Int, Int>()
        for (car in ringCars + sourceQueue) carsByColor.merge(car.color, 1, Int::plus)
        for (color in demandByColor.keys + carsByColor.keys) {
            val demand = demandByColor[color] ?: 0
            val cars = carsByColor[color] ?: 0
            require(demand == cars) {
                "conservation violated for color $color: demand $demand != cars $cars"
            }
        }
    }

    /** True when [slot] is a declared entrance. */
    fun isEntrance(slot: Int): Boolean = slot in entrances

    /** The car occupying [slot], or null when the slot is free. */
    fun occupantAt(slot: Int): ParkingLoopCar? = ring[slot]

    /** All declared entrance slots that currently hold no car, in ascending slot order. */
    fun freeEntrances(): List<Int> = entrances.filter { ring[it] == null }.sorted()
}
