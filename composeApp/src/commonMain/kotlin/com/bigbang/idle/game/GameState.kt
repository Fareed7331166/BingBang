package com.bigbang.idle.game

import kotlinx.serialization.Serializable

@Serializable
data class GameState(
    val stardust: Double = 0.0,
    /** Stardust earned since the last Big Bang (drives prestige gain). */
    val runEarned: Double = 0.0,
    val totalEarned: Double = 0.0,
    val owned: List<Int> = List(Economy.generators.size) { 0 },
    val tapLevel: Int = 0,
    val darkMatter: Long = 0,
    val bigBangs: Int = 0,
    val surgeEndsAt: Long = 0,
    val lastSeenAt: Long = 0,
    val dailyStreak: Int = 0,
    /** Epoch-day of the last claimed daily gift, -1 if never. */
    val lastDailyDay: Long = -1,
    val taps: Long = 0,
    val adsWatched: Int = 0,
)

/** A reward the player can claim, optionally multiplied by watching a rewarded video. */
enum class OfferKind { Welcome, Comet, Daily, BigBang }

data class Offer(
    val kind: OfferKind,
    val baseAmount: Double,
    /** Multiplier applied when the player chooses to watch a video. */
    val adMultiplier: Double,
    /** Seconds away (Welcome) or streak day (Daily). */
    val extra: Long = 0,
    val cancellable: Boolean = false,
)

data class Comet(val id: Int, val bornAt: Long) {
    companion object {
        const val LIFETIME_MS = 9_000L
    }
}

data class Toast(val id: Int, val text: String)
