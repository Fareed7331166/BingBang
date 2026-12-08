# Big Bang Idle

A cosmic idle game in **Kotlin Multiplatform + Compose Multiplatform**: one shared codebase (game rules, UI, ad flow) for **Android** and **iOS**, plus a desktop target for fast iteration.

Tap a glowing singularity to create stardust. Buy dust, stars, planets, living worlds, civilizations, galaxies, black holes and pocket universes, and watch your universe grow on screen. Collapse it in a **Big Bang** for permanent Dark Matter bonuses (+25% each), then do it again, twice as fast.

> **Docs:** [`docs/APP_IDEA.md`](docs/APP_IDEA.md) explains the idea, systems and revenue model in detail. [`docs/HOW_TO_RUN.md`](docs/HOW_TO_RUN.md) is the step-by-step guide to build and run on desktop, Android and iOS.

## Why this earns from ads

Idle games bring players back several times a day and give them natural moments where "2x for a short video" is an easy yes. Every rewarded ad here is **opt-in** and attached to something the player already wants:

| Placement | Format | What it does | Where in code |
|---|---|---|---|
| Cosmic Surge | Rewarded | x2 production for 5 min per video, stacks to 30 min | `GameController.watchSurgeAd` |
| Welcome back | Rewarded | x3 on offline earnings when returning after 2+ min away | `OfferKind.Welcome` |
| Comet | Rewarded | A comet crosses the sky every 1.5-3 min. Catch it, then x3 with a video | `OfferKind.Comet` |
| Big Bang | Rewarded | +50% Dark Matter on prestige | `OfferKind.BigBang` |
| Daily gift | Rewarded | x2 on a streak-scaled daily reward | `OfferKind.Daily` |
| Natural breaks | Interstitial | After a Big Bang or a x2 milestone only. Never in the first 3 min of a session, never within 4 min of another full-screen ad | `AdPolicy` |
| Bottom bar | Adaptive banner | Always visible | `AdSurface.Banner` |

Player-friendly details that protect retention (and your AdMob account): if no ad is available the player still gets the base reward and is told why; closing a video early keeps the offer open; interstitials are never shown mid-tap.

## Architecture

```
composeApp/src
  commonMain   <- ~95% of the app: engine, controller, UI, ad flow
    game/        Economy (all tuning), Engine (pure rules), GameController (loop, offers, ad placements), Save
    ads/         AdProvider (logic seam), AdSurface (banner/overlay UI seam), AdPolicy, FakeAdProvider
    ui/          Procedural universe renderer (Canvas), panels, dialogs, theme
  androidMain  <- MainActivity, AdMob adapter, SharedPreferences save
  iosMain      <- MainViewController + IosAdBridge interface, NSUserDefaults save
  desktopMain  <- window + fake ads, for `./gradlew :composeApp:run`
iosApp/        <- SwiftUI host + Swift AdMob bridge (project.yml for XcodeGen)
```

The shared code never talks to an ad SDK. It talks to `AdProvider` (show rewarded/interstitial) and `AdSurface` (draw banner). Android implements both with the AdMob SDK. iOS implements them in Swift (`AdMobBridge.swift`) and passes the bridge into Kotlin, so no Kotlin/Native cinterop is needed. Desktop and tests use `FakeAdProvider`.

All art is drawn procedurally with Compose `Canvas`: no image assets, no emoji fonts, so it looks identical on both platforms.

## Verification status (read this first)

This project was built in a sandbox that could not reach Google's Maven repository (`dl.google.com`), which hosts the `androidx.*` libraries that Compose Multiplatform and the Android Gradle Plugin depend on. So verification is split honestly:

