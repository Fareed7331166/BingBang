# How to run Big Bang Idle

Step-by-step instructions to build, run and test the app on **desktop**, **Android** and **iOS**.

> **Verification status:** the game logic and its 43 tests were compiled and run for real. The Compose UI, the Android build and the iOS build could **not** be built in the environment where this project was written (no access to Google's Maven repository). The steps below are the standard Kotlin Multiplatform workflow, but the first build on your machine may need small fixes. Do the steps in order: **tests, then desktop, then Android, then iOS**. Each step proves the one before it.

---

## 1. What you need

| Tool | Needed for | Version |
|---|---|---|
| **JDK** | everything | 17 or newer (tested with 21) |
| **Internet** | first build downloads Gradle and libraries | |
| **Android Studio** | Android | A recent stable release that supports Android Gradle Plugin 8.13 |
| **Android SDK** | Android | Platform **36** (Android Studio offers to install it) |
| **Xcode** | iOS | 16 or newer (a Mac is required) |
| **XcodeGen** | iOS (easiest route) | `brew install xcodegen` |

You do **not** need to install Gradle. The project includes the Gradle wrapper (`./gradlew`, Gradle 8.14.3).

Check your Java:

```bash
java -version      # should print 17 or higher
```

---

## 2. Open the project

```bash
cd BigBangIdle
```

All commands below run from this folder. On Windows use `gradlew.bat` instead of `./gradlew`.

The first Gradle run downloads Gradle itself and all libraries, which can take a few minutes. Later runs are fast.

---

## 3. Run the tests first (about 1 minute)

```bash
./gradlew :composeApp:desktopTest
```

Expected: `BUILD SUCCESSFUL`. The suite has 43 tests covering the economy, save/load, offline earnings, every ad flow, and game pacing.

To see the pacing numbers the bot measures, run with output shown:

```bash
./gradlew :composeApp:desktopTest --info | grep PACING
```

If this step fails to *compile*, fix that before going further: it means a version or setup problem that would affect every platform.

---

## 4. Run on desktop (fastest way to see the game)

```bash
./gradlew :composeApp:run
```

A 420 x 860 window opens (phone-shaped). Ads are **simulated**:

| What you see | What it stands for |
|---|---|
| Grey bar at the bottom: "Test banner ad" | The banner ad |
| Black screen with a 3 second countdown: "Rewarded video" | A rewarded video. Wait for "Done!" and press **Close** to get the reward. Press **Skip** early to test the "no reward" path. |
| Black screen with a 2 second countdown: "Interstitial" | An interstitial ad |

### Things to try
1. Click the star. Watch the sparks and floating numbers. Buy **Cosmic Dust** at 15 stardust.
2. Open the **Boost** tab and press **Watch video** on Cosmic Surge. Complete the fake video: production doubles and a timer appears.
3. Keep playing for about 75 seconds with 200+ stardust earned: a **comet** crosses the sky. Click it to open the comet reward dialog.
4. Open the **Big Bang** tab. It unlocks after about 10 minutes of play (see section 7 to skip ahead).

### Where the desktop save is stored
`~/.bigbangidle/save.json` (on Windows: `C:\Users\<you>\.bigbangidle\save.json`). Delete this file to start over.

---

## 5. Run on Android

### Option A: Android Studio (recommended)
1. **File > Open**, choose the `BigBangIdle` folder, and wait for the Gradle sync to finish.
2. If asked, install **Android SDK Platform 36**. Android Studio writes `local.properties` for you.
3. Create an emulator (**Device Manager > Create Device**, any recent phone, API 26 or higher) or plug in a phone with **USB debugging** enabled.
4. In the run-configuration drop-down choose **composeApp** and press **Run**.

### Option B: command line
Set your SDK location once (skip if Android Studio already created `local.properties`):

```bash
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties    # macOS; Linux is usually ~/Android/Sdk
```

Start an emulator or connect a phone, then:

```bash
./gradlew :composeApp:installDebug
```

and open **Big Bang Idle** from the launcher. To check that a device is detected: `adb devices`.

### What to expect on Android
- The ads are **Google test ads**: the banner and videos are clearly labelled "Test Ad". They always fill, so it is safe to click them.
- The first ads can take a few seconds to load. If you tap **Watch video** too early you get "No video available right now" and still receive the normal reward. That is the designed no-fill behaviour.
- **Welcome back:** press Home, wait **2 minutes** or more, and reopen the app to see the offline earnings dialog.

---

## 6. Run on iOS (needs a Mac)

### Option A: generate the Xcode project with XcodeGen (recommended)
```bash
brew install xcodegen
cd iosApp
xcodegen                      # creates iosApp.xcodeproj from project.yml
open iosApp.xcodeproj
```
In Xcode:
1. Select the **iosApp** target, open **Signing & Capabilities**, and choose your **Team** (needed for a real device; simulators work without one).
2. Choose an iPhone simulator and press **Run**.
3. The first build runs `./gradlew :composeApp:embedAndSignAppleFrameworkForXcode` automatically to compile the shared Kotlin code, then fetches the Google Mobile Ads package through Swift Package Manager. Allow several minutes the first time.

### Option B: create the iOS app yourself
If you prefer the Kotlin Multiplatform wizard or a hand-made Xcode project:
1. Create an iOS App project and add the Swift Package `https://github.com/googleads/swift-package-manager-google-mobile-ads` (version 12 or newer).
2. Copy the three files from `iosApp/iosApp/` (`iOSApp.swift`, `ContentView.swift`, `AdMobBridge.swift`) into it.
3. Add a build phase that runs `cd "$SRCROOT/.." && ./gradlew :composeApp:embedAndSignAppleFrameworkForXcode` and set **User Script Sandboxing** to **No**.
4. Add `-framework ComposeApp` to **Other Linker Flags** and the framework path `$(SRCROOT)/../composeApp/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)` to **Framework Search Paths**.
5. In `Info.plist` add `GADApplicationIdentifier` (use `ca-app-pub-3940256099942544~1458002511` for testing), `NSUserTrackingUsageDescription`, and Google's `SKAdNetworkItems`.

### What to expect on iOS
- An **App Tracking Transparency** prompt appears at first launch. Either answer works; ads load either way.
- Ads are Google **test ads**, same as Android.

---

## 7. Testing tips (skip the waiting)

These work on **desktop**. Edit the save file while the app is **closed**, because the running app rewrites it every 5 seconds. You need [`jq`](https://jqlang.github.io/jq/) installed.

Set a variable for the save file once (use the same terminal for the commands below):
```bash
SAVE=~/.bigbangidle/save.json
```

**Reset everything**
```bash
rm "$SAVE"
```

**Test "Welcome back" (pretend you were away for 1 hour)**
```bash
jq --argjson t "$(( $(date +%s) * 1000 - 3600000 ))" '.lastSeenAt = $t' "$SAVE" > "$SAVE.tmp" && mv "$SAVE.tmp" "$SAVE"
```
Then start the app (`./gradlew :composeApp:run` from the project folder). You need some production first (own a few Cosmic Dust or Stars) or there is nothing to earn while away.

**Unlock the Big Bang right away**
```bash
jq '.runEarned = 5000000 | .stardust = 5000000' "$SAVE" > "$SAVE.tmp" && mv "$SAVE.tmp" "$SAVE"
```

**Make the Daily Gift available again**
```bash
jq '.lastDailyDay = -1' "$SAVE" > "$SAVE.tmp" && mv "$SAVE.tmp" "$SAVE"
```
(The daily gift is only offered automatically at app start/resume once you have earned more than 500 stardust.)

**Test the "no video available" path** (desktop): in `composeApp/src/desktopMain/kotlin/com/bigbang/idle/main.kt` create the provider as `FakeAdProvider().apply { rewardedAvailable = false }`. Every video button then reports "No video available right now" and still pays the base reward.

On Android and iOS the save lives in app storage (SharedPreferences / UserDefaults). To reset, clear the app data (Android) or delete and reinstall the app (iOS).

---

## 8. Use your own ads (before publishing)

The project ships with Google's public **test** ad IDs. They are safe for development and must be replaced for release:

| Where | What to change |
|---|---|
| `composeApp/src/androidMain/AndroidManifest.xml` | `com.google.android.gms.ads.APPLICATION_ID` |
| `composeApp/src/androidMain/kotlin/com/bigbang/idle/AdMobProvider.kt` | the three ad-unit IDs in `AdUnits` |
| `iosApp/iosApp/AdMobBridge.swift` | the three ad-unit IDs in `Unit` |
| `iosApp/project.yml` | `GADApplicationIdentifier` |

Create the app and three ad units (adaptive banner, interstitial, rewarded) per platform in the AdMob console. **Never click your own live ads.** See the **"Before you ship"** checklist in `README.md` for consent (EU/UK), child-directed apps, SKAdNetwork and store listing requirements.

---

## 9. Release builds

**Android** (Play Store bundle): create a signing key and signing config, then
```bash
./gradlew :composeApp:bundleRelease
```
The `.aab` is in `composeApp/build/outputs/bundle/release/`.

**iOS:** in Xcode choose **Any iOS Device** and **Product > Archive**, then distribute through App Store Connect.

**Desktop** (optional): `./gradlew :composeApp:packageDistributionForCurrentOS` creates an installer for the OS you are on.

Before any release, change the application id from `com.bigbang.idle` to your own (in `composeApp/build.gradle.kts`, the manifest namespace, and `iosApp/project.yml`).

---

## 10. Troubleshooting

| Problem | What to do |
|---|---|
| `Unsupported class file major version` or Gradle can't start | Your JDK is too old. Install JDK 17 or newer and make sure `java -version` shows it. |
| `Could not find androidx...` or Gradle can't download libraries | Gradle needs **Google's Maven** (`dl.google.com`) and Maven Central. Check your network, VPN or proxy. |
| `SDK location not found` | Create `local.properties` with `sdk.dir=/path/to/Android/Sdk`, or open the project once in Android Studio. |
| Android: Kotlin warning about `androidTarget` being deprecated | Expected with Kotlin 2.5. It is a warning only. See the AGP 9 note in `README.md`. |
| Unresolved reference or type error in `ui/` files on first build | The UI was written without being able to compile it. Fix the reported line (usually an import or a renamed Compose API) and rebuild. Please check that the tests in step 3 still pass. |
| Ads show nothing on Android/iOS | Wait several seconds for loading; check you have internet; the test ads need no account. On iOS make sure `GADApplicationIdentifier` is set. |
| iOS: `Framework 'ComposeApp' not found` | The Kotlin framework wasn't built. Run `./gradlew :composeApp:embedAndSignAppleFrameworkForXcode` from Xcode's build phase, and confirm **User Script Sandboxing** is **No**. |
| iOS: `No such module 'GoogleMobileAds'` | The Swift package didn't resolve. In Xcode use **File > Packages > Resolve Package Versions**. |
| iOS: Swift error that `MobileAds`, `BannerView` etc. don't exist | You have Google Mobile Ads **v11 or older** (classes prefixed `GAD`). Use version 12 or newer, which `project.yml` requests. |
| "Welcome back" never appears | You must be away 2+ minutes **and** own at least one generator. On desktop, close the app (offline time counts from its last autosave) and reopen. |
| Desktop window shows no universe | The window is too small. Enlarge it. |
| Changes to the economy don't seem to apply | You are loading an old save. Delete the save file (section 7). |
| Gradle was rate-limited (HTTP 429) when downloading | Wait a minute and run the command again. Gradle keeps what it already downloaded. |

---

## 11. Project map

```
composeApp/src/commonMain/   shared game, UI and ad flow (about 95% of the app)
composeApp/src/androidMain/  Android entry point + AdMob
composeApp/src/iosMain/      iOS entry point + bridge interface
composeApp/src/desktopMain/  desktop window + simulated ads
iosApp/                      SwiftUI host + Swift AdMob bridge
docs/APP_IDEA.md             the idea in detail
```
Game tuning lives in `composeApp/src/commonMain/kotlin/com/bigbang/idle/game/Economy.kt`.
