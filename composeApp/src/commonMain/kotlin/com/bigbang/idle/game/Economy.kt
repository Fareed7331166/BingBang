package com.bigbang.idle.game

import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow

enum class GeneratorKind { Dust, Star, Planet, Life, Civilization, Galaxy, BlackHole, Universe }

class GeneratorDef(
    val kind: GeneratorKind,
    val name: String,
    val blurb: String,
    val baseCost: Double,
    /** Stardust per second produced by ONE unit, before multipliers. */
    val baseRate: Double,
)

/** All tuning knobs live here so the economy can be rebalanced in one place. */
object Economy {
    const val COST_GROWTH = 1.15

    // Offline ("welcome back") earnings
    const val OFFLINE_CAP_SECONDS = 8 * 3600.0
    const val OFFLINE_EFFICIENCY = 0.5
    const val OFFLINE_MIN_SECONDS = 120.0
    const val OFFLINE_AD_MULTIPLIER = 3.0

    // Cosmic Surge (rewarded-video boost)
    const val SURGE_MULTIPLIER = 2.0
    const val SURGE_STEP_MS = 5 * 60_000L
    const val SURGE_CAP_MS = 30 * 60_000L

    // Comets
    const val COMET_AD_MULTIPLIER = 3.0
    const val COMET_REWARD_SECONDS_OF_PRODUCTION = 300.0

    // Daily gift
    const val DAILY_AD_MULTIPLIER = 2.0
    const val DAILY_REWARD_SECONDS_OF_PRODUCTION = 600.0
    const val DAILY_MIN_REWARD = 500.0
    const val DAY_MS = 86_400_000L

    // Prestige ("Big Bang")
    const val DARK_MATTER_BONUS = 0.25
    const val PRESTIGE_DIVISOR = 5e5
    const val BIG_BANG_AD_MULTIPLIER = 1.5
    const val STARTING_STARDUST_AFTER_BIG_BANG = 10.0

    // Tapping
    const val TAP_RATE_SHARE = 0.03
    const val TAP_UPGRADE_BASE_COST = 40.0
    const val TAP_UPGRADE_GROWTH = 2.4

    /** Owning this many of a generator doubles ITS output. */
    val milestones = intArrayOf(25, 50, 100, 200, 300, 400)

    val generators: List<GeneratorDef> = listOf(
        GeneratorDef(GeneratorKind.Dust, "Cosmic Dust", "Grains that start it all", 15.0, 1.0),
        GeneratorDef(GeneratorKind.Star, "Star", "Ignite a fusion furnace", 100.0, 5.0),
        GeneratorDef(GeneratorKind.Planet, "Planet", "Worlds in orbit", 1_100.0, 40.0),
        GeneratorDef(GeneratorKind.Life, "Living World", "Oceans, forests, life", 12_000.0, 235.0),
        GeneratorDef(GeneratorKind.Civilization, "Civilization", "They build. They pay tribute.", 130_000.0, 1_300.0),
        GeneratorDef(GeneratorKind.Galaxy, "Galaxy", "Hundreds of billions of stars", 1_400_000.0, 7_000.0),
        GeneratorDef(GeneratorKind.BlackHole, "Black Hole", "Light itself pays rent", 20_000_000.0, 39_000.0),
        GeneratorDef(GeneratorKind.Universe, "Pocket Universe", "A cosmos of your own", 330_000_000.0, 220_000.0),
    )

    fun milestoneMultiplier(owned: Int): Double {
        var m = 1.0
        for (ms in milestones) if (owned >= ms) m *= 2.0
        return m
    }

    fun nextMilestone(owned: Int): Int? = milestones.firstOrNull { owned < it }

    fun milestoneCrossed(before: Int, after: Int): Boolean =
        milestones.any { before < it && after >= it }

    /** Total price of buying [count] units when [owned] are already held. */
    fun costOf(def: GeneratorDef, owned: Int, count: Int): Double {
        if (count <= 0) return 0.0
        return def.baseCost * COST_GROWTH.pow(owned) * (COST_GROWTH.pow(count) - 1.0) / (COST_GROWTH - 1.0)
    }

    /** Largest n such that costOf(def, owned, n) <= budget. */
    fun maxAffordable(def: GeneratorDef, owned: Int, budget: Double): Int {
        val first = def.baseCost * COST_GROWTH.pow(owned)
        if (budget < first || first.isInfinite()) return 0
        var n = floor(ln(budget * (COST_GROWTH - 1.0) / first + 1.0) / ln(COST_GROWTH)).toInt()
        // Correct tiny floating-point drift in both directions.
        while (n > 0 && costOf(def, owned, n) > budget) n--
        while (costOf(def, owned, n + 1) <= budget) n++
        return n
    }

    fun tapUpgradeCost(level: Int): Double = TAP_UPGRADE_BASE_COST * TAP_UPGRADE_GROWTH.pow(level)
}
