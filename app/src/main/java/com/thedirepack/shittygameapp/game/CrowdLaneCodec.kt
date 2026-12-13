package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.ModeStateCodec
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneConfig
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneGate
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneGroup
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneModeState
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneOutcome
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneState
import com.thedirepack.shittygameapp.modes.gatebattle.GateOperation
import org.json.JSONArray
import org.json.JSONObject

/** JSON codec for [CrowdLaneModeState]. */
object CrowdLaneCodec : ModeStateCodec<CrowdLaneModeState> {
    override fun encode(state: CrowdLaneModeState): String {
        val config = state.config
        val gatesJson = JSONArray()
        config.gates.forEach { g ->
            val (opName, opVal) = when (val op = g.operation) {
                is GateOperation.Add -> "add" to op.delta
                is GateOperation.Multiply -> "multiply" to op.factor
                is GateOperation.Divide -> "divide" to op.divisor
            }
            gatesJson.put(
                JSONObject()
                    .put("lane", g.lane)
                    .put("stage", g.stage)
                    .put("op", opName)
                    .put("value", opVal),
            )
        }

        val configJson = JSONObject()
            .put("lanes", config.lanes)
            .put("stages", config.stages)
            .put("gates", gatesJson)
            .put("baseStrength", config.baseStrength)
            .put("strengthCap", config.strengthCap)
            .put("fireInterval", config.fireInterval)
            .put("barrierThreshold", config.barrierThreshold)
            .put("targetHealth", config.targetHealth)
            .put("ammunition", config.ammunition)

        val crowd = state.crowd
        val groupsJson = JSONArray()
        crowd.groups.forEach { gr ->
            groupsJson.put(
                JSONObject()
                    .put("id", gr.id)
                    .put("lane", gr.lane)
                    .put("stage", gr.stage)
                    .put("strength", gr.strength),
            )
        }

        val crowdJson = JSONObject()
            .put("lane", crowd.lane)
            .put("firing", crowd.firing)
            .put("cooldown", crowd.cooldown)
            .put("ammunition", crowd.ammunition)
            .put("nextGroupId", crowd.nextGroupId)
            .put("groups", groupsJson)
            .put("barrierProgress", crowd.barrierProgress)
            .put("targetHealth", crowd.targetHealth)
            .put("outcome", crowd.outcome.name)

        return JSONObject()
            .put("config", configJson)
            .put("crowd", crowdJson)
            .toString()
    }

    override fun decode(encoded: String): CrowdLaneModeState {
        val root = JSONObject(encoded)
        val cfg = root.getJSONObject("config")
        val gatesArr = cfg.getJSONArray("gates")
        val gates = List(gatesArr.length()) { i ->
            val g = gatesArr.getJSONObject(i)
            val value = g.getInt("value")
            val op = when (val name = g.getString("op")) {
                "add" -> GateOperation.Add(value)
                "multiply" -> GateOperation.Multiply(value)
                "divide" -> GateOperation.Divide(value)
                else -> throw IllegalArgumentException("Unknown gate op: $name")
            }
            CrowdLaneGate(lane = g.getInt("lane"), stage = g.getInt("stage"), operation = op)
        }

        val config = CrowdLaneConfig(
            lanes = cfg.getInt("lanes"),
            stages = cfg.getInt("stages"),
            gates = gates,
            baseStrength = cfg.getInt("baseStrength"),
            strengthCap = cfg.getInt("strengthCap"),
            fireInterval = cfg.getInt("fireInterval"),
            barrierThreshold = cfg.getInt("barrierThreshold"),
            targetHealth = cfg.getInt("targetHealth"),
            ammunition = cfg.getInt("ammunition"),
        )

        val cr = root.getJSONObject("crowd")
        val groupsArr = cr.getJSONArray("groups")
        val groups = List(groupsArr.length()) { i ->
            val gr = groupsArr.getJSONObject(i)
            CrowdLaneGroup(
                id = gr.getLong("id"),
                lane = gr.getInt("lane"),
                stage = gr.getInt("stage"),
                strength = gr.getInt("strength"),
            )
        }

        val crowd = CrowdLaneState(
            lane = cr.getInt("lane"),
            firing = cr.getBoolean("firing"),
            cooldown = cr.getInt("cooldown"),
            ammunition = cr.getInt("ammunition"),
            nextGroupId = cr.getLong("nextGroupId"),
            groups = groups,
            barrierProgress = cr.getInt("barrierProgress"),
            targetHealth = cr.getInt("targetHealth"),
            outcome = CrowdLaneOutcome.valueOf(cr.getString("outcome")),
        )

        return CrowdLaneModeState(config = config, crowd = crowd)
    }
}
