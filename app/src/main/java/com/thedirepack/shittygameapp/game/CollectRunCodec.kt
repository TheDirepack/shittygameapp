package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.ModeStateCodec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.collectrun.Cell
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunAction
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunDirection
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunObjective
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunPickup
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunPlayer
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunState
import org.json.JSONArray
import org.json.JSONObject

/** JSON codec for [CollectRunState]. */
object CollectRunCodec : ModeStateCodec<CollectRunState> {
    override fun encode(state: CollectRunState): String {
        val wallsJson = JSONArray()
        state.walls.sortedWith(compareBy({ it.y }, { it.x })).forEach { wall ->
            wallsJson.put(JSONObject().put("x", wall.x).put("y", wall.y))
        }

        val pickupsJson = JSONArray()
        state.pickups.forEach { p ->
            pickupsJson.put(
                JSONObject()
                    .put("id", p.id)
                    .put("x", p.x)
                    .put("y", p.y)
                    .put("collected", p.collected)
                    .put("points", p.points)
                    .put("requiredLevel", p.requiredLevel),
            )
        }

        val playerJson = JSONObject()
            .put("x", state.player.x)
            .put("y", state.player.y)
            .put("intent", state.player.intent.name)
        val vec = state.player.vectorIntent
        if (vec != null) {
            playerJson.put("vectorX", vec.x).put("vectorY", vec.y)
        } else {
            playerJson.put("vectorX", JSONObject.NULL).put("vectorY", JSONObject.NULL)
        }

        val thresholdsJson = JSONArray()
        state.growthThresholds.forEach { thresholdsJson.put(it) }

        val objectiveJson = when (val obj = state.objective) {
            CollectRunObjective.CollectAll -> JSONObject().put("type", "collect_all")
            is CollectRunObjective.TimedScore -> JSONObject()
                .put("type", "timed_score")
                .put("target", obj.target)
                .put("timeLimitTicks", obj.timeLimitTicks)
        }

        return JSONObject()
            .put("width", state.width)
            .put("height", state.height)
            .put("walls", wallsJson)
            .put("pickups", pickupsJson)
            .put("player", playerJson)
            .put("tick", state.tick)
            .put("growthThresholds", thresholdsJson)
            .put("baseAbsorbRadius", state.baseAbsorbRadius)
            .put("radiusPerLevel", state.radiusPerLevel)
            .put("pickupRadius", state.pickupRadius)
            .put("movePerStep", state.movePerStep)
            .put("outcome", state.outcome.name)
            .put("objective", objectiveJson)
            .toString()
    }

    override fun decode(encoded: String): CollectRunState {
        val root = JSONObject(encoded)
        val wallsArr = root.getJSONArray("walls")
        val walls = LinkedHashSet<Cell>(wallsArr.length())
        for (i in 0 until wallsArr.length()) {
            val w = wallsArr.getJSONObject(i)
            walls += Cell(w.getInt("x"), w.getInt("y"))
        }

        val pickupsArr = root.getJSONArray("pickups")
        val pickups = List(pickupsArr.length()) { i ->
            val p = pickupsArr.getJSONObject(i)
            CollectRunPickup(
                id = p.getString("id"),
                x = p.getDouble("x"),
                y = p.getDouble("y"),
                collected = p.getBoolean("collected"),
                points = p.getInt("points"),
                requiredLevel = p.optInt("requiredLevel", 1),
            )
        }

        val playerJson = root.getJSONObject("player")
        val vectorIntent = if (!playerJson.isNull("vectorX") && !playerJson.isNull("vectorY")) {
            CollectRunAction.SetVectorIntent(playerJson.getDouble("vectorX"), playerJson.getDouble("vectorY"))
        } else {
            null
        }
        val player = CollectRunPlayer(
            x = playerJson.getDouble("x"),
            y = playerJson.getDouble("y"),
            intent = CollectRunDirection.valueOf(playerJson.getString("intent")),
            vectorIntent = vectorIntent,
        )

        val thresholdsArr = root.getJSONArray("growthThresholds")
        val thresholds = List(thresholdsArr.length()) { i -> thresholdsArr.getInt(i) }

        val objJson = root.getJSONObject("objective")
        val objective = when (val type = objJson.getString("type")) {
            "collect_all" -> CollectRunObjective.CollectAll
            "timed_score" -> CollectRunObjective.TimedScore(
                target = objJson.getLong("target"),
                timeLimitTicks = objJson.getLong("timeLimitTicks"),
            )
            else -> throw IllegalArgumentException("Unknown objective type: $type")
        }

        return CollectRunState(
            width = root.getInt("width"),
            height = root.getInt("height"),
            walls = walls,
            pickups = pickups,
            player = player,
            tick = root.getLong("tick"),
            growthThresholds = thresholds,
            baseAbsorbRadius = root.getDouble("baseAbsorbRadius"),
            radiusPerLevel = root.getDouble("radiusPerLevel"),
            pickupRadius = root.getDouble("pickupRadius"),
            movePerStep = root.getDouble("movePerStep"),
            outcome = Outcome.valueOf(root.getString("outcome")),
            objective = objective,
        )
    }
}
