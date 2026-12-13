package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.ModeStateCodec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropState
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropUndo
import org.json.JSONArray
import org.json.JSONObject

/** JSON codec for [MergeDropState]. */
object MergeDropCodec : ModeStateCodec<MergeDropState> {
    override fun encode(state: MergeDropState): String {
        val root = JSONObject()
            .put("board", encodeBoard(state.board))
            .put("score", state.score)
            .put("rng", state.rng)
            .put("nextItemId", state.nextItemId)
            .put("outcome", state.outcome.name)

        val undo = state.undo
        if (undo != null) {
            root.put(
                "undo",
                JSONObject()
                    .put("board", encodeBoard(undo.board))
                    .put("score", undo.score)
                    .put("rng", undo.rng)
                    .put("nextItemId", undo.nextItemId),
            )
        } else {
            root.put("undo", JSONObject.NULL)
        }
        return root.toString()
    }

    override fun decode(encoded: String): MergeDropState {
        val root = JSONObject(encoded)
        val undo = if (root.isNull("undo")) {
            null
        } else {
            val u = root.getJSONObject("undo")
            MergeDropUndo(
                board = decodeBoard(u.getJSONObject("board")),
                score = u.getLong("score"),
                rng = u.getLong("rng"),
                nextItemId = u.getLong("nextItemId"),
            )
        }
        return MergeDropState(
            board = decodeBoard(root.getJSONObject("board")),
            score = root.getLong("score"),
            rng = root.getLong("rng"),
            nextItemId = root.getLong("nextItemId"),
            undo = undo,
            outcome = Outcome.valueOf(root.getString("outcome")),
        )
    }

    private fun encodeBoard(board: GridBoard<Int>): JSONObject {
        val itemsJson = JSONArray()
        board.items.forEach { item ->
            val cellsJson = JSONArray()
            item.cells.sortedWith(compareBy({ it.row }, { it.column })).forEach { cell ->
                cellsJson.put(JSONObject().put("row", cell.row).put("column", cell.column))
            }
            itemsJson.put(
                JSONObject()
                    .put("id", item.id)
                    .put("value", item.value)
                    .put("cells", cellsJson),
            )
        }

        val obstaclesJson = JSONArray()
        board.obstacles.sortedWith(compareBy({ it.row }, { it.column })).forEach { obs ->
            obstaclesJson.put(JSONObject().put("row", obs.row).put("column", obs.column))
        }

        return JSONObject()
            .put("width", board.width)
            .put("height", board.height)
            .put("items", itemsJson)
            .put("obstacles", obstaclesJson)
    }

    private fun decodeBoard(obj: JSONObject): GridBoard<Int> {
        val itemsArr = obj.getJSONArray("items")
        val items = List(itemsArr.length()) { i ->
            val itemJson = itemsArr.getJSONObject(i)
            val cellsArr = itemJson.getJSONArray("cells")
            val cells = LinkedHashSet<GridPosition>(cellsArr.length())
            for (j in 0 until cellsArr.length()) {
                val c = cellsArr.getJSONObject(j)
                cells += GridPosition(c.getInt("row"), c.getInt("column"))
            }
            GridItem(
                id = itemJson.getString("id"),
                cells = cells,
                value = itemJson.getInt("value"),
            )
        }

        val obsArr = obj.getJSONArray("obstacles")
        val obstacles = LinkedHashSet<GridPosition>(obsArr.length())
        for (i in 0 until obsArr.length()) {
            val o = obsArr.getJSONObject(i)
            obstacles += GridPosition(o.getInt("row"), o.getInt("column"))
        }

        return GridBoard(
            width = obj.getInt("width"),
            height = obj.getInt("height"),
            items = items,
            obstacles = obstacles,
        )
    }
}
