package com.bigbang.idle.ads

enum class AdResult {
    /** The viewer watched enough of the video to earn the reward. */
    Rewarded,

    /** The viewer closed the ad early: no reward, but they may try again. */
    Dismissed,

    /** No ad could be shown (no fill, offline, not loaded yet). Never punish the player for this. */
    Unavailable,
}

/**
 * The single seam between the shared game and an ad network (logic only; see [AdSurface] for UI).
 *  - Android: AdMob (androidMain/AdMobProvider.kt)
 *  - iOS: AdMob via a Swift bridge (iosApp/AdMobBridge.swift)
 *  - Desktop / previews / tests: [FakeAdProvider]
 */
interface AdProvider {
    /** Start loading the next rewarded + interstitial ad. Safe to call repeatedly. */
    fun preload() {}

    fun showRewarded(placement: String, onFinished: (AdResult) -> Unit)

    fun showInterstitial(onClosed: () -> Unit)
}

/**
 * Interstitials hurt retention when they are mistimed, so they are gated hard:
 * never in the first minutes of a session and never closer than [MIN_GAP_MS] to any other full-screen ad.
 * Call sites additionally restrict themselves to natural breaks (after a Big Bang, after a milestone).
 */
object AdPolicy {
    const val GRACE_MS = 3 * 60_000L
    const val MIN_GAP_MS = 4 * 60_000L

    fun canShowInterstitial(now: Long, lastFullScreenAdAt: Long, sessionStartedAt: Long): Boolean =
        now - sessionStartedAt >= GRACE_MS && now - lastFullScreenAdAt >= MIN_GAP_MS
}
