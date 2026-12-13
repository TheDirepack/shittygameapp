package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.ModeStateCodec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.roperelease.RopeAnchor
import com.thedirepack.shittygameapp.modes.roperelease.RopeBarrier
import com.thedirepack.shittygameapp.modes.roperelease.RopeBounds
import com.thedirepack.shittygameapp.modes.roperelease.RopeCollectible
import com.thedirepack.shittygameapp.modes.roperelease.RopeJoint
import com.thedirepack.shittygameapp.modes.roperelease.RopeLossReason
import com.thedirepack.shittygameapp.modes.roperelease.RopePayload
import com.thedirepack.shittygameapp.modes.roperelease.RopePayloadPhase
import com.thedirepack.shittygameapp.modes.roperelease.RopeReceiver
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseState
import com.thedirepack.shittygameapp.modes.roperelease.RopeWorld
import org.json.JSONArray
import org.json.JSONObject

/** JSON codec for [RopeReleaseState]. */
object RopeReleaseCodec : ModeStateCodec<RopeReleaseState> {
    override fun encode(state: RopeReleaseState): String {
        val world = state.world
        val boundsJson = JSONObject()
            .put("minX", world.bounds.minX)
            .put("minY", world.bounds.minY)
            .put("maxX", world.bounds.maxX)
            .put("maxY", world.bounds.maxY)

        val barriersJson = JSONArray()
        world.barriers.forEach { b ->
            barriersJson.put(
                JSONObject()
                    .put("id", b.id)
                    .put("minX", b.minX)
                    .put("minY", b.minY)
                    .put("maxX", b.maxX)
                    .put("maxY", b.maxY),
            )
        }

        val receiverJson = JSONObject()
            .put("id", world.receiver.id)
            .put("minX", world.receiver.minX)
            .put("minY", world.receiver.minY)
            .put("maxX", world.receiver.maxX)
            .put("maxY", world.receiver.maxY)

        val anchorsJson = JSONArray()
        world.anchors.forEach { a ->
            anchorsJson.put(JSONObject().put("id", a.id).put("x", a.x).put("y", a.y))
        }

        val collectiblesJson = JSONArray()
        world.collectibles.forEach { c ->
            collectiblesJson.put(
                JSONObject()
                    .put("id", c.id)
                    .put("x", c.x)
                    .put("y", c.y)
                    .put("radius", c.radius),
            )
        }

        val worldJson = JSONObject()
            .put("bounds", boundsJson)
            .put("gravityPerSecond", world.gravityPerSecond)
            .put("maxSpeed", world.maxSpeed)
            .put("payloadRadius", world.payloadRadius)
            .put("barriers", barriersJson)
            .put("receiver", receiverJson)
            .put("anchors", anchorsJson)
            .put("maxFlightTicks", world.maxFlightTicks)
            .put("restTickLimit", world.restTickLimit)
            .put("collectibles", collectiblesJson)

        val jointsJson = JSONArray()
        state.joints.forEach { j ->
            jointsJson.put(
                JSONObject()
                    .put("id", j.id)
                    .put("anchorId", j.anchorId)
                    .put("cut", j.cut)
                    .put("length", j.length ?: JSONObject.NULL),
            )
        }

        val payloadJson = JSONObject()
            .put("x", state.payload.x)
            .put("y", state.payload.y)
            .put("vx", state.payload.vx)
            .put("vy", state.payload.vy)
            .put("phase", state.payload.phase.name)

        val collectedJson = JSONArray()
        state.collectedIds.sorted().forEach { collectedJson.put(it) }

        return JSONObject()
            .put("world", worldJson)
            .put("joints", jointsJson)
            .put("payload", payloadJson)
            .put("flightTicks", state.flightTicks)
            .put("restTicks", state.restTicks)
            .put("ticksElapsed", state.ticksElapsed)
            .put("outcome", state.outcome.name)
            .put("terminalReason", state.terminalReason?.name ?: JSONObject.NULL)
            .put("collectedIds", collectedJson)
            .toString()
    }

