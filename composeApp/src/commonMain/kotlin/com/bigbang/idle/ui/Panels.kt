package com.bigbang.idle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigbang.idle.game.Economy
import com.bigbang.idle.game.Engine
import com.bigbang.idle.game.GameState
import com.bigbang.idle.game.formatClock
import com.bigbang.idle.game.formatNumber
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Tab(val label: String) { Build("Build"), Boost("Boost"), BigBang("Big Bang") }

enum class BuyMode(val label: String, val count: Int) { X1("x1", 1), X10("x10", 10), Max("MAX", -1) }

@Composable
fun TabBar(selected: Tab, onSelect: (Tab) -> Unit, boostBadge: Boolean, bigBangReady: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (tab in Tab.entries) {
            val sel = tab == selected
            Box(
                Modifier.weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) Cosmic.PanelHi else Color.Transparent)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tab.label,
                        color = if (sel) Cosmic.Gold else Cosmic.Muted,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp,
                    )
                    val dot = (tab == Tab.Boost && boostBadge) || (tab == Tab.BigBang && bigBangReady)
                    if (dot) {
                        Box(Modifier.padding(start = 6.dp).size(8.dp).clip(CircleShape).background(Cosmic.Good))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Build
// ---------------------------------------------------------------------------------------------------------

@Composable
fun BuildPanel(
    state: GameState,
    mode: BuyMode,
    onMode: (BuyMode) -> Unit,
    onBuy: (index: Int, count: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Buy", color = Cosmic.Muted, fontSize = 12.sp, modifier = Modifier.padding(end = 4.dp))
            for (bm in BuyMode.entries) {
                val sel = bm == mode
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (sel) Cosmic.Gold else Cosmic.PanelHi)
                        .clickable { onMode(bm) }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(bm.label, color = if (sel) Color(0xFF1A1030) else Cosmic.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        // Reveal progressively: everything owned, plus the next two unlockable tiers.
        val highest = state.owned.indexOfLast { it > 0 }
        val visible = min(Economy.generators.size, highest + 3)
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(Economy.generators.take(visible)) { i, def ->
                val owned = state.owned[i]
                val count = when (mode) {
                    BuyMode.Max -> max(1, Economy.maxAffordable(def, owned, state.stardust))
                    else -> mode.count
                }
                val cost = Economy.costOf(def, owned, count)
                val affordable = state.stardust >= cost
                val next = Economy.nextMilestone(owned)
                CosmicCard(padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(Cosmic.Void), contentAlignment = Alignment.Center) {
                            GeneratorIcon(def.kind, Modifier.size(34.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(def.name, color = Cosmic.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Spacer(Modifier.width(8.dp))
                                Text("x$owned", color = Cosmic.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Text(
                                "+${formatNumber(Engine.unitRate(state, i))}/s each" +
                                    (if (next != null) "  ·  x2 at $next" else ""),
                                color = Cosmic.Muted, fontSize = 11.sp,
                            )
                        }
                        GlowButton(
                            label = formatNumber(cost),
                            sublabel = "Buy ${if (count > 1) "x$count" else ""}".trim(),
                            enabled = affordable,
                            modifier = Modifier.width(104.dp),
                            onClick = { onBuy(i, count) },
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Boost
// ---------------------------------------------------------------------------------------------------------

@Composable
fun BoostPanel(
    state: GameState,
    now: Long,
    dailyAvailable: Boolean,
    busy: Boolean,
    onBuyTap: () -> Unit,
    onWatchSurge: () -> Unit,
    onDaily: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            // Cosmic Surge: the main rewarded-video placement.
            val remaining = Engine.surgeRemainingMs(state, now)
            CosmicCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Cosmic Surge", color = Cosmic.Cyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            if (remaining > 0) "Production x2 for ${formatClock(remaining)}" else "Double all production for 5 minutes",
                            color = Cosmic.Muted, fontSize = 12.sp,
                        )
                        if (remaining > 0) {
                            Spacer(Modifier.height(6.dp))
                            ProgressBar(remaining / Economy.SURGE_CAP_MS.toFloat(), Modifier.fillMaxWidth(), Cosmic.Cyan)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    GlowButton(
                        label = if (remaining > 0) "+5:00" else "x2",
                        sublabel = "Watch video",
                        withPlayIcon = true,
                        enabled = !busy,
                        colors = listOf(Cosmic.Cyan, Color(0xFF6C8CFF)),
                        modifier = Modifier.width(120.dp),
                        onClick = onWatchSurge,
                    )
                }
            }
        }
        item {
            val cost = Economy.tapUpgradeCost(state.tapLevel)
            CosmicCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Cosmic Spark  ·  Lv ${state.tapLevel}", color = Cosmic.Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Each tap gives +${formatNumber(Engine.tapValue(state, now))} stardust", color = Cosmic.Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    GlowButton(label = formatNumber(cost), sublabel = "Upgrade", enabled = state.stardust >= cost, modifier = Modifier.width(120.dp), onClick = onBuyTap)
                }
            }
        }
        item {
            CosmicCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Daily Gift", color = Cosmic.Good, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            if (dailyAvailable) "Your gift is ready. Streak bonus grows every day." else "Claimed. Come back tomorrow to keep your streak (${state.dailyStreak}).",
                            color = Cosmic.Muted, fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    GlowButton(label = "Claim", enabled = dailyAvailable && !busy, colors = listOf(Cosmic.Good, Color(0xFF3FD0A0)), modifier = Modifier.width(120.dp), onClick = onDaily)
                }
            }
        }
        item {
            CosmicCard {
                Column {
                    Text("Your cosmos", color = Cosmic.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    StatLine("Stardust created (all time)", formatNumber(state.totalEarned))
                    StatLine("Taps", formatNumber(state.taps.toDouble()))
                    StatLine("Big Bangs", state.bigBangs.toString())
                    StatLine("Videos watched", state.adsWatched.toString())
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Cosmic.Muted, fontSize = 12.sp)
        Text(value, color = Cosmic.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------------------------------------------------------------------------------------------------
// Big Bang (prestige)
// ---------------------------------------------------------------------------------------------------------

@Composable
fun BigBangPanel(state: GameState, onBigBang: () -> Unit, modifier: Modifier = Modifier) {
    val gain = Engine.bigBangGain(state)
    val progress = (state.runEarned / Economy.PRESTIGE_DIVISOR).toFloat()
    LazyColumn(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            CosmicCard {
                Column {
                    Text("Dark Matter", color = Cosmic.Magenta, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "${formatNumber(state.darkMatter.toDouble())} owned  ·  all production x${formatNumber(Engine.darkMatterMultiplier(state))}",
                        color = Cosmic.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        "Collapse the universe into a new Big Bang. You lose stardust and every generator, but keep Dark Matter, which permanently boosts everything by 10% each.",
                        color = Cosmic.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        item {
            CosmicCard {
                Column {
                    if (gain > 0) {
                        Text("Ready: +${formatNumber(gain.toDouble())} Dark Matter", color = Cosmic.Good, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Production would become x${formatNumber(1.0 + Economy.DARK_MATTER_BONUS * (state.darkMatter + gain))}", color = Cosmic.Muted, fontSize = 12.sp)
                    } else {
                        Text("Not yet", color = Cosmic.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "Create ${formatNumber(Economy.PRESTIGE_DIVISOR)} stardust in one run (${(min(progress, 1f) * 100).roundToInt()}%)",
                            color = Cosmic.Muted, fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        ProgressBar(progress, Modifier.fillMaxWidth(), Cosmic.Magenta)
                    }
                    Spacer(Modifier.height(10.dp))
                    GlowButton(
                        label = "BIG BANG",
                        enabled = gain > 0,
                        colors = listOf(Cosmic.Magenta, Color(0xFF7A5CFF)),
                        contentColor = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onBigBang,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}