| Part | Status |
|---|---|
| Game engine, economy, save codec, number formatting, ad policy, `GameController` (offers, ad placements, offline earnings, comets, interstitial gating) | **Compiled with Kotlin 2.5.0 and tested: 43 tests, 0 failures** (JDK 21). The test sources are byte-identical to the ones in `commonTest`. |
| Compose UI (`ui/`, `App.kt`, `FakeAdProvider`), desktop entry point | **Not compiled.** Written against the Compose Multiplatform 1.13 API and desk-reviewed line by line; expect at most small fixes on first build. |
| Android (`androidMain`, AdMob, manifest, Gradle Android config) | **Not built.** |
| iOS (`iosMain`, Swift AdMob bridge, `project.yml`) | **Not built** (needs a Mac). |

Suggested first run on your machine: `./gradlew :composeApp:desktopTest` (should be green), then `./gradlew :composeApp:run`, then Android, then iOS.

Things the real compiler/tests already caught while building this (and are fixed): a wrong `kotlinx.serialization` option name, a race where a game tick could overwrite the "away since" timestamp and silently drop the welcome-back video offer, and an economy that was far too slow (10K stardust took 11 minutes).

## Economy pacing (measured by a bot, `PacingTest`)

| | Active player (3 taps/s) | + surge videos | Lazy (1 tap/s) |
|---|---|---|---|
| 10K stardust | 3:02 | | |
| First Big Bang available (500K in a run) | 10:34 | 5:11 | 11:56 |
| 10M stardust, first run | 25:53 | | |
| 10M stardust, after 4 Dark Matter | 12:40 | | |

All tuning lives in `game/Economy.kt`; `PacingTest` fails if a change makes the early game too slow.

## Run it

Requirements: JDK 17+, Android Studio (or the Android SDK) for Android, Xcode 16+ on a Mac for iOS.

```bash
# Desktop (fastest loop, simulated ads with a countdown)
./gradlew :composeApp:run

# Shared logic tests
./gradlew :composeApp:desktopTest

# Android (device or emulator attached)
./gradlew :composeApp:installDebug

# iOS (on a Mac)
brew install xcodegen
(cd iosApp && xcodegen)      # generates iosApp.xcodeproj from project.yml
open iosApp/iosApp.xcodeproj # pick a simulator, Run
```

On iOS the Xcode build phase runs `./gradlew :composeApp:embedAndSignAppleFrameworkForXcode` to build the shared Kotlin framework.

## Before you ship (important)

1. **Replace the test ad IDs.** Both platforms use Google's public *test* IDs, which always fill and are safe. Replace them with your own in `AdMobProvider.kt`, `AndroidManifest.xml` (`APPLICATION_ID`), `AdMobBridge.swift` and `iosApp/project.yml` (`GADApplicationIdentifier`). Never click your own live ads.
2. **Consent.** For users in the EEA/UK you need a consent flow before loading ads. Add Google's User Messaging Platform (UMP) SDK and call it before `AdProvider.preload()`. On iOS the App Tracking Transparency prompt is already wired in `AdMobBridge.preload()`.
3. **Audience.** If the app targets children, you must configure child-directed treatment and use only compliant ad formats. This design assumes a general audience.
4. **iOS SKAdNetwork.** Paste Google's full SKAdNetwork identifier list into `project.yml`.
5. **Store listing.** Update the bundle/application id (`com.bigbang.idle`), app icon and privacy policy. The Play Console Data Safety form and the App Store privacy labels must declare advertising data use.
6. **Android Gradle Plugin.** The build uses the classic `androidTarget` setup with AGP 8.13, which Kotlin 2.5 flags as deprecated (a warning). When you upgrade to AGP 9, migrate to the `com.android.kotlin.multiplatform.library` plugin and a separate `androidApp` module.

## Ideas to grow revenue

- "Remove ads" in-app purchase (keep rewarded videos for those users: they are opt-in and the best earner).
- Remote-tunable economy and ad caps (Firebase Remote Config), then A/B test reward multipliers.
- Rewarded "revive" for a limited-time event, push-notification re-engagement when offline earnings cap out (8h).
- Mediation (AppLovin MAX / AdMob mediation) once there are a few thousand daily users, to raise eCPM.
- Leaderboards by Dark Matter, cosmetic universe themes as rewarded unlocks.
