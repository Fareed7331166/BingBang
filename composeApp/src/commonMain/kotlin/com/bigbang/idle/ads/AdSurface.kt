package com.bigbang.idle.ads

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The on-screen part of ads, kept separate from [AdProvider] so the game logic stays free of UI code
 * (and can be unit-tested without Compose). Real providers usually implement both interfaces.
 */
interface AdSurface {
    @Composable
    fun Banner(modifier: Modifier)

    /** Hook for providers that draw their own full-screen UI (the fake provider does). */
    @Composable
    fun Overlay() {}
}
