package com.bigbang.idle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigbang.idle.ads.AdSurface
import com.bigbang.idle.game.Engine
import com.bigbang.idle.game.GameController
import com.bigbang.idle.game.GameState
import com.bigbang.idle.game.formatClock
import com.bigbang.idle.game.formatNumber
import com.bigbang.idle.ui.BigBangPanel
import com.bigbang.idle.ui.BoostPanel
import com.bigbang.idle.ui.BuildPanel
import com.bigbang.idle.ui.BuyMode
import com.bigbang.idle.ui.Cosmic
import com.bigbang.idle.ui.CosmicColorScheme
import com.bigbang.idle.ui.GlowButton
import com.bigbang.idle.ui.OfferDialog
import com.bigbang.idle.ui.Pill
import com.bigbang.idle.ui.SparkleIcon
import com.bigbang.idle.ui.Tab
import com.bigbang.idle.ui.TabBar
import com.bigbang.idle.ui.UniverseView

@Composable
fun App(platform: PlatformServices, adSurface: AdSurface) {
    MaterialTheme(colorScheme = CosmicColorScheme) {
        val scope = rememberCoroutineScope()
        val controller = remember(platform) { GameController(platform, scope) }
        GameScreen(controller, adSurface)
    }
}

@Composable
private fun GameScreen(controller: GameController, adSurface: AdSurface) {
    val state by controller.state.collectAsState()
    val offer by controller.offer.collectAsState()
    val busy by controller.busy.collectAsState()
    val comet by controller.comet.collectAsState()
    val toast by controller.toast.collectAsState()
    var tab by remember { mutableStateOf(Tab.Build) }
    var mode by remember { mutableStateOf(BuyMode.X1) }

    val now = controller.now()
    val surge = Engine.surgeActive(state, now)
    val surgeLeft = Engine.surgeRemainingMs(state, now)
    val rate = Engine.rate(state, now)

    Box(Modifier.fillMaxSize().background(Cosmic.Void)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Header(state, rate, surge, surgeLeft)

            Box(Modifier.weight(0.92f).fillMaxWidth()) {
                UniverseView(
                    owned = state.owned,
                    taps = state.taps,
                    surge = surge,
                    comet = comet,
                    nowMs = controller::now,
                    onTap = controller::tap,
                    onCometTap = controller::onCometTapped,
                    modifier = Modifier.fillMaxSize(),
                )
                GlowButton(
                    label = if (surge) "x2  ${formatClock(surgeLeft)}" else "Boost x2",
                    sublabel = if (surge) "Tap to extend" else "Watch video",
                    withPlayIcon = true,
                    enabled = !busy,
                    colors = listOf(Cosmic.Cyan, Color(0xFF6C8CFF)),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    onClick = controller::watchSurgeAd,
                )
            }

            Column(
                Modifier.weight(1.08f).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(Cosmic.Panel)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                TabBar(
                    selected = tab,
                    onSelect = { tab = it },
                    boostBadge = controller.dailyAvailable(),
                    bigBangReady = Engine.bigBangGain(state) > 0,
                )
                Spacer(Modifier.size(6.dp))
                when (tab) {
                    Tab.Build -> BuildPanel(
                        state, mode, onMode = { mode = it },
                        onBuy = controller::buy,
                        modifier = Modifier.weight(1f),
                    )
                    Tab.Boost -> BoostPanel(
                        state, now,
                        dailyAvailable = controller.dailyAvailable(),
                        busy = busy,
                        onBuyTap = controller::buyTapUpgrade,
                        onWatchSurge = controller::watchSurgeAd,
                        onDaily = controller::claimDailyGift,
                        modifier = Modifier.weight(1f),
                    )
                    Tab.BigBang -> BigBangPanel(state, onBigBang = controller::requestBigBang, modifier = Modifier.weight(1f))
                }
            }

            adSurface.Banner(Modifier.fillMaxWidth())
        }

        toast?.let { t ->
            Box(
                Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 96.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Cosmic.PanelHi)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(t.text, color = Cosmic.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        offer?.let { o ->
            OfferDialog(
                offer = o,
                busy = busy,
                onClaim = { controller.resolveOffer(withAd = false) },
                onClaimWithAd = { controller.resolveOffer(withAd = true) },
                onCancel = controller::cancelOffer,
            )
        }

        adSurface.Overlay()
    }
}

@Composable
private fun Header(state: GameState, rate: Double, surge: Boolean, surgeLeft: Long) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SparkleIcon(Modifier.size(30.dp))
                Spacer(Modifier.width(6.dp))
                Text(formatNumber(state.stardust), color = Cosmic.Text, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(
                "+${formatNumber(rate)} / sec",
                color = if (surge) Cosmic.Cyan else Cosmic.Muted,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (state.darkMatter > 0) {
                Pill("Dark Matter ${formatNumber(state.darkMatter.toDouble())}", color = Cosmic.Magenta, border = Cosmic.Magenta.copy(alpha = 0.5f))
            }
            if (surge) {
                Spacer(Modifier.size(4.dp))
                Pill("Surge x2  ${formatClock(surgeLeft)}", color = Cosmic.Cyan, border = Cosmic.Cyan.copy(alpha = 0.5f))
            }
        }
    }
}