    override fun decode(encoded: String): RopeReleaseState {
        val root = JSONObject(encoded)
        val worldJson = root.getJSONObject("world")
        val boundsJson = worldJson.getJSONObject("bounds")
        val bounds = RopeBounds(
            minX = boundsJson.getLong("minX"),
            minY = boundsJson.getLong("minY"),
            maxX = boundsJson.getLong("maxX"),
            maxY = boundsJson.getLong("maxY"),
        )

        val barriersArr = worldJson.getJSONArray("barriers")
        val barriers = List(barriersArr.length()) { i ->
            val b = barriersArr.getJSONObject(i)
            RopeBarrier(
                id = b.getString("id"),
                minX = b.getLong("minX"),
                minY = b.getLong("minY"),
                maxX = b.getLong("maxX"),
                maxY = b.getLong("maxY"),
            )
        }

        val recJson = worldJson.getJSONObject("receiver")
        val receiver = RopeReceiver(
            id = recJson.getString("id"),
            minX = recJson.getLong("minX"),
            minY = recJson.getLong("minY"),
            maxX = recJson.getLong("maxX"),
            maxY = recJson.getLong("maxY"),
        )

        val anchorsArr = worldJson.getJSONArray("anchors")
        val anchors = List(anchorsArr.length()) { i ->
            val a = anchorsArr.getJSONObject(i)
            RopeAnchor(a.getString("id"), a.getLong("x"), a.getLong("y"))
        }

        val collectiblesArr = worldJson.optJSONArray("collectibles") ?: JSONArray()
        val collectibles = List(collectiblesArr.length()) { i ->
            val c = collectiblesArr.getJSONObject(i)
            RopeCollectible(
                id = c.getString("id"),
                x = c.getLong("x"),
                y = c.getLong("y"),
                radius = c.getLong("radius"),
            )
        }

        val world = RopeWorld(
            bounds = bounds,
            gravityPerSecond = worldJson.getLong("gravityPerSecond"),
            maxSpeed = worldJson.getLong("maxSpeed"),
            payloadRadius = worldJson.getLong("payloadRadius"),
            barriers = barriers,
            receiver = receiver,
            anchors = anchors,
            maxFlightTicks = worldJson.getInt("maxFlightTicks"),
            restTickLimit = worldJson.getInt("restTickLimit"),
            collectibles = collectibles,
        )

        val jointsArr = root.getJSONArray("joints")
        val joints = List(jointsArr.length()) { i ->
            val j = jointsArr.getJSONObject(i)
            RopeJoint(
                id = j.getString("id"),
                anchorId = j.getString("anchorId"),
                cut = j.getBoolean("cut"),
                length = if (j.isNull("length")) null else j.getLong("length"),
            )
        }

        val pJson = root.getJSONObject("payload")
        val payload = RopePayload(
            x = pJson.getLong("x"),
            y = pJson.getLong("y"),
            vx = pJson.getLong("vx"),
            vy = pJson.getLong("vy"),
            phase = RopePayloadPhase.valueOf(pJson.getString("phase")),
        )

        val collectedArr = root.optJSONArray("collectedIds") ?: JSONArray()
        val collectedIds = buildSet {
            for (i in 0 until collectedArr.length()) {
                add(collectedArr.getString(i))
            }
        }

        val reason = if (root.isNull("terminalReason")) {
            null
        } else {
            RopeLossReason.valueOf(root.getString("terminalReason"))
        }

        return RopeReleaseState(
            world = world,
            joints = joints,
            payload = payload,
            flightTicks = root.getInt("flightTicks"),
            restTicks = root.getInt("restTicks"),
            ticksElapsed = root.getInt("ticksElapsed"),
            outcome = Outcome.valueOf(root.getString("outcome")),
            terminalReason = reason,
            collectedIds = collectedIds,
        )
    }
}
