import UIKit
import AppTrackingTransparency
import GoogleMobileAds
import ComposeApp

/// Bridges the shared Kotlin game to the Google Mobile Ads SDK (v12+ API, no "GAD" prefixes).
final class AdMobBridge: NSObject, IosAdBridge {
    static let shared = AdMobBridge()

    /// Google's public TEST ad units. Replace with your own (and GADApplicationIdentifier in project.yml) for release.
    private enum Unit {
        static let banner = "ca-app-pub-3940256099942544/2934735716"
        static let interstitial = "ca-app-pub-3940256099942544/4411468910"
        static let rewarded = "ca-app-pub-3940256099942544/1712485313"
    }

    private var started = false
    private var interstitial: InterstitialAd?
    private var rewarded: RewardedAd?
    private var loadingInterstitial = false
    private var loadingRewarded = false
    private var fullScreenShowing = false
    private var earned = false
    private var onRewardedFinished: ((AdResult) -> Void)?
    private var onInterstitialClosed: (() -> Void)?

    // MARK: IosAdBridge

    func preload() {
        if started {
            loadInterstitial()
            loadRewarded()
            return
        }
        started = true
        let startSdk = { [weak self] in
            MobileAds.shared.start { _ in
                DispatchQueue.main.async {
                    self?.loadInterstitial()
                    self?.loadRewarded()
                }
            }
        }
        // App Tracking Transparency prompt (needs NSUserTrackingUsageDescription). Ads load either way;
        // the answer only changes personalisation.
        ATTrackingManager.requestTrackingAuthorization { _ in DispatchQueue.main.async(execute: startSdk) }
    }

    func showRewarded(onResult: @escaping (AdResult) -> Void) {
        guard let ad = rewarded, !fullScreenShowing, let vc = topViewController() else {
            loadRewarded()
            onResult(AdResult.unavailable)
            return
        }
        rewarded = nil
        fullScreenShowing = true
        earned = false
        onRewardedFinished = onResult
        ad.fullScreenContentDelegate = self
        ad.present(from: vc) { [weak self] in self?.earned = true }
    }

    func showInterstitial(onClosed: @escaping () -> Void) {
        guard let ad = interstitial, !fullScreenShowing, let vc = topViewController() else {
            loadInterstitial()
            onClosed()
            return
        }
        interstitial = nil
        fullScreenShowing = true
        onInterstitialClosed = onClosed
        ad.fullScreenContentDelegate = self
        ad.present(from: vc)
    }

    func createBannerView() -> UIView {
        let banner = BannerView(adSize: AdSizeBanner)
        banner.adUnitID = Unit.banner
        banner.rootViewController = topViewController()
        banner.load(Request())
        return banner
    }

    // MARK: Loading

    private func loadRewarded() {
        guard rewarded == nil, !loadingRewarded else { return }
        loadingRewarded = true
        RewardedAd.load(with: Unit.rewarded, request: Request()) { [weak self] ad, _ in
            self?.rewarded = ad
            self?.loadingRewarded = false
        }
    }

    private func loadInterstitial() {
        guard interstitial == nil, !loadingInterstitial else { return }
        loadingInterstitial = true
        InterstitialAd.load(with: Unit.interstitial, request: Request()) { [weak self] ad, _ in
            self?.interstitial = ad
            self?.loadingInterstitial = false
        }
    }

    private func topViewController() -> UIViewController? {
        let scene = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }
        var top = scene?.windows.first(where: { $0.isKeyWindow })?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }
}

// MARK: Full-screen callbacks

extension AdMobBridge: FullScreenContentDelegate {
    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        fullScreenShowing = false
        if ad is RewardedAd {
            loadRewarded()
            let done = onRewardedFinished
            onRewardedFinished = nil
            done?(earned ? AdResult.rewarded : AdResult.dismissed)
        } else {
            loadInterstitial()
            let done = onInterstitialClosed
            onInterstitialClosed = nil
            done?()
        }
    }

    func ad(_ ad: FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        fullScreenShowing = false
        if ad is RewardedAd {
            loadRewarded()
            let done = onRewardedFinished
            onRewardedFinished = nil
            done?(AdResult.unavailable)
        } else {
            loadInterstitial()
            let done = onInterstitialClosed
            onInterstitialClosed = nil
            done?()
        }
    }
}
