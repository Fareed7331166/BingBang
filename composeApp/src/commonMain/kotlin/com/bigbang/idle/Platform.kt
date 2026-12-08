package com.bigbang.idle

import com.bigbang.idle.ads.AdProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

interface SaveStorage {
    fun read(): String?
    fun write(data: String)
}

fun interface GameClock {
    fun nowMillis(): Long
}

/**
 * Everything the shared game needs from the host platform. Each platform entry point
 * (MainActivity, MainViewController, desktop main) builds one of these and hands it to [App].
 */
class PlatformServices(
    val storage: SaveStorage,
    val ads: AdProvider,
    val clock: GameClock,
    /** false while the app is in the background (the game loop pauses and offline earnings start). */
    val foreground: StateFlow<Boolean> = MutableStateFlow(true),
)
