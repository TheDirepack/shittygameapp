package com.thedirepack.shittygameapp.game

import com.thedirepack.shittygameapp.core.ActiveJob
import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GameSnapshot
import com.thedirepack.shittygameapp.core.GameState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.core.SourceContainer
import org.json.JSONArray
import org.json.JSONObject

/** JSON codec for [GameSnapshot]. Persistence format; bump [FORMAT_VERSION] on breaking changes. */
object GameSnapshotCodec {
    private const val FORMAT_VERSION = 1

    fun encode(snapshot: GameSnapshot): String {
        val state = snapshot.state
        val pixelArray = JSONArray()
        state.target.pixels.forEach { pixel ->
            pixelArray.put(pixel?.value ?: 0)
        }
        val target = JSONObject()
            .put("width", state.target.width)
            .put("height", state.target.height)
            .put("pixels", pixelArray)

        val queued = JSONArray()
        state.queuedSources.forEach { source ->
            queued.put(
                JSONObject()
                    .put("id", source.id)
                    .put("color", source.color.value)
                    .put("quota", source.quota)
                    .put("lane", source.lane),
            )
        }

        val active = JSONArray()
        state.activeJobs.forEach { job ->
            active.put(
                JSONObject()
                    .put("sourceId", job.sourceId)
                    .put("color", job.color.value)
                    .put("remainingQuota", job.remainingQuota),
            )
        }

        val stateJson = JSONObject()
            .put("target", target)
            .put("queuedSources", queued)
            .put("activeJobs", active)
            .put("maxActiveSlots", state.maxActiveSlots)
            .put("outcome", state.outcome.name)

        return JSONObject()
            .put("formatVersion", FORMAT_VERSION)
            .put("generatorId", snapshot.generatorId)
            .put("generatorVersion", snapshot.generatorVersion)
            .put("seed", snapshot.seed)
            .put("levelIndex", snapshot.levelIndex)
            .put("state", stateJson)
            .toString()
    }

    fun decode(text: String): GameSnapshot {
        val root = JSONObject(text)
        val version = root.getInt("formatVersion")
        require(version == FORMAT_VERSION) { "Unsupported snapshot format version: $version" }

        val stateJson = root.getJSONObject("state")
        val targetJson = stateJson.getJSONObject("target")
        val width = targetJson.getInt("width")
        val height = targetJson.getInt("height")
        val pixelArray = targetJson.getJSONArray("pixels")
        require(pixelArray.length() == width * height) { "Pixel count does not match grid dimensions" }
        val pixels = List(pixelArray.length()) { index ->
            val value = pixelArray.getInt(index)
            if (value == 0) null else ColorId(value)
        }

        val queuedJson = stateJson.getJSONArray("queuedSources")
        val queued = List(queuedJson.length()) { index ->
            val item = queuedJson.getJSONObject(index)
            SourceContainer(
                id = item.getString("id"),
                color = ColorId(item.getInt("color")),
                quota = item.getInt("quota"),
                lane = item.optInt("lane", 0),
            )
        }

        val activeJson = stateJson.getJSONArray("activeJobs")
        val active = List(activeJson.length()) { index ->
            val item = activeJson.getJSONObject(index)
            ActiveJob(
                sourceId = item.getString("sourceId"),
                color = ColorId(item.getInt("color")),
                remainingQuota = item.getInt("remainingQuota"),
            )
        }

        return GameSnapshot(
            generatorId = root.getString("generatorId"),
            generatorVersion = root.getInt("generatorVersion"),
            seed = root.getLong("seed"),
            levelIndex = root.getInt("levelIndex"),
            state = GameState(
                target = PixelGrid(width, height, pixels),
                queuedSources = queued,
                activeJobs = active,
                maxActiveSlots = stateJson.getInt("maxActiveSlots"),
                outcome = Outcome.valueOf(stateJson.getString("outcome")),
            ),
        )
    }
}
