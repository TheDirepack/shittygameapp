package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.ModeStateCodec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaConfig
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaDivider
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaGate
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaState
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaUnit
import com.thedirepack.shittygameapp.modes.gatebattle.GateOperation
import org.json.JSONArray
import org.json.JSONObject

/** JSON codec for [CrowdArenaState]. */
object CrowdArenaCodec : ModeStateCodec<CrowdArenaState> {
    override fun encode(state: CrowdArenaState): String {
        val cfg = state.config
        val gatesArr = JSONArray()
        cfg.gates.forEach { g ->
            val (opName, opVal) = when (val op = g.operation) {
                is GateOperation.Add -> "add" to op.delta
                is GateOperation.Multiply -> "multiply" to op.factor
                is GateOperation.Divide -> "divide" to op.divisor
            }
            gatesArr.put(
                JSONObject()
                    .put("id", g.id)
                    .put("minX", g.minX)
                    .put("maxX", g.maxX)
                    .put("y", g.y)
                    .put("op", opName)
                    .put("value", opVal),
            )
        }
        val dividersArr = JSONArray()
        cfg.dividers.forEach { d ->
            dividersArr.put(JSONObject().put("x", d.x).put("minY", d.minY).put("maxY", d.maxY))
        }
        val cfgJson = JSONObject()
            .put("gates", gatesArr)
            .put("dividers", dividersArr)
            .put("fireIntervalTicks", cfg.fireIntervalTicks)
            .put("unitSpeed", cfg.unitSpeed)
            .put("barrierInitialY", cfg.barrierInitialY)
            .put("towerY", cfg.towerY)
            .put("barrierThreshold", cfg.barrierThreshold)
            .put("targetHealth", cfg.targetHealth)
            .put("ammunition", cfg.ammunition)
            .put("maxActiveUnits", cfg.maxActiveUnits)

        val unitsArr = JSONArray()
        state.units.forEach { u ->
            val passedArr = JSONArray()
            u.passedGateIds.sorted().forEach { passedArr.put(it) }
            unitsArr.put(
                JSONObject()
                    .put("id", u.id)
                    .put("x", u.x)
                    .put("y", u.y)
                    .put("passed", passedArr),
            )
        }

        return JSONObject()
            .put("config", cfgJson)
            .put("cannonX", state.cannonX)
            .put("firing", state.firing)
            .put("cooldown", state.cooldown)
            .put("ammunition", state.ammunition)
            .put("nextUnitId", state.nextUnitId)
            .put("units", unitsArr)
            .put("barrierY", state.barrierY)
            .put("barrierProgress", state.barrierProgress)
            .put("targetHealth", state.targetHealth)
            .put("outcome", state.outcome.name)
            .toString()
    }

    override fun decode(encoded: String): CrowdArenaState {
        val root = JSONObject(encoded)
        val cfg = root.getJSONObject("config")
        val gatesArr = cfg.getJSONArray("gates")
        val gates = List(gatesArr.length()) { i ->
            val g = gatesArr.getJSONObject(i)
            val v = g.getInt("value")
            val op = when (val name = g.getString("op")) {
                "add" -> GateOperation.Add(v)
                "multiply" -> GateOperation.Multiply(v)
                "divide" -> GateOperation.Divide(v)
                else -> throw IllegalArgumentException("Unknown gate op: $name")
            }
            CrowdArenaGate(
                id = g.getString("id"),
                minX = g.getDouble("minX"),
                maxX = g.getDouble("maxX"),
                y = g.getDouble("y"),
                operation = op,
            )
        }
        val divArr = cfg.getJSONArray("dividers")
        val dividers = List(divArr.length()) { i ->
            val d = divArr.getJSONObject(i)
            CrowdArenaDivider(d.getDouble("x"), d.getDouble("minY"), d.getDouble("maxY"))
        }
        val config = CrowdArenaConfig(
            gates = gates,
            dividers = dividers,
            fireIntervalTicks = cfg.getInt("fireIntervalTicks"),
            unitSpeed = cfg.getDouble("unitSpeed"),
            barrierInitialY = cfg.getDouble("barrierInitialY"),
            towerY = cfg.getDouble("towerY"),
            barrierThreshold = cfg.getInt("barrierThreshold"),
            targetHealth = cfg.getInt("targetHealth"),
            ammunition = cfg.getInt("ammunition"),
            maxActiveUnits = cfg.getInt("maxActiveUnits"),
        )

        val unitsArr = root.getJSONArray("units")
        val units = List(unitsArr.length()) { i ->
            val u = unitsArr.getJSONObject(i)
            val pArr = u.getJSONArray("passed")
            val passed = buildSet {
                for (j in 0 until pArr.length()) add(pArr.getString(j))
            }
            CrowdArenaUnit(u.getLong("id"), u.getDouble("x"), u.getDouble("y"), passed)
        }

        return CrowdArenaState(
            config = config,
            cannonX = root.getDouble("cannonX"),
            firing = root.getBoolean("firing"),
            cooldown = root.getInt("cooldown"),
            ammunition = root.getInt("ammunition"),
            nextUnitId = root.getLong("nextUnitId"),
            units = units,
            barrierY = root.getDouble("barrierY"),
            barrierProgress = root.getInt("barrierProgress"),
            targetHealth = root.getInt("targetHealth"),
            outcome = Outcome.valueOf(root.getString("outcome")),
        )
    }
}
