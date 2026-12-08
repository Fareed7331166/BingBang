package com.bigbang.idle.game

import kotlinx.serialization.json.Json

object SaveCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        allowSpecialFloatingPointValues = true
    }

    fun encode(state: GameState): String = json.encodeToString(GameState.serializer(), state)

    /** Never throws: a corrupt or missing save yields a fresh game. */
    fun decode(raw: String?): GameState {
        if (raw.isNullOrBlank()) return GameState()
        return try {
            normalize(json.decodeFromString(GameState.serializer(), raw))
        } catch (_: Exception) {
            GameState()
        }
    }

    /** Keeps old saves valid when generators are added or removed in a later version. */
    private fun normalize(s: GameState): GameState {
        val n = Economy.generators.size
        val owned = List(n) { i -> s.owned.getOrElse(i) { 0 }.coerceAtLeast(0) }
        return if (owned == s.owned) s else s.copy(owned = owned)
    }
}
