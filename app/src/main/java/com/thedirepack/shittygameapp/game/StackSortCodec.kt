package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.ModeStateCodec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.stacksort.StackSortMove
import com.thedirepack.shittygameapp.modes.stacksort.StackSortState
import org.json.JSONArray
import org.json.JSONObject

/** JSON codec for [StackSortState]. */
object StackSortCodec : ModeStateCodec<StackSortState> {
    override fun encode(state: StackSortState): String {
        val stacksJson = JSONArray()
        state.stacks.forEach { stack ->
            val arr = JSONArray()
            stack.forEach { arr.put(it) }
            stacksJson.put(arr)
        }

        val undoJson = JSONArray()
        state.undoHistory.forEach { move ->
            undoJson.put(
                JSONObject()
                    .put("fromIndex", move.fromIndex)
                    .put("toIndex", move.toIndex)
                    .put("count", move.count)
                    .put("color", move.color),
            )
        }

        return JSONObject()
            .put("stacks", stacksJson)
            .put("capacity", state.capacity)
            .put("undoHistory", undoJson)
            .put("outcome", state.outcome.name)
            .toString()
    }

    override fun decode(encoded: String): StackSortState {
        val root = JSONObject(encoded)
        val stacksArr = root.getJSONArray("stacks")
        val stacks = List(stacksArr.length()) { i ->
            val stackArr = stacksArr.getJSONArray(i)
            List(stackArr.length()) { j -> stackArr.getInt(j) }
        }

        val undoArr = root.getJSONArray("undoHistory")
        val undoHistory = List(undoArr.length()) { i ->
            val m = undoArr.getJSONObject(i)
            StackSortMove(
                fromIndex = m.getInt("fromIndex"),
                toIndex = m.getInt("toIndex"),
                count = m.getInt("count"),
                color = m.getInt("color"),
            )
        }

        return StackSortState(
            stacks = stacks,
            capacity = root.getInt("capacity"),
            undoHistory = undoHistory,
            outcome = Outcome.valueOf(root.getString("outcome")),
        )
    }
}
