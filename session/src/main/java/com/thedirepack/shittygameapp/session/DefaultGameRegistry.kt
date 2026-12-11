package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GameRegistry

class DefaultGameRegistry(
    bindings: List<GameBinding<*, *, *>>,
) : GameRegistry {
    override val games: Map<String, GameBinding<*, *, *>> = buildMap {
        for (binding in bindings) {
            val id = binding.mode.id
            require(id.isNotBlank())
            require(!containsKey(id)) { "duplicate game ID $id" }
            put(id, binding)
        }
    }

    override fun get(gameId: String): GameBinding<*, *, *>? = games[gameId]
}
