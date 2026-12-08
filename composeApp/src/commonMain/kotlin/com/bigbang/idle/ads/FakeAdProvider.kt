package com.bigbang.idle.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigbang.idle.ui.Cosmic
import kotlinx.coroutines.delay

/**
 * A stand-in ad network that draws a fake "ad" with a countdown. Used on desktop and in tests so the
 * whole reward flow can be exercised without a device or an AdMob account.
 */
class FakeAdProvider(
    private val rewardedSeconds: Int = 3,
    private val interstitialSeconds: Int = 2,
) : AdProvider, AdSurface {

    private class Showing(val title: String, val seconds: Int, val rewarded: Boolean, val finish: (AdResult) -> Unit)

    private var showing by mutableStateOf<Showing?>(null)

    /** Flip to false to test the "no ad available" path. */
    var rewardedAvailable: Boolean = true

    override fun showRewarded(placement: String, onFinished: (AdResult) -> Unit) {
        if (!rewardedAvailable || showing != null) {
            onFinished(AdResult.Unavailable)
            return
        }
        showing = Showing("Rewarded video", rewardedSeconds, true, onFinished)
    }

    override fun showInterstitial(onClosed: () -> Unit) {
        if (showing != null) {
            onClosed()
            return
        }
        showing = Showing("Interstitial", interstitialSeconds, false) { onClosed() }
    }

    @Composable
    override fun Banner(modifier: Modifier) {
        Box(
            modifier.height(50.dp).background(Color(0xFF1B1B1F)),
            contentAlignment = Alignment.Center,
        ) {
            Text("Test banner ad  ·  320 x 50", color = Color(0xFF8E8E99), fontSize = 12.sp)
        }
    }

    @Composable
    override fun Overlay() {
        val current = showing ?: return
        var remaining by remember(current) { mutableStateOf(current.seconds) }
        LaunchedEffect(current) {
            while (remaining > 0) {
                delay(1000)
                remaining--
            }
        }
        Box(
            Modifier.fillMaxSize().background(Color(0xFF0A0A0A)).pointerInput(Unit) { detectTapGestures { } },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("TEST AD", color = Color(0xFF8E8E99), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(current.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp))
                Text(
                    if (remaining > 0) "Reward in ${remaining}s" else "Done!",
                    color = Cosmic.Gold, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                )
                Box(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF2A2A33))
                        .pointerInput(remaining) {
                            detectTapGestures {
                                val result = when {
                                    !current.rewarded -> AdResult.Dismissed
                                    remaining <= 0 -> AdResult.Rewarded
                                    else -> AdResult.Dismissed
                                }
                                showing = null
                                current.finish(result)
                            }
                        }
                        .padding(horizontal = 28.dp, vertical = 12.dp),
                ) {
                    Text(if (remaining > 0 && current.rewarded) "Skip (no reward)" else "Close", color = Color.White)
                }
            }
        }
    }
}
