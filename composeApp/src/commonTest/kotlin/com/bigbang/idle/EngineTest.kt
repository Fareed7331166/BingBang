package com.bigbang.idle

import com.bigbang.idle.game.Economy
import com.bigbang.idle.game.Engine
import com.bigbang.idle.game.GameState
import com.bigbang.idle.game.SaveCodec
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class EngineTest {
    private val dust = Economy.generators[0]
    private val star = Economy.generators[1]

    private fun approx(a: Double, b: Double, eps: Double = 1e-6) =
        assertTrue(abs(a - b) <= eps * maxOf(1.0, abs(a), abs(b)), "expected $b but was $a")

    private fun state(vararg owned: Int, stardust: Double = 0.0) =
        GameState(stardust = stardust, owned = List(Economy.generators.size) { owned.getOrElse(it) { 0 } })

    @Test fun costOfOneMatchesFormula() {
        approx(Economy.costOf(dust, 0, 1), 15.0)
        approx(Economy.costOf(dust, 10, 1), 15.0 * Economy.COST_GROWTH.pow(10))
    }

    @Test fun costOfManyEqualsSumOfSingles() {
        var sum = 0.0
        for (k in 0 until 10) sum += Economy.costOf(star, 7 + k, 1)
        approx(Economy.costOf(star, 7, 10), sum)
    }

    @Test fun maxAffordableIsTheTightBound() {
        for (g in Economy.generators) for (owned in listOf(0, 1, 13, 80, 250)) for (budget in listOf(1.0, 99.0, 1e4, 1.234e7, 9.9e12, 1e30)) {
            val n = Economy.maxAffordable(g, owned, budget)
            assertTrue(Economy.costOf(g, owned, n) <= budget, "${g.name} owned=$owned budget=$budget n=$n too many")
            assertTrue(Economy.costOf(g, owned, n + 1) > budget, "${g.name} owned=$owned budget=$budget n=$n too few")
        }
    }

    @Test fun milestonesDoubleOutput() {
        assertEquals(1.0, Economy.milestoneMultiplier(24))
        assertEquals(2.0, Economy.milestoneMultiplier(25))
        assertEquals(4.0, Economy.milestoneMultiplier(50))
        assertEquals(25, Economy.nextMilestone(0))
        assertEquals(50, Economy.nextMilestone(25))
        assertTrue(Economy.milestoneCrossed(24, 25))
        assertTrue(!Economy.milestoneCrossed(25, 30))
    }

    @Test fun productionAndTap() {
        val s = state(10, 5) // 10 dust + 5 stars
        val rate = 10 * dust.baseRate + 5 * star.baseRate
        approx(Engine.baseRate(s), rate)
        approx(Engine.tapValue(s, 0), 1.0 + Economy.TAP_RATE_SHARE * rate)
    }

    @Test fun darkMatterAndSurgeMultiplyProduction() {
        val s = state(10).copy(darkMatter = 5, surgeEndsAt = 10_000)
        val plain = 10 * dust.baseRate * (1.0 + Economy.DARK_MATTER_BONUS * 5)
        approx(Engine.baseRate(s), plain)
        approx(Engine.rate(s, 5_000), plain * Economy.SURGE_MULTIPLIER)
        approx(Engine.rate(s, 20_000), plain) // surge expired
    }

    @Test fun buyDeductsCostAndRejectsWhenBroke() {
        val broke = state(stardust = 14.9)
        assertEquals(broke, Engine.buy(broke, 0, 1))
        val ok = Engine.buy(state(stardust = 20.0), 0, 1)
        assertEquals(1, ok.owned[0])
        approx(ok.stardust, 5.0)
    }

    @Test fun grantTracksRunAndLifetime() {
        val s = Engine.grant(GameState(), 100.0)
        approx(s.stardust, 100.0); approx(s.runEarned, 100.0); approx(s.totalEarned, 100.0)
    }

    @Test fun offlineEarningsAreCappedAndDiscounted() {
        val s = state(0, 10)
        val rate = Engine.baseRate(s)
        approx(Engine.offlineEarnings(s, 100.0), rate * 100 * Economy.OFFLINE_EFFICIENCY)
        approx(Engine.offlineEarnings(s, 30 * 3600.0), rate * Economy.OFFLINE_CAP_SECONDS * Economy.OFFLINE_EFFICIENCY)
        approx(Engine.offlineEarnings(s, -5.0), 0.0)
    }

    @Test fun surgeStacksAndCaps() {
        var s = GameState()
        s = Engine.addSurge(s, 1_000)
        assertEquals(1_000 + Economy.SURGE_STEP_MS, s.surgeEndsAt)
        s = Engine.addSurge(s, 1_000)
        assertEquals(1_000 + 2 * Economy.SURGE_STEP_MS, s.surgeEndsAt)
        repeat(20) { s = Engine.addSurge(s, 1_000) }
        assertEquals(1_000 + Economy.SURGE_CAP_MS, s.surgeEndsAt)
        assertTrue(Engine.surgeAtCap(s, 1_000))
    }

    @Test fun dailyStreakContinuesOnlyOnConsecutiveDays() {
        var s = GameState()
        assertTrue(Engine.dailyAvailable(s, 100))
        assertEquals(1, Engine.nextDailyStreak(s, 100))
        s = Engine.claimDaily(s, 100, 500.0)
        assertTrue(!Engine.dailyAvailable(s, 100))
        assertEquals(2, Engine.nextDailyStreak(s, 101))
        assertEquals(1, Engine.nextDailyStreak(s, 103)) // missed days resets
        assertTrue(Engine.dailyReward(s.copy(dailyStreak = 3), 4) > Engine.dailyReward(s, 1))
    }

    @Test fun bigBangResetsRunButKeepsDarkMatter() {
        val before = GameState(
            stardust = 1e9, runEarned = 8e6, totalEarned = 5e7,
            owned = List(Economy.generators.size) { 3 }, tapLevel = 4, darkMatter = 2, bigBangs = 1, taps = 99,
        )
        val gain = floor(sqrt(8e6 / Economy.PRESTIGE_DIVISOR)).toLong()
        assertTrue(gain >= 2, "test needs a meaningful gain")
        assertEquals(gain, Engine.bigBangGain(before))
        val after = Engine.bigBang(before)
        assertEquals(2 + gain, after.darkMatter)
        assertEquals(2, after.bigBangs)
        assertEquals(0, after.owned.sum())
        assertEquals(0, after.tapLevel)
        assertEquals(0.0, after.runEarned)
        assertEquals(5e7, after.totalEarned)
        assertEquals(99L, after.taps)
        // Video bonus: +50% dark matter
        assertEquals(2 + floor(gain * Economy.BIG_BANG_AD_MULTIPLIER).toLong(), Engine.bigBang(before, Economy.BIG_BANG_AD_MULTIPLIER).darkMatter)
    }

    @Test fun bigBangIsANoOpBeforeThreshold() {
        val s = GameState(runEarned = Economy.PRESTIGE_DIVISOR * 0.9)
        assertEquals(0L, Engine.bigBangGain(s))
        assertEquals(s, Engine.bigBang(s))
    }

    @Test fun saveRoundTripsAndSurvivesGarbage() {
        val s = GameState(stardust = 1.5e12, owned = List(Economy.generators.size) { it }, darkMatter = 7, surgeEndsAt = 123456789012)
        assertEquals(s, SaveCodec.decode(SaveCodec.encode(s)))
        assertEquals(GameState(), SaveCodec.decode("{not json"))
        assertEquals(GameState(), SaveCodec.decode(null))
        assertEquals(GameState(), SaveCodec.decode(""))
    }

    @Test fun oldSavesWithFewerGeneratorsArePadded() {
        val restored = SaveCodec.decode("""{"stardust":5.0,"owned":[3,2]}""")
        assertEquals(Economy.generators.size, restored.owned.size)
        assertEquals(listOf(3, 2, 0), restored.owned.take(3))
        assertNotEquals(0.0, restored.stardust)
    }
}
