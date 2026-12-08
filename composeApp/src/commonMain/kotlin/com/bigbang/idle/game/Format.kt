package com.bigbang.idle.game

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

private val SUFFIXES = arrayOf("", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc")

/** "1.23M", "45.6K", "789". Locale-independent and allocation-light (no String.format in common code). */
fun formatNumber(value: Double): String {
    if (value.isNaN()) return "0"
    if (value.isInfinite()) return "∞"
    val v = abs(value)
    val sign = if (value < 0) "-" else ""
    if (v < 1000.0) {
        return sign + if (v < 10.0) fixed(v, 2) else if (v < 100.0) fixed(v, 1) else v.toLong().toString()
    }
    var tier = 0
    var scaled = v
    while (scaled >= 1000.0 && tier < SUFFIXES.size - 1) {
        scaled /= 1000.0
        tier++
    }
    // Rounding 999.996 -> "1000.00K" would look wrong; roll into the next tier instead.
    if (scaled.roundTo(2) >= 1000.0 && tier < SUFFIXES.size - 1) {
        scaled /= 1000.0
        tier++
    }
    if (scaled >= 1000.0) {
        // Beyond the suffix table: scientific notation.
        var exp = 0
        var m = v
        while (m >= 10.0) { m /= 10.0; exp++ }
        return "$sign${fixed(m, 2)}e$exp"
    }
    val digits = if (scaled < 10.0) 2 else if (scaled < 100.0) 1 else 0
    return sign + fixed(scaled, digits) + SUFFIXES[tier]
}

/** "m:ss" for short durations, "h:mm:ss" for long ones. */
fun formatClock(totalMs: Long): String {
    val total = (totalMs.coerceAtLeast(0) + 999) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    val ss = s.toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$ss" else "$m:$ss"
}

/** "3h 12m", "45m", "20s" - for "you were away for ...". */
fun formatAway(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        else -> "${seconds}s"
    }
}

private fun Double.roundTo(decimals: Int): Double {
    val f = 10.0.pow(decimals)
    return (this * f).roundToLong() / f
}

private fun fixed(x: Double, decimals: Int): String {
    if (decimals == 0) return x.roundToLong().toString()
    val f = 10.0.pow(decimals).toLong()
    val r = (x * f).roundToLong()
    val whole = r / f
    val frac = (r % f).toString().padStart(decimals, '0')
    // Trim trailing zeros: 1.50 -> 1.5, 2.00 -> 2
    val trimmed = frac.trimEnd('0')
    return if (trimmed.isEmpty()) whole.toString() else "$whole.$trimmed"
}
