package com.bigbang.idle

import android.app.Activity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.bigbang.idle.ads.AdProvider
import com.bigbang.idle.ads.AdResult
import com.bigbang.idle.ads.AdSurface
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * Google's public TEST ad units. They always fill and never risk your AdMob account.
 * Replace them (and the APPLICATION_ID in AndroidManifest.xml) with your own IDs for release.
 */
private object AdUnits {
    const val BANNER = "ca-app-pub-3940256099942544/9214589741" // adaptive banner
    const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val REWARDED = "ca-app-pub-3940256099942544/5224354917"
}

class AdMobProvider(private val activity: Activity) : AdProvider, AdSurface {
    private var started = false
    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null
    private var loadingInterstitial = false
    private var loadingRewarded = false
    private var fullScreenShowing = false

    override fun preload() {
        if (started) {
            loadInterstitial()
            loadRewarded()
            return
        }
        started = true
        MobileAds.initialize(activity) {
            // The init callback may arrive off the main thread; ad loading must happen on it.
            activity.runOnUiThread {
                loadInterstitial()
                loadRewarded()
            }
        }
    }

    private fun loadRewarded() {
        if (rewarded != null || loadingRewarded) return
        loadingRewarded = true
        RewardedAd.load(
            activity, AdUnits.REWARDED, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewarded = ad
                    loadingRewarded = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewarded = null
                    loadingRewarded = false
                }
            },
        )
    }

    private fun loadInterstitial() {
        if (interstitial != null || loadingInterstitial) return
        loadingInterstitial = true
        InterstitialAd.load(
            activity, AdUnits.INTERSTITIAL, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    loadingInterstitial = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    loadingInterstitial = false
                }
            },
        )
    }

    override fun showRewarded(placement: String, onFinished: (AdResult) -> Unit) {
        val ad = rewarded
        if (ad == null || fullScreenShowing) {
            loadRewarded()
            onFinished(AdResult.Unavailable)
            return
        }
        rewarded = null
        fullScreenShowing = true
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                fullScreenShowing = false
                loadRewarded()
                onFinished(if (earned) AdResult.Rewarded else AdResult.Dismissed)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                fullScreenShowing = false
                loadRewarded()
                onFinished(AdResult.Unavailable)
            }
        }
        ad.show(activity) { earned = true }
    }

    override fun showInterstitial(onClosed: () -> Unit) {
        val ad = interstitial
        if (ad == null || fullScreenShowing) {
            loadInterstitial()
            onClosed()
            return
        }
        interstitial = null
        fullScreenShowing = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                fullScreenShowing = false
                loadInterstitial()
                onClosed()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                fullScreenShowing = false
                loadInterstitial()
                onClosed()
            }
        }
        ad.show(activity)
    }

    @Composable
    override fun Banner(modifier: Modifier) {
        val widthDp = LocalConfiguration.current.screenWidthDp
        // Reserve the banner's height up front so the layout doesn't jump when the ad arrives.
        Box(modifier.heightIn(min = 50.dp), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { ctx ->
                    AdView(ctx).apply {
                        setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, widthDp))
                        adUnitId = AdUnits.BANNER
                        loadAd(AdRequest.Builder().build())
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}
