package com.bigbang.idle

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.ComposeUIViewController
import com.bigbang.idle.ads.AdProvider
import com.bigbang.idle.ads.AdResult
import com.bigbang.idle.ads.AdSurface
import platform.Foundation.NSDate
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIView
import platform.UIKit.UIViewController

/**
 * Implemented in Swift (iosApp/iosApp/AdMobBridge.swift) on top of the Google Mobile Ads SDK.
 * Keeping the ad SDK on the Swift side avoids Kotlin/Native cinterop for AdMob entirely.
 */
interface IosAdBridge {
    fun preload()
    fun showRewarded(onResult: (AdResult) -> Unit)
    fun showInterstitial(onClosed: () -> Unit)
    fun createBannerView(): UIView
}

fun MainViewController(bridge: IosAdBridge): UIViewController {
    val ads = IosAdProvider(bridge)
    val platform = PlatformServices(
        storage = UserDefaultsSaveStorage(),
        ads = ads,
        clock = GameClock { (NSDate().timeIntervalSince1970 * 1000).toLong() },
    )
    return ComposeUIViewController { App(platform, ads) }
}

private class IosAdProvider(private val bridge: IosAdBridge) : AdProvider, AdSurface {
    override fun preload() = bridge.preload()

    override fun showRewarded(placement: String, onFinished: (AdResult) -> Unit) = bridge.showRewarded(onFinished)

    override fun showInterstitial(onClosed: () -> Unit) = bridge.showInterstitial(onClosed)

    @Composable
    override fun Banner(modifier: Modifier) {
        Box(modifier.height(50.dp), contentAlignment = Alignment.Center) {
            UIKitView(
                factory = { bridge.createBannerView() },
                modifier = Modifier.width(320.dp).height(50.dp),
            )
        }
    }
}

private class UserDefaultsSaveStorage : SaveStorage {
    private val defaults = NSUserDefaults.standardUserDefaults
    override fun read(): String? = defaults.stringForKey(KEY)
    override fun write(data: String) = defaults.setObject(data, forKey = KEY)

    private companion object {
        const val KEY = "bigbang_idle_save"
    }
}
