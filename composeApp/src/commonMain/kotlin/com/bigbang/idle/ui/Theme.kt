package com.bigbang.idle.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

object Cosmic {
    val Void = Color(0xFF05030F)
    val Deep = Color(0xFF0B0820)
    val Panel = Color(0xFF130F2E)
    val PanelHi = Color(0xFF1D1745)
    val Outline = Color(0xFF2E2766)
    val Gold = Color(0xFFFFD27A)
    val GoldDeep = Color(0xFFFF9F43)
    val Cyan = Color(0xFF6EE7F9)
    val Magenta = Color(0xFFD16BFF)
    val Text = Color(0xFFEDE9FF)
    val Muted = Color(0xFF9A93C7)
    val Good = Color(0xFF7CF5B0)
    val Disabled = Color(0xFF2A2552)
}

val CosmicColorScheme = darkColorScheme(
    primary = Cosmic.Gold,
    onPrimary = Color(0xFF1A1030),
    secondary = Cosmic.Cyan,
    background = Cosmic.Void,
    onBackground = Cosmic.Text,
    surface = Cosmic.Panel,
    onSurface = Cosmic.Text,
)
