# Big Bang Idle: the idea in detail

> One-line pitch: **start a universe with a single tap, grow it into galaxies, collapse it in a Big Bang, and do it all again, twice as fast.**

This document explains the idea, why it suits an ad-funded app, how every system works (with the exact numbers used in the code), and how the money is meant to be made.

---

## 1. Why this idea

The brief was: a mobile app, built once in Kotlin Multiplatform for Android and iOS, that earns from ads, with a "mind-blowing" hook.

Ad income is `players x sessions x ad impressions x price per impression`. So the best idea is one that:

| Need | How Big Bang Idle meets it |
|---|---|
| **Many short sessions per day** (every session is a chance to show an ad) | Idle games reward coming back: stardust accumulates while you are away, and there is always a "collect now" moment. |
| **Natural, willing ad moments** (rewarded video converts best and pays most) | "Watch a video for x2 / x3" is a trade players already understand in idle games. Nothing is forced. |
| **Broad audience, simple to learn** | One verb (tap), one number going up. No text-heavy tutorial, no language barrier beyond a few words. |
| **Looks impressive in a store screenshot** | The universe is drawn live and grows with your progress. It is the "mind-blowing" part (section 4). |
| **Cheap to build and run** | No server, no accounts, no art assets. Everything is procedural code, shared across Android and iOS. |
| **A reason to keep playing for weeks** | Prestige (the Big Bang) resets progress for a permanent bonus, which is the standard long-term retention loop in the genre. |

### Other ideas that were considered

These were weighed against the same checklist and not chosen as the first build. They are good follow-ups.

| Idea | Why not first |
|---|---|
| **Focus garden** (a timer that grows plants while you stay off your phone) | Great retention, but the best sessions are *away from the screen*, which means fewer ad impressions. Competes with established apps. |
| **Daily brain puzzles** (short logic/word games) | Needs a large content pipeline or a puzzle generator, and sessions are one-and-done per day. |
| **Sleep sounds / ambient mixer** | Strong utility, but ads interrupt the exact moment users want calm, and audio licensing adds cost. |
| **Drawing-guess party game** | Needs real-time multiplayer servers. Too heavy for a solo first release. |

---

## 2. The player's experience

### First 60 seconds
1. A glowing star pulses in a drifting starfield. The hint "TAP THE STAR" fades in and out.
2. Each tap bursts sparks and a floating `+1`. At 15 stardust you can buy your first **Cosmic Dust**, and grains start orbiting the core on their own.
3. Numbers climb fast. Within about 3 minutes an active player has 10,000 stardust and has bought stars and planets that now visibly orbit.

### First 15 minutes
- New generator types unlock one at a time (you always see the next two). Each purchase changes the scene: planets, then life rings, then city lights.
- A **comet** streaks across the sky (first at about 75 seconds, then every 1.5 to 3 minutes). Tap it in the 9 seconds it is visible to catch a stardust cache.
- Owning 25 of any generator **doubles its output** (also at 50, 100, 200, 300, 400), which creates frequent small "good news" moments.
- Around **10 minutes** (about 5 minutes with surge videos) the **Big Bang** tab lights up with a dot.

### Coming back later
- Leave the app and return after 2 or more minutes: **"Welcome back, creator"** shows what the universe made while you were away (50% of normal rate, capped at 8 hours). You can collect it, or watch a video for **x3**.
- Once per day a **Daily Gift** is ready. Consecutive days raise the bonus (+25% per day, up to +150%).

### The long loop
Trigger a **Big Bang**: the run resets, but you keep **Dark Matter**, which permanently boosts all production by +25% each. The next run is much faster, which is the "again, faster" feeling that keeps idle games alive for months.

---

## 3. Game systems (exact numbers from `game/Economy.kt`)

### Generators
Each generator costs more each time you buy one: `cost = base x 1.15^owned`.

