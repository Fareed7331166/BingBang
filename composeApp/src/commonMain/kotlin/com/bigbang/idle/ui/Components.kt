package com.bigbang.idle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GlowButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    sublabel: String? = null,
    withPlayIcon: Boolean = false,
    colors: List<Color> = listOf(Cosmic.Gold, Cosmic.GoldDeep),
    contentColor: Color = Color(0xFF1A1030),
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val bg = if (enabled) Brush.horizontalGradient(colors) else Brush.horizontalGradient(listOf(Cosmic.Disabled, Cosmic.Disabled))
    val fg = if (enabled) contentColor else Cosmic.Muted
    Row(
        modifier
            .clip(shape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (withPlayIcon) {
            PlayIcon(Modifier.size(14.dp), color = fg)
            Spacer(Modifier.width(8.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
            if (sublabel != null) Text(sublabel, color = fg.copy(alpha = 0.85f), fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Cosmic.Text,
    background: Color = Cosmic.PanelHi,
    border: Color = Cosmic.Outline,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun CosmicCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(12.dp),
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Cosmic.PanelHi.copy(alpha = 0.75f))
            .border(1.dp, Cosmic.Outline, RoundedCornerShape(16.dp))
            .padding(padding),
    ) { content() }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = Cosmic.Gold) {
    Box(modifier.height(8.dp).clip(RoundedCornerShape(50)).background(Cosmic.Disabled)) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(color, Cosmic.Magenta))),
        )
    }
}
