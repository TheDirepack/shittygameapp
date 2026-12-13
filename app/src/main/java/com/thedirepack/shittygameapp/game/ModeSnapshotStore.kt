package com.thedirepack.shittygameapp.game

import android.content.Context
import com.thedirepack.shittygameapp.core.ModeSnapshot
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.ModeStateCodec
import org.json.JSONObject

/**
 * SharedPreferences-backed per-mode persistence for [ModeSnapshot]s using
 * explicit [ModeStateCodec] adapters. Leaves legacy `ant_art_save` untouched.
 */
class ModeSnapshotStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun <S : ModeState> save(snapshot: ModeSnapshot<S>, codec: ModeStateCodec<S>) {
        prefs.edit().putString(keyFor(snapshot.gameId), encodeEnvelope(snapshot, codec)).apply()
    }

    fun <S : ModeState> load(gameId: String, codec: ModeStateCodec<S>): ModeSnapshot<S>? {
        val raw = prefs.getString(keyFor(gameId), null) ?: return null
        return runCatching { decodeEnvelope(raw, codec) }.getOrNull()
    }

    fun clear(gameId: String) {
        prefs.edit().remove(keyFor(gameId)).apply()
    }

    companion object {
        private const val PREFS_NAME = "mode_snapshots"
        private const val FORMAT_VERSION = 1

        private fun keyFor(gameId: String): String = "snapshot_$gameId"

        fun <S : ModeState> encodeEnvelope(snapshot: ModeSnapshot<S>, codec: ModeStateCodec<S>): String =
            JSONObject()
                .put("formatVersion", FORMAT_VERSION)
                .put("gameId", snapshot.gameId)
                .put("rulesVersion", snapshot.rulesVersion)
                .put("generatorId", snapshot.generatorId)
                .put("generatorVersion", snapshot.generatorVersion)
                .put("seed", snapshot.seed)
                .put("levelIndex", snapshot.levelIndex)
                .put("state", JSONObject(codec.encode(snapshot.state)))
                .toString()

        fun <S : ModeState> decodeEnvelope(text: String, codec: ModeStateCodec<S>): ModeSnapshot<S> {
            val root = JSONObject(text)
            val version = root.getInt("formatVersion")
            require(version == FORMAT_VERSION) { "Unsupported mode snapshot version: $version" }
            val stateText = root.getJSONObject("state").toString()
            return ModeSnapshot(
                gameId = root.getString("gameId"),
                rulesVersion = root.getInt("rulesVersion"),
                generatorId = root.getString("generatorId"),
                generatorVersion = root.getInt("generatorVersion"),
                seed = root.getLong("seed"),
                levelIndex = root.getInt("levelIndex"),
                state = codec.decode(stateText),
            )
        }
    }
}