| # | Generator | Base cost | Stardust/sec each |
|---|---|---:|---:|
| 1 | Cosmic Dust | 15 | 1 |
| 2 | Star | 100 | 5 |
| 3 | Planet | 1,100 | 40 |
| 4 | Living World | 12,000 | 235 |
| 5 | Civilization | 130,000 | 1,300 |
| 6 | Galaxy | 1,400,000 | 7,000 |
| 7 | Black Hole | 20,000,000 | 39,000 |
| 8 | Pocket Universe | 330,000,000 | 220,000 |

Buy 1, buy 10, or buy the maximum you can afford. **Milestones** at 25 / 50 / 100 / 200 / 300 / 400 owned each double that generator's output.

### Tapping
`tap value = (1 + Cosmic Spark level) x Dark Matter bonus + 3% of your per-second production`.
The 3% share keeps tapping useful late in the game. **Cosmic Spark** (the tap upgrade) costs `40 x 2.4^level`.

### Offline earnings
50% of normal production while away, up to 8 hours, only if away at least 2 minutes. Watching a video multiplies this **x3**.

### Prestige: the Big Bang
- Dark Matter gained = `floor( sqrt( stardust earned this run / 500,000 ) )`.
- Each Dark Matter gives **+25%** to all production, forever.
- You restart with 10 stardust. You keep Dark Matter, lifetime stats and your daily streak.
- Watching a video gives **+50% more** Dark Matter on that Big Bang.

### Measured pacing (a bot plays at 3 taps per second and always buys the best payback)

| Milestone | Active player | With surge videos |
|---|---:|---:|
| 10,000 stardust | 3:02 | |
| First Big Bang available (500K in a run) | 10:34 | 5:11 |
| 10M stardust, first run | 25:53 | |
| 10M stardust, after 4 Dark Matter | 12:40 | |

These are enforced by `PacingTest`: if a change to the economy makes the early game too slow, the test fails.

---

## 4. What makes it "mind-blowing"

The whole scene is **drawn live in code**, so it looks identical on Android and iOS and needs no image files.

- **Starfield and nebulae** with parallax drift and twinkling.
- **Dust belts** orbit the core. **Stars** appear as twinkling four-point sparkles around the screen.
- **Planets** travel on tilted elliptical orbits, passing behind and in front of the core. Living worlds get a green atmosphere ring. Civilizations add glowing city lights.
- **Spiral galaxies** (up to three) rotate in the background.
- **Black holes** replace the star core with a tilted, glowing accretion disc.
- **Pocket universes** send slow cosmic rings expanding across the whole sky.
- **Surge mode** turns the core cyan, adds pulsing rings, and speeds up all motion by 80%.
- Every tap creates a ripple, a spark burst and a floating number. The comet has a glowing tail and a tap-target ring.

The key idea: the screen is a **progress bar you can feel**. Players see their purchases, which makes them want the next one.

---

## 5. How it earns from ads

Every rewarded ad is **opt-in** and tied to something the player already wants. Nothing blocks play.

| Placement | Format | Trigger | What the player gets | Code |
|---|---|---|---|---|
| **Cosmic Surge** | Rewarded video | Always-visible "Boost x2" button, or the Boost tab | x2 production for 5 min per video, stacks to a 30 min cap (up to 6 videos) | `GameController.watchSurgeAd` |
| **Welcome back** | Rewarded video | Returning after 2+ min away | Offline earnings x3 | `OfferKind.Welcome` |
| **Comet** | Rewarded video | Tapping a comet | Comet reward x3 (base is about 5 min of production) | `OfferKind.Comet` |
| **Big Bang** | Rewarded video | Confirming a Big Bang | +50% Dark Matter | `OfferKind.BigBang` |
| **Daily Gift** | Rewarded video | Daily gift dialog | x2 | `OfferKind.Daily` |
| **Natural breaks** | Interstitial | After a Big Bang (taken without a video) or a x2 milestone purchase | Nothing: this is the only non-optional ad | `AdPolicy` |
| **Bottom bar** | Adaptive banner | Always visible | Nothing | `AdSurface.Banner` |

