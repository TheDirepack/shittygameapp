package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.LineSegment
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.SegmentIntersections

/**
 * Deterministic swipe-to-joint mapping in world coordinates (micro-units).
 * Crossed uncut joints are returned in traversal order along [swipe], with
 * lexicographical joint ID as the tie-breaker.
 */
object RopeSwipe {
    fun crossedJointIds(state: RopeReleaseState, swipe: LineSegment): List<String> {
        val anchors = state.world.anchors.associateBy { it.id }
        val px = state.payload.x.toDouble()
        val py = state.payload.y.toDouble()
        val targets = state.joints.filterNot { it.cut }.map { joint ->
            val anchor = anchors.getValue(joint.anchorId)
            joint.id to LineSegment(anchor.x.toDouble(), anchor.y.toDouble(), px, py)
        }
        return SegmentIntersections.crossedInOrder(swipe, targets, compareBy { it }).map { it.item }
    }

    fun applySwipe(controller: RopeReleaseController, swipe: LineSegment): List<String> {
        if (controller.state.outcome != Outcome.RUNNING) return emptyList()
        val ids = crossedJointIds(controller.state, swipe)
        val cutIds = ArrayList<String>(ids.size)
        for (jointId in ids) {
            if (controller.state.outcome != Outcome.RUNNING) break
            if (controller.dispatch(RopeReleaseAction.CutJoint(jointId)).accepted) {
                cutIds += jointId
            }
        }
        return cutIds
    }
}
