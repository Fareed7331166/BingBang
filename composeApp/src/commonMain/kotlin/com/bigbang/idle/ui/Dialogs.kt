package com.bigbang.idle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigbang.idle.game.Economy
import com.bigbang.idle.game.Offer
import com.bigbang.idle.game.OfferKind
import com.bigbang.idle.game.formatAway
import com.bigbang.idle.game.formatNumber

private class OfferCopy(
    val title: String,
    val body: String,
    val amountLabel: String,
    val plainButton: String,
    val adButton: String,
    val accent: Color,
)

/** Full-screen scrim that also swallows touches so nothing underneath reacts. */
@Composable
fun Modal(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun OfferDialog(
    offer: Offer,
    busy: Boolean,
    onClaim: () -> Unit,
    onClaimWithAd: () -> Unit,
    onCancel: () -> Unit,
) {
    val copy = when (offer.kind) {
        OfferKind.Welcome -> OfferCopy(
            title = "Welcome back, creator",
            body = "While you were away for ${formatAway(offer.extra)}, your universe kept creating:",
            amountLabel = "+${formatNumber(offer.baseAmount)}",
            plainButton = "Collect",
            adButton = "Collect x${formatNumber(Economy.OFFLINE_AD_MULTIPLIER)}",
            accent = Cosmic.Gold,
        )
        OfferKind.Comet -> OfferCopy(
            title = "Comet captured!",
            body = "It was carrying a cache of stardust:",
            amountLabel = "+${formatNumber(offer.baseAmount)}",
            plainButton = "Collect",
            adButton = "Collect x${formatNumber(Economy.COMET_AD_MULTIPLIER)}",
            accent = Cosmic.Cyan,
        )
        OfferKind.Daily -> OfferCopy(
            title = "Daily gift  ·  Day ${offer.extra}",
            body = "A present from the cosmos. Come back every day to grow the bonus:",
            amountLabel = "+${formatNumber(offer.baseAmount)}",
            plainButton = "Collect",
            adButton = "Collect x${formatNumber(Economy.DAILY_AD_MULTIPLIER)}",
            accent = Cosmic.Good,
        )
        OfferKind.BigBang -> OfferCopy(
            title = "Trigger the Big Bang?",
            body = "Your universe collapses and is reborn stronger. You will gain:",
            amountLabel = "+${formatNumber(offer.baseAmount)} Dark Matter",
            plainButton = "Big Bang",
            adButton = "Big Bang  +50%",
            accent = Cosmic.Magenta,
        )
    }
    val accent = copy.accent

    Modal {
        Column(
            Modifier
                .widthIn(max = 360.dp)
                .padding(24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Cosmic.PanelHi, Cosmic.Panel)))
                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(copy.title, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(copy.body, color = Cosmic.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Text(copy.amountLabel, color = Cosmic.Text, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            GlowButton(
                label = copy.adButton,
                sublabel = "Watch a short video",
                withPlayIcon = true,
                enabled = !busy,
                colors = listOf(accent, Cosmic.GoldDeep.takeIf { accent == Cosmic.Gold } ?: accent.copy(alpha = 0.75f)),
                contentColor = if (offer.kind == OfferKind.BigBang) Color.White else Color(0xFF1A1030),
                modifier = Modifier.fillMaxWidth(),
                onClick = onClaimWithAd,
            )
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !busy, onClick = onClaim).padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (offer.kind == OfferKind.BigBang) "${copy.plainButton} (no bonus)" else "${copy.plainButton} x1",
                    color = if (busy) Cosmic.Disabled else Cosmic.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                )
            }
            if (offer.cancellable) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !busy, onClick = onCancel).padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Not yet", color = Cosmic.Muted, fontSize = 13.sp) }
            }
        }
    }
}