### Rules that protect players (and your AdMob account)
- **Interstitials are gated hard:** never in the first 3 minutes of a session, never within 4 minutes of any other full-screen ad, and never mid-tap. A rewarded video counts as a full-screen ad for this spacing.
- **No fill is never punished:** if no video is available, the player still receives the normal reward and a short message.
- **Closing a video early** keeps the offer open so the player can retry, with no reward for the unwatched video.
- The only ad visible from the very first launch is the small banner. No full-screen ad of any kind appears in the first 3 minutes of a session, and rewarded videos only ever play when the player taps a button for them.

### Why this mix
Rewarded video is the highest-paying and best-liked format, so the design points almost every ad moment at it. The banner is steady low-value income. The interstitial is deliberately rare because over-using it is what drives players to uninstall.

---

## 6. Revenue model (illustrative, not a forecast)

Daily ad revenue per daily active user (**ARPDAU**) is:

```
ARPDAU = ( rewarded views/day x rewarded eCPM
         + interstitials/day  x interstitial eCPM
         + banner impressions/day x banner eCPM ) / 1000
```

The prices below are **assumptions** typical of mixed-country traffic. Replace them with your own AdMob numbers once you have data, because eCPM varies a lot by country, season and ad network.

| Scenario | Rewarded | Interstitial | Banner | ARPDAU |
|---|---|---|---|---:|
| Conservative | 2/day at $6 | 1/day at $4 | 20/day at $0.30 | about $0.022 |
| Optimistic | 4/day at $15 | 2/day at $10 | 30/day at $1.00 | about $0.110 |

Example: **10,000 daily active users** would earn roughly **$220/day to $1,100/day** (about $6,600 to $33,000 per month) under those two scenarios.

### The honest caveats
- **Getting to 10,000 daily users is the hard part.** It needs installs (store optimization, paid or organic acquisition) *and* retention. Ad revenue does not appear without users.
- Idle games often earn more from **in-app purchases** (remove ads, starter packs) than from ads alone. Section 7 lists these as next steps.
- Player counts, retention and eCPM are what you will measure first. The model above is only a way to organize those numbers.

---

## 7. Roadmap to grow revenue and retention

**Next (small, high value)**
1. **Remove Ads** in-app purchase. Keep rewarded videos available to those users, since they are opt-in and the best earner.
2. **EU/UK consent** (Google UMP) and a child-directed setting if the audience requires it. Both are required to ship ads responsibly.
3. **Analytics + Remote Config** (for example Firebase): track D1/D7 retention, rewarded-view rate, and A/B test reward multipliers and interstitial spacing without a new release.

**Later**
4. **Notifications** when the offline cap (8 hours) is reached or the daily gift is ready.
5. **Ad mediation** (AdMob mediation or AppLovin MAX) once there are a few thousand daily users, to raise eCPM by letting networks compete.
6. **Events and cosmetics:** limited-time "meteor shower" events, universe themes unlocked by rewarded videos, leaderboards by Dark Matter.
7. **More content:** new generator tiers and a second prestige layer for long-term players.

---

## 8. What is built today

| Area | State |
|---|---|
| Game engine, economy, save/load, offline earnings, prestige, daily streak | Built. Compiled and covered by 43 passing tests. |
| Ad flow (offers, rewarded/interstitial/banner placements, gating, no-fill handling) | Built and tested against a scripted ad provider. |
| Procedural universe + UI (Compose Multiplatform) | Built, but **not yet compiled** in the build environment used. Expect small fixes on first build. |
| Android (AdMob, test ad IDs) and iOS (Swift AdMob bridge, test ad IDs) | Written, **not yet built**. |
| Consent flow, in-app purchases, analytics | **Not built.** See section 7. |

See `HOW_TO_RUN.md` to build and play it, and the main `README.md` for the architecture and the pre-release checklist.
