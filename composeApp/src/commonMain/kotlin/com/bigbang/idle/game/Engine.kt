package com.bigbang.idle.game

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Pure, side-effect-free game rules. Everything here is unit-tested. */
object Engine {

    fun darkMatterMultiplier(s: GameState): Double = 1.0 + Economy.DARK_MATTER_BONUS * s.darkMatter

    /** Output of ONE unit of generator [i], with milestone + dark matter bonuses (no surge). */
    fun unitRate(s: GameState, i: Int): Double =
        Economy.generators[i].baseRate * Economy.milestoneMultiplier(s.owned[i]) * darkMatterMultiplier(s)

    /** Stardust/second excluding the temporary surge. */
    fun baseRate(s: GameState): Double {
        var sum = 0.0
        for (i in s.owned.indices) sum += s.owned[i] * unitRate(s, i)
        return sum
    }

    fun surgeActive(s: GameState, now: Long): Boolean = s.surgeEndsAt > now

    fun surgeRemainingMs(s: GameState, now: Long): Long = max(0L, s.surgeEndsAt - now)

    private fun surgeFactor(s: GameState, now: Long) = if (surgeActive(s, now)) Economy.SURGE_MULTIPLIER else 1.0

    /** Stardust/second right now. */
    fun rate(s: GameState, now: Long): Double = baseRate(s) * surgeFactor(s, now)

    fun tapValue(s: GameState, now: Long): Double {
        val flat = (1.0 + s.tapLevel) * darkMatterMultiplier(s)
        return (flat + Economy.TAP_RATE_SHARE * baseRate(s)) * surgeFactor(s, now)
    }

    fun grant(s: GameState, amount: Double): GameState =
        if (amount <= 0.0) s else s.copy(
            stardust = s.stardust + amount,
            runEarned = s.runEarned + amount,
            totalEarned = s.totalEarned + amount,
        )

    fun tick(s: GameState, now: Long, dtSeconds: Double): GameState =
        grant(s, rate(s, now) * dtSeconds)

    fun tap(s: GameState, now: Long): GameState =
        grant(s, tapValue(s, now)).let { it.copy(taps = it.taps + 1) }

    fun buy(s: GameState, index: Int, count: Int): GameState {
        if (count <= 0) return s
        val cost = Economy.costOf(Economy.generators[index], s.owned[index], count)
        if (s.stardust < cost) return s
        val owned = s.owned.toMutableList()
        owned[index] += count
        return s.copy(stardust = s.stardust - cost, owned = owned)
    }

    fun buyTapUpgrade(s: GameState): GameState {
        val cost = Economy.tapUpgradeCost(s.tapLevel)
        if (s.stardust < cost) return s
        return s.copy(stardust = s.stardust - cost, tapLevel = s.tapLevel + 1)
    }

    // ---- Cosmic Surge (rewarded boost) ----------------------------------------------------

    fun surgeAtCap(s: GameState, now: Long): Boolean = surgeRemainingMs(s, now) >= Economy.SURGE_CAP_MS

    fun addSurge(s: GameState, now: Long): GameState {
        val start = max(s.surgeEndsAt, now)
        val ends = min(start + Economy.SURGE_STEP_MS, now + Economy.SURGE_CAP_MS)
        return s.copy(surgeEndsAt = ends)
    }

    // ---- Offline / comet / daily rewards --------------------------------------------------

    fun offlineEarnings(s: GameState, secondsAway: Double): Double =
        baseRate(s) * min(max(secondsAway, 0.0), Economy.OFFLINE_CAP_SECONDS) * Economy.OFFLINE_EFFICIENCY

    fun cometReward(s: GameState, now: Long): Double =
        max(
            max(baseRate(s) * Economy.COMET_REWARD_SECONDS_OF_PRODUCTION, tapValue(s, now) * 30.0),
            100.0,
        )

    fun epochDay(nowMs: Long): Long = nowMs / Economy.DAY_MS

    fun dailyAvailable(s: GameState, today: Long): Boolean = s.lastDailyDay != today

    fun nextDailyStreak(s: GameState, today: Long): Int =
        if (s.lastDailyDay == today - 1) s.dailyStreak + 1 else 1

    fun dailyReward(s: GameState, streak: Int): Double {
        val base = max(baseRate(s) * Economy.DAILY_REWARD_SECONDS_OF_PRODUCTION, Economy.DAILY_MIN_REWARD)
        return base * (1.0 + 0.25 * min(streak - 1, 6))
    }

    fun claimDaily(s: GameState, today: Long, amount: Double): GameState {
        val streak = nextDailyStreak(s, today)
        return grant(s, amount).copy(dailyStreak = streak, lastDailyDay = today)
    }

    // ---- Prestige -------------------------------------------------------------------------

    fun bigBangGain(s: GameState): Long =
        floor(sqrt(s.runEarned / Economy.PRESTIGE_DIVISOR)).toLong().coerceAtLeast(0)

    /** Resets the run, keeps meta-progress, and awards Dark Matter ([bonusMultiplier] > 1 for the video bonus). */
    fun bigBang(s: GameState, bonusMultiplier: Double = 1.0): GameState {
        val gain = bigBangGain(s)
        if (gain <= 0) return s
        val dm = floor(gain * bonusMultiplier).toLong()
        return GameState(
            stardust = Economy.STARTING_STARDUST_AFTER_BIG_BANG,
            darkMatter = s.darkMatter + dm,
            bigBangs = s.bigBangs + 1,
            totalEarned = s.totalEarned,
            taps = s.taps,
            adsWatched = s.adsWatched,
            dailyStreak = s.dailyStreak,
            lastDailyDay = s.lastDailyDay,
            lastSeenAt = s.lastSeenAt,
        )
    }
}
