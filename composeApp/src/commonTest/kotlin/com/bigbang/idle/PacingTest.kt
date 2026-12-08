package com.bigbang.idle

import com.bigbang.idle.game.Economy
import com.bigbang.idle.game.Engine
import com.bigbang.idle.game.GameState
import com.bigbang.idle.game.formatClock
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A simple bot plays the game (N taps/second, always buys the best payback) so the economy's pacing is
 * measured, not guessed. Retention depends on it: too slow and players leave before the hook lands.
 */
class PacingTest {

    /** Seconds until this run has earned [target] stardust, or -1 if it takes longer than 4 hours. */
    private fun secondsToEarn(target: Double, tapsPerSecond: Int, withSurge: Boolean, darkMatter: Long = 0): Long {
        var s = GameState(darkMatter = darkMatter)
        var t = 0L
        var surgeVideos = 0
        while (t < 4 * 3600 * 1000L) {
            if (withSurge && !Engine.surgeActive(s, t) && surgeVideos < 6) { s = Engine.addSurge(s, t); surgeVideos++ }
            s = Engine.tick(s, t, 1.0)
            repeat(tapsPerSecond) { s = Engine.tap(s, t) }
            var progress = true
            while (progress) {
                progress = false
                val best = Economy.generators.indices
                    .filter { s.stardust >= Economy.costOf(Economy.generators[it], s.owned[it], 1) }
                    .minByOrNull { Economy.costOf(Economy.generators[it], s.owned[it], 1) / Engine.unitRate(s, it) }
                if (best != null) { s = Engine.buy(s, best, 1); progress = true }
            }
            if (s.runEarned >= target) return t / 1000
            t += 1000
        }
        return -1
    }

    private fun mins(sec: Long) = if (sec < 0) "never" else formatClock(sec * 1000)

    @Test fun firstBigBangArrivesQuickly() {
        val first = Economy.PRESTIGE_DIVISOR
        val active = secondsToEarn(first, 3, false)
        val boosted = secondsToEarn(first, 3, true)
        val lazy = secondsToEarn(first, 1, false)
        println("PACING first Big Bang available (run total ${first.toLong()}): 3 taps/s=${mins(active)}  3 taps/s+surge videos=${mins(boosted)}  1 tap/s=${mins(lazy)}")
        assertTrue(active in 1..(20 * 60), "active player should reach the first Big Bang within 20 min, got ${mins(active)}")
        assertTrue(boosted in 1 until active, "surge videos must speed the player up (${mins(boosted)} vs ${mins(active)})")
        assertTrue(lazy in 1..(30 * 60), "even a 1 tap/s player should get there within 30 min, got ${mins(lazy)}")
    }

    @Test fun earlyNumbersGrowFastEnoughToHook() {
        val tenK = secondsToEarn(1e4, 3, false)
        println("PACING 10K stardust: ${mins(tenK)}")
        assertTrue(tenK in 1..(5 * 60), "10K should arrive within the first 5 minutes, got ${mins(tenK)}")
    }

    @Test fun secondRunIsMuchFasterThanTheFirst() {
        // The prestige promise: "again, faster". 4 Dark Matter should at least cut a 10M run by a third.
        val run1 = secondsToEarn(1e7, 3, false)
        val run2 = secondsToEarn(1e7, 3, false, darkMatter = 4)
        println("PACING 10M run total: first run=${mins(run1)}  after 4 Dark Matter=${mins(run2)}")
        assertTrue(run1 > 0 && run2 > 0 && run2 < run1 * 2 / 3, "second run should be >33% faster: ${mins(run1)} -> ${mins(run2)}")
    }
}
