package com.bigbang.idle

import com.bigbang.idle.ads.AdProvider
import com.bigbang.idle.ads.AdResult
import com.bigbang.idle.game.Economy
import com.bigbang.idle.game.Engine
import com.bigbang.idle.game.GameController
import com.bigbang.idle.game.GameState
import com.bigbang.idle.game.OfferKind
import com.bigbang.idle.game.SaveCodec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class MemoryStorage(var data: String?) : SaveStorage {
    override fun read() = data
    override fun write(data: String) { this.data = data }
}

private class ScriptedAds : AdProvider {
    var rewardedResult = AdResult.Rewarded
    var rewardedShown = 0
    var interstitialShown = 0
    override fun showRewarded(placement: String, onFinished: (AdResult) -> Unit) { rewardedShown++; onFinished(rewardedResult) }
    override fun showInterstitial(onClosed: () -> Unit) { interstitialShown++; onClosed() }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ControllerTest {
    private val T0 = 1_800_000_000_000L // arbitrary "wall clock" start

    /** Stardust/second of [veteran]: 10 stars. */
    private val veteranRate = Engine.baseRate(veteran(0))

    private class Rig(val ctrl: GameController, val ads: ScriptedAds, val storage: MemoryStorage, val fg: MutableStateFlow<Boolean>)

    private fun TestScope.rig(save: GameState?, wallStart: Long = T0): Rig {
        val ads = ScriptedAds()
        val storage = MemoryStorage(save?.let(SaveCodec::encode))
        val fg = MutableStateFlow(true)
        val platform = PlatformServices(storage, ads, GameClock { wallStart + testScheduler.currentTime }, fg)
        val ctrl = GameController(platform, backgroundScope)
        runCurrent()
        return Rig(ctrl, ads, storage, fg)
    }

    private fun veteran(away: Long, wallStart: Long = T0) = GameState(
        stardust = 1_000.0, runEarned = 1_000.0, totalEarned = 50_000.0,
        owned = List(Economy.generators.size) { if (it == 1) 10 else 0 }, // 10 stars
        lastSeenAt = wallStart - away,
        lastDailyDay = Engine.epochDay(wallStart), // today's gift already claimed
    )

    @Test fun nothingOfferedOnBrandNewInstall() = runTest {
        val r = rig(null)
        assertNull(r.ctrl.offer.value)
    }

    @Test fun welcomeBackOfferAfterBeingAway() = runTest {
        val r = rig(veteran(away = 3_600_000)) // 1 hour
        val offer = assertNotNull(r.ctrl.offer.value)
        assertEquals(OfferKind.Welcome, offer.kind)
        assertEquals(veteranRate * 3600 * Economy.OFFLINE_EFFICIENCY, offer.baseAmount, 1e-6)
    }

    @Test fun noWelcomeOfferForShortAbsence() = runTest {
        assertNull(rig(veteran(away = 30_000)).ctrl.offer.value)
    }

    @Test fun claimingWithAdMultipliesTheReward() = runTest {
        val r = rig(veteran(away = 3_600_000))
        val before = r.ctrl.state.value.stardust
        r.ctrl.resolveOffer(withAd = true)
        assertEquals(1, r.ads.rewardedShown)
        val base = veteranRate * 3600 * Economy.OFFLINE_EFFICIENCY
        assertEquals(before + base * Economy.OFFLINE_AD_MULTIPLIER, r.ctrl.state.value.stardust, 1.0)
        assertEquals(1, r.ctrl.state.value.adsWatched)
        assertNull(r.ctrl.offer.value)
    }

    @Test fun plainClaimNeverShowsAnAd() = runTest {
        val r = rig(veteran(away = 3_600_000))
        val before = r.ctrl.state.value.stardust
        r.ctrl.resolveOffer(withAd = false)
        assertEquals(0, r.ads.rewardedShown)
        assertEquals(before + veteranRate * 3600 * Economy.OFFLINE_EFFICIENCY, r.ctrl.state.value.stardust, 1.0)
    }

    @Test fun noFillStillPaysTheBaseRewardAndExplainsWhy() = runTest {
        val r = rig(veteran(away = 3_600_000))
        r.ads.rewardedResult = AdResult.Unavailable
        val before = r.ctrl.state.value.stardust
        r.ctrl.resolveOffer(withAd = true)
        assertEquals(before + veteranRate * 3600 * Economy.OFFLINE_EFFICIENCY, r.ctrl.state.value.stardust, 1.0)
        assertNull(r.ctrl.offer.value)
        assertTrue(r.ctrl.toast.value!!.text.contains("No video"))
        assertEquals(0, r.ctrl.state.value.adsWatched)
    }

    @Test fun closingTheVideoEarlyKeepsTheOfferOpenWithoutReward() = runTest {
        val r = rig(veteran(away = 3_600_000))
        r.ads.rewardedResult = AdResult.Dismissed
        val before = r.ctrl.state.value.stardust
        r.ctrl.resolveOffer(withAd = true)
        assertNotNull(r.ctrl.offer.value, "player can still choose")
        assertEquals(before, r.ctrl.state.value.stardust, 1.0)
    }

    @Test fun surgeAdExtendsBoostAndStopsAtCap() = runTest {
        val r = rig(veteran(away = 0))
        repeat(10) { r.ctrl.watchSurgeAd() }
        val remaining = Engine.surgeRemainingMs(r.ctrl.state.value, r.ctrl.now())
        assertEquals(Economy.SURGE_CAP_MS, remaining)
        assertEquals(6, r.ads.rewardedShown, "30 min cap / 5 min step = 6 videos, then no more asked")
    }

    @Test fun surgeNoFillGrantsNothing() = runTest {
        val r = rig(veteran(away = 0))
        r.ads.rewardedResult = AdResult.Unavailable
        r.ctrl.watchSurgeAd()
        assertEquals(0L, Engine.surgeRemainingMs(r.ctrl.state.value, r.ctrl.now()))
    }

    @Test fun gameLoopEarnsPassiveIncomeAndAutosaves() = runTest {
        val r = rig(veteran(away = 0))
        val before = r.ctrl.state.value.stardust
        advanceTimeBy(10_050)
        val gained = r.ctrl.state.value.stardust - before
        assertEquals(veteranRate * 10, gained, veteranRate * 0.3, "passive income for 10 seconds")
        assertNotNull(r.storage.data)
        assertTrue(SaveCodec.decode(r.storage.data).stardust > before)
    }

    @Test fun backgroundingPausesEarningAndComingBackOffersWelcome() = runTest {
        val r = rig(veteran(away = 0))
        r.fg.value = false
        runCurrent()
        val frozen = r.ctrl.state.value.stardust
        advanceTimeBy(600_000) // 10 minutes in background
        assertEquals(frozen, r.ctrl.state.value.stardust, 1e-9)
        r.fg.value = true
        runCurrent()
        val offer = assertNotNull(r.ctrl.offer.value)
        assertEquals(OfferKind.Welcome, offer.kind)
        assertEquals(veteranRate * 600 * Economy.OFFLINE_EFFICIENCY, offer.baseAmount, veteranRate * 0.5)
    }

    @Test fun bigBangFlowWithVideoBonus() = runTest {
        val s = veteran(0).copy(runEarned = 8e6, stardust = 8e6)
        val gain = Engine.bigBangGain(s)
        assertTrue(gain >= 2)
        val r = rig(s)
        r.ctrl.requestBigBang()
        val offer = assertNotNull(r.ctrl.offer.value)
        assertEquals(OfferKind.BigBang, offer.kind)
        r.ctrl.resolveOffer(withAd = true)
        val after = r.ctrl.state.value
        assertEquals(kotlin.math.floor(gain * Economy.BIG_BANG_AD_MULTIPLIER).toLong(), after.darkMatter, "video bonus applied")
        assertEquals(1, after.bigBangs)
        assertEquals(0, after.owned.sum())
    }

    @Test fun bigBangCanBeCancelled() = runTest {
        val r = rig(veteran(0).copy(runEarned = 8e6))
        r.ctrl.requestBigBang()
        r.ctrl.cancelOffer()
        assertNull(r.ctrl.offer.value)
        assertEquals(0, r.ctrl.state.value.bigBangs)
    }

    @Test fun noInterstitialDuringGracePeriod() = runTest {
        val r = rig(veteran(0).copy(runEarned = 8e6, stardust = 8e6))
        // Within the first 3 minutes of a session a Big Bang must NOT trigger an interstitial.
        r.ctrl.requestBigBang()
        r.ctrl.resolveOffer(withAd = false)
        assertEquals(0, r.ads.interstitialShown)
    }

    @Test fun interstitialShownAtNaturalBreakAfterGrace() = runTest {
        val r = rig(veteran(0).copy(runEarned = 8e6, stardust = 8e6))
        advanceTimeBy(AdPolicyGrace + 1_000)
        r.ctrl.requestBigBang()
        r.ctrl.resolveOffer(withAd = false)
        assertEquals(1, r.ads.interstitialShown)
    }

    @Test fun noInterstitialWhenPlayerJustWatchedARewardedVideo() = runTest {
        val r = rig(veteran(0).copy(runEarned = 8e6, stardust = 8e6))
        advanceTimeBy(AdPolicyGrace + 1_000)
        r.ctrl.watchSurgeAd() // full-screen ad just shown
        r.ctrl.requestBigBang()
        r.ctrl.resolveOffer(withAd = false)
        assertEquals(0, r.ads.interstitialShown)
    }

    @Test fun tapGrantsStardustAndCounts() = runTest {
        val r = rig(null)
        val gained = r.ctrl.tap()
        assertEquals(1.0, gained, 1e-9)
        assertEquals(1L, r.ctrl.state.value.taps)
        assertEquals(1.0, r.ctrl.state.value.stardust, 1e-9)
    }

    @Test fun buyingAMilestoneTriggersToast() = runTest {
        val s = GameState(stardust = 1e9, owned = List(Economy.generators.size) { if (it == 0) 24 else 0 })
        val r = rig(s)
        r.ctrl.buy(0, 1)
        assertEquals(25, r.ctrl.state.value.owned[0])
        assertTrue(r.ctrl.toast.value!!.text.contains("milestone"))
    }

    @Test fun cometAppearsAndOffersReward() = runTest {
        val r = rig(veteran(0))
        advanceTimeBy(80_000)
        val comet = assertNotNull(r.ctrl.comet.value)
        r.ctrl.onCometTapped()
        assertNull(r.ctrl.comet.value)
        assertEquals(OfferKind.Comet, r.ctrl.offer.value!!.kind)
        assertTrue(comet.id > 0)
    }

    private val AdPolicyGrace = com.bigbang.idle.ads.AdPolicy.GRACE_MS
}
