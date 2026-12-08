package com.bigbang.idle.game

import com.bigbang.idle.PlatformServices
import com.bigbang.idle.ads.AdPolicy
import com.bigbang.idle.ads.AdResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.random.Random

/**
 * Owns the live game: the tick loop, persistence, reward offers, comets and every ad placement.
 * UI code only reads the StateFlows and calls the public functions.
 */
class GameController(
    private val platform: PlatformServices,
    private val scope: CoroutineScope,
) {
    private val clock = platform.clock
    private val ads = platform.ads

    private val sessionStartedAt = clock.nowMillis()
    private var lastFullScreenAdAt = 0L
    private var nextCometAt = sessionStartedAt + FIRST_COMET_DELAY_MS
    private var cometSeq = 0
    private var toastSeq = 0
    private val offerQueue = ArrayDeque<Offer>()

    private val _state = MutableStateFlow(SaveCodec.decode(platform.storage.read()))
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _offer = MutableStateFlow<Offer?>(null)
    val offer: StateFlow<Offer?> = _offer.asStateFlow()

    /** true while a rewarded video is on screen, so dialogs can disable their buttons. */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _comet = MutableStateFlow<Comet?>(null)
    val comet: StateFlow<Comet?> = _comet.asStateFlow()

    private val _toast = MutableStateFlow<Toast?>(null)
    val toast: StateFlow<Toast?> = _toast.asStateFlow()

    init {
        ads.preload()
        scope.launch {
            platform.foreground.collect { visible -> if (visible) onForeground() else onBackground() }
        }
        scope.launch { gameLoop() }
    }

    fun now(): Long = clock.nowMillis()

    // ---- Player actions -------------------------------------------------------------------

    /** Returns the stardust gained so the UI can float the number. */
    fun tap(): Double {
        val t = now()
        var gained = 0.0
        _state.update {
            gained = Engine.tapValue(it, t)
            Engine.tap(it, t)
        }
        return gained
    }

    fun buy(index: Int, count: Int) {
        if (count <= 0) return
        val before = _state.value
        val after = Engine.buy(before, index, count)
        if (after === before) return
        _state.value = after
        if (Economy.milestoneCrossed(before.owned[index], after.owned[index])) {
            toast("${Economy.generators[index].name} milestone! Output x2")
            maybeInterstitial()
        }
    }

    fun buyTapUpgrade() = _state.update { Engine.buyTapUpgrade(it) }

    fun onCometTapped() {
        if (_comet.value == null || _offer.value != null) return
        _comet.value = null
        enqueue(Offer(OfferKind.Comet, Engine.cometReward(_state.value, now()), Economy.COMET_AD_MULTIPLIER))
    }

    fun requestBigBang() {
        val gain = Engine.bigBangGain(_state.value)
        if (gain <= 0 || _offer.value != null) return
        enqueue(
            Offer(
                OfferKind.BigBang, gain.toDouble(), Economy.BIG_BANG_AD_MULTIPLIER,
                cancellable = true,
            ),
        )
    }

    fun claimDailyGift() {
        val s = _state.value
        val today = Engine.epochDay(now())
        if (!Engine.dailyAvailable(s, today) || _offer.value != null) return
        val streak = Engine.nextDailyStreak(s, today)
        enqueue(Offer(OfferKind.Daily, Engine.dailyReward(s, streak), Economy.DAILY_AD_MULTIPLIER, extra = streak.toLong()))
    }

    fun dailyAvailable(): Boolean = Engine.dailyAvailable(_state.value, Engine.epochDay(now()))

    fun cancelOffer() {
        val o = _offer.value ?: return
        if (o.cancellable && !_busy.value) advanceQueue()
    }

    /** Resolve the open offer: plain claim, or watch a rewarded video for the multiplier. */
    fun resolveOffer(withAd: Boolean) {
        val o = _offer.value ?: return
        if (_busy.value) return
        if (!withAd) {
            applyOffer(o, 1.0)
            advanceQueue()
            // A Big Bang is a natural break; Welcome/Comet/Daily claims are not (don't pile on).
            if (o.kind == OfferKind.BigBang) maybeInterstitial()
            return
        }
        _busy.value = true
        ads.showRewarded("offer_${o.kind.name.lowercase()}") { result ->
            _busy.value = false
            lastFullScreenAdAt = now()
            when (result) {
                AdResult.Rewarded -> {
                    _state.update { it.copy(adsWatched = it.adsWatched + 1) }
                    applyOffer(o, o.adMultiplier)
                    advanceQueue()
                }
                AdResult.Unavailable -> {
                    // No fill is not the player's fault: give the normal reward and say why.
                    toast("No video available right now. Claimed normally.")
                    applyOffer(o, 1.0)
                    advanceQueue()
                }
                AdResult.Dismissed -> toast("Watch the whole video to get the bonus")
            }
        }
    }

    /** Rewarded: +5 minutes of x2 production (stacks up to 30 minutes). */
    fun watchSurgeAd() {
        if (_busy.value || _offer.value != null) return
        if (Engine.surgeAtCap(_state.value, now())) {
            toast("Cosmic Surge is already maxed out")
            return
        }
        _busy.value = true
        ads.showRewarded("surge") { result ->
            _busy.value = false
            lastFullScreenAdAt = now()
            when (result) {
                AdResult.Rewarded -> {
                    _state.update { Engine.addSurge(it, now()).copy(adsWatched = it.adsWatched + 1) }
                    toast("Cosmic Surge: production x2")
                }
                AdResult.Unavailable -> toast("No video available right now. Try again soon.")
                AdResult.Dismissed -> toast("Watch the whole video to get the boost")
            }
        }
    }

    // ---- Offers ---------------------------------------------------------------------------

    private fun enqueue(offer: Offer) {
        if (_offer.value == null) _offer.value = offer else offerQueue.addLast(offer)
    }

    private fun advanceQueue() {
        _offer.value = offerQueue.removeFirstOrNull()
    }

    private fun applyOffer(o: Offer, multiplier: Double) {
        val amount = o.baseAmount * multiplier
        when (o.kind) {
            OfferKind.Welcome, OfferKind.Comet -> _state.update { Engine.grant(it, amount) }
            OfferKind.Daily -> _state.update { Engine.claimDaily(it, Engine.epochDay(now()), amount) }
            OfferKind.BigBang -> {
                _state.update { Engine.bigBang(it, multiplier) }
                toast("The universe is reborn. +${formatNumber(floor(o.baseAmount * multiplier))} Dark Matter")
            }
        }
        save()
    }

    // ---- Interstitial (natural breaks only) -----------------------------------------------

    private fun maybeInterstitial() {
        val t = now()
        if (!AdPolicy.canShowInterstitial(t, lastFullScreenAdAt, sessionStartedAt)) return
        lastFullScreenAdAt = t
        ads.showInterstitial {}
    }

    // ---- Lifecycle / loop -----------------------------------------------------------------

    private fun onForeground() {
        val t = now()
        val s = _state.value
        if (s.lastSeenAt > 0) {
            val away = (t - s.lastSeenAt) / 1000.0
            val earned = Engine.offlineEarnings(s, away)
            if (away >= Economy.OFFLINE_MIN_SECONDS && earned >= 1.0) {
                enqueue(Offer(OfferKind.Welcome, earned, Economy.OFFLINE_AD_MULTIPLIER, extra = away.toLong()))
            }
        }
        _state.update { it.copy(lastSeenAt = t) }
        // Don't greet brand-new players with a gift dialog; they haven't played yet.
        if (s.totalEarned > 500 && dailyAvailable()) claimDailyGift()
    }

    private fun onBackground() = save()

    private suspend fun gameLoop() {
        var last = clock.nowMillis()
        var sinceSave = 0L
        while (true) {
            delay(TICK_MS)
            val t = clock.nowMillis()
            val gap = t - last
            last = t
            if (!platform.foreground.value) continue
            if (gap > SUSPEND_GAP_MS) {
                // The OS froze us (iOS suspends quickly) - treat like coming back from being away.
                onForeground()
                continue
            }
            // Deliberately does NOT touch lastSeenAt: that is stamped only by save()/onBackground()/onForeground(),
            // so a tick can never overwrite the "away since" time before the welcome-back offer reads it.
            _state.update { Engine.tick(it, t, gap / 1000.0) }
            updateComet(t)
            sinceSave += gap
            if (sinceSave >= SAVE_EVERY_MS) {
                save()
                sinceSave = 0
            }
        }
    }

    private fun updateComet(t: Long) {
        val c = _comet.value
        if (c != null) {
            if (t - c.bornAt > Comet.LIFETIME_MS) _comet.value = null
            return
        }
        if (t >= nextCometAt && _offer.value == null && _state.value.totalEarned >= 200) {
            _comet.value = Comet(++cometSeq, t)
            nextCometAt = t + Random.nextLong(COMET_MIN_GAP_MS, COMET_MAX_GAP_MS)
        }
    }

    /** Persists the game. lastSeenAt is stamped here so state and "away since" are always saved together. */
    private fun save() {
        val t = now()
        _state.update { it.copy(lastSeenAt = t) }
        platform.storage.write(SaveCodec.encode(_state.value))
    }

    private fun toast(text: String) {
        val id = ++toastSeq
        _toast.value = Toast(id, text)
        scope.launch {
            delay(2600)
            if (_toast.value?.id == id) _toast.value = null
        }
    }

    private companion object {
        const val TICK_MS = 100L
        const val SAVE_EVERY_MS = 5_000L
        const val SUSPEND_GAP_MS = 20_000L
        const val FIRST_COMET_DELAY_MS = 75_000L
        const val COMET_MIN_GAP_MS = 90_000L
        const val COMET_MAX_GAP_MS = 180_000L
    }
}
