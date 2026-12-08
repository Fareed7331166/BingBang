package com.bigbang.idle

import com.bigbang.idle.ads.AdPolicy
import com.bigbang.idle.game.formatAway
import com.bigbang.idle.game.formatClock
import com.bigbang.idle.game.formatNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FormatAndPolicyTest {
    @Test fun smallNumbers() {
        assertEquals("0", formatNumber(0.0))
        assertEquals("1.5", formatNumber(1.5))
        assertEquals("2", formatNumber(2.0))
        assertEquals("12.3", formatNumber(12.34))
        assertEquals("789", formatNumber(789.4))
    }

    @Test fun suffixes() {
        assertEquals("1K", formatNumber(1000.0))
        assertEquals("1.5K", formatNumber(1500.0))
        assertEquals("45.6K", formatNumber(45_600.0))
        assertEquals("123K", formatNumber(123_456.0))
        assertEquals("1.23M", formatNumber(1_234_567.0))
        assertEquals("4.5B", formatNumber(4.5e9))
        assertEquals("7.89T", formatNumber(7.89e12))
    }

    @Test fun roundingNeverShowsThousandOfATier() {
        assertEquals("1M", formatNumber(999_999.9))
        assertEquals("1K", formatNumber(999.97 * 1.0 + 0.03))
    }

    @Test fun hugeAndOddValues() {
        assertTrue(formatNumber(3.2e60).contains("e"))
        assertEquals("∞", formatNumber(Double.POSITIVE_INFINITY))
        assertEquals("0", formatNumber(Double.NaN))
        assertEquals("-1.5K", formatNumber(-1500.0))
    }

    @Test fun clockAndAway() {
        assertEquals("5:00", formatClock(5 * 60_000L))
        assertEquals("0:01", formatClock(1))
        assertEquals("1:01:05", formatClock((3600 + 65) * 1000L))
        assertEquals("3h 12m", formatAway(3 * 3600 + 12 * 60L))
        assertEquals("45m", formatAway(45 * 60L))
        assertEquals("20s", formatAway(20))
    }

    @Test fun interstitialNeverInGracePeriodOrTooSoonAfterAnotherAd() {
        val start = 1_000_000L
        assertFalse(AdPolicy.canShowInterstitial(start + 60_000, 0, start), "grace period")
        assertTrue(AdPolicy.canShowInterstitial(start + AdPolicy.GRACE_MS, 0, start))
        val shown = start + 10 * 60_000L
        assertFalse(AdPolicy.canShowInterstitial(shown + 60_000, shown, start), "too soon after previous full-screen ad")
        assertTrue(AdPolicy.canShowInterstitial(shown + AdPolicy.MIN_GAP_MS, shown, start))
    }
}
