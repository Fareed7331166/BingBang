package com.bigbang.idle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigbang.idle.game.Comet
import com.bigbang.idle.game.GeneratorKind
import com.bigbang.idle.game.formatNumber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private const val TWO_PI = (2 * PI).toFloat()

private class Ripple(val x: Float, val y: Float, var age: Float = 0f)
private class Spark(var x: Float, var y: Float, val vx: Float, val vy: Float, var life: Float, val maxLife: Float, val color: Color, val size: Float)
private class Floater(val x: Float, var y: Float, val text: String, val rise: Float, var age: Float = 0f)

/** Mutable scene state that lives outside Compose state: it is stepped once per frame. */
private class UniverseSim {
    val ripples = ArrayList<Ripple>()
    val sparks = ArrayList<Spark>()
    val floaters = ArrayList<Floater>()
    var t = 0f

    fun step(dt: Float, speed: Float) {
        t += dt * speed
        for (r in ripples) r.age += dt
        ripples.removeAll { it.age > 0.9f }
        for (s in sparks) {
            s.life -= dt
            s.x += s.vx * dt
            s.y += s.vy * dt
        }
        sparks.removeAll { it.life <= 0f }
        for (f in floaters) {
            f.age += dt
            f.y -= f.rise * dt
        }
        floaters.removeAll { it.age > 1.1f }
    }

    fun burst(x: Float, y: Float, density: Float, text: String) {
        ripples.add(Ripple(x, y))
        if (ripples.size > 8) ripples.removeAt(0)
        val colors = listOf(Cosmic.Gold, Cosmic.Cyan, Color.White, Cosmic.Magenta)
        for (i in 0 until 9) {
            val a = (i / 9f) * TWO_PI + hash01(i + sparks.size, 5)
            val speed = (80f + 150f * hash01(i + sparks.size, 6)) * density
            val life = 0.45f + 0.4f * hash01(i + sparks.size, 7)
            sparks.add(Spark(x, y, cos(a) * speed, sin(a) * speed, life, life, colors[i % colors.size], (1.4f + 1.6f * hash01(i, 8)) * density))
        }
        while (sparks.size > 160) sparks.removeAt(0)
        floaters.add(Floater(x, y - 18f * density, text, 70f * density))
        while (floaters.size > 8) floaters.removeAt(0)
    }
}

/** Where a comet is on screen at [nowMs]. Shared by drawing and hit-testing. */
private fun cometPosition(comet: Comet, nowMs: Long, w: Float, h: Float): Pair<Offset, Offset> {
    val p = ((nowMs - comet.bornAt).toFloat() / Comet.LIFETIME_MS).coerceIn(0f, 1f)
    val rightward = hash01(comet.id, 3) > 0.5f
    val dirX = if (rightward) 1f else -1f
    val x = if (rightward) -0.1f * w + p * 1.2f * w else 1.1f * w - p * 1.2f * w
    val y = h * (0.10f + 0.22f * hash01(comet.id, 7)) + p * h * 0.35f
    val dir = Offset(dirX * 1.2f * w, 0.35f * h)
    return Offset(x, y) to dir
}

private val PlanetPalette = listOf(
    Color(0xFFFFC38A) to Color(0xFFB4562E),
    Color(0xFF9FD8FF) to Color(0xFF2E6FD0),
    Color(0xFFE7B6FF) to Color(0xFF7B3FB5),
    Color(0xFFFFE08A) to Color(0xFFC98B1E),
    Color(0xFFB6FFD2) to Color(0xFF2E9B6A),
)

private val GalaxySpots = listOf(Offset(0.17f, 0.24f), Offset(0.85f, 0.30f), Offset(0.80f, 0.82f))
private val GalaxyTints = listOf(Cosmic.Magenta, Cosmic.Cyan, Color(0xFFFF8A7A))

@Composable
fun UniverseView(
    owned: List<Int>,
    taps: Long,
    surge: Boolean,
    comet: Comet?,
    nowMs: () -> Long,
    onTap: () -> Double,
    onCometTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sim = remember { UniverseSim() }
    var frame by remember { mutableLongStateOf(0L) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val surgeNow by rememberUpdatedState(surge)
    val cometNow by rememberUpdatedState(comet)
    val ownedNow by rememberUpdatedState(owned)
    val tapsNow by rememberUpdatedState(taps)
    val onTapNow by rememberUpdatedState(onTap)
    val onCometTapNow by rememberUpdatedState(onCometTap)
    val nowMsNow by rememberUpdatedState(nowMs)
    val measurer = rememberTextMeasurer()

    LaunchedEffect(Unit) {
        var prev = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { n ->
                if (prev != 0L) sim.step(((n - prev) / 1_000_000_000f).coerceAtMost(0.1f), if (surgeNow) 1.8f else 1f)
                prev = n
                frame = n
            }
        }
    }

    Canvas(
        modifier
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectTapGestures(onPress = { pos ->
                    val c = cometNow
                    val hit = if (c != null) {
                        val (cp, _) = cometPosition(c, nowMsNow(), canvasSize.width.toFloat(), canvasSize.height.toFloat())
                        hypot(pos.x - cp.x, pos.y - cp.y) < 46.dp.toPx()
                    } else false
                    if (hit) {
                        onCometTapNow()
                    } else {
                        val gained = onTapNow()
                        sim.burst(pos.x, pos.y, density, "+" + formatNumber(gained))
                    }
                })
            },
    ) {
        @Suppress("UNUSED_VARIABLE") val tick = frame // reading it here re-draws the canvas every frame
        drawUniverse(sim, ownedNow, tapsNow, surgeNow, cometNow, nowMsNow(), measurer)
    }
}

private fun DrawScope.drawUniverse(
    sim: UniverseSim,
    owned: List<Int>,
    taps: Long,
    surge: Boolean,
    comet: Comet?,
    nowMs: Long,
    measurer: androidx.compose.ui.text.TextMeasurer,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val d = density
    // Too small to draw the scene (e.g. a very small desktop window). Also keeps coerceIn ranges non-empty below.
    if (w < 80f * d || h < 80f * d) {
        drawRect(Cosmic.Void)
        return
    }
    val c = Offset(w / 2f, h / 2f)
    val m = min(w, h)
    val t = sim.t

    fun count(kind: GeneratorKind) = owned.getOrElse(kind.ordinal) { 0 }

    // ---- Background ---------------------------------------------------------------------
    drawRect(Brush.verticalGradient(listOf(Cosmic.Void, Color(0xFF0A0620), Color(0xFF140A35))))
    val nebulaA = Offset(w * 0.18f, h * 0.30f)
    val nebulaB = Offset(w * 0.86f, h * 0.72f)
    drawCircle(Brush.radialGradient(listOf(Cosmic.Magenta.copy(alpha = 0.20f), Color.Transparent), nebulaA, m * 0.75f), m * 0.75f, nebulaA)
    drawCircle(Brush.radialGradient(listOf(Cosmic.Cyan.copy(alpha = 0.14f), Color.Transparent), nebulaB, m * 0.8f), m * 0.8f, nebulaB)

    for (i in 0 until 130) {
        val depth = 0.2f + 0.8f * hash01(i, 1)
        val x = ((hash01(i, 2) * w - t * 5f * depth * d) % w + w) % w
        val y = hash01(i, 3) * h
        val tw = 0.5f + 0.5f * sin(t * (0.8f + 2f * hash01(i, 4)) + i)
        drawCircle(Color.White.copy(alpha = 0.12f + 0.6f * tw * depth), (0.5f + 1.3f * depth) * d, Offset(x, y))
    }

    // ---- Cosmic web rings (Pocket Universe) -----------------------------------------------
    if (count(GeneratorKind.Universe) > 0) {
        for (j in 0 until 3) {
            val ph = (t * 0.06f + j / 3f) % 1f
            drawCircle(Cosmic.Cyan.copy(alpha = (1f - ph) * 0.22f), maxOf(w, h) * ph * 0.8f, c, style = Stroke(1.5f * d))
        }
    }

    // ---- Galaxies ---------------------------------------------------------------------------
    val galaxies = count(GeneratorKind.Galaxy)
    for (g in 0 until min(galaxies, GalaxySpots.size)) {
        val spot = Offset(GalaxySpots[g].x * w, GalaxySpots[g].y * h)
        val scale = 1f + 0.1f * min(galaxies / 5, 5)
        rotate(g * 35f - 20f, spot) {
            drawGalaxy(spot, m * 0.13f * scale, t * 0.15f + g, GalaxyTints[g], d)
        }
    }

    // ---- Stars (generator): twinkling sparkles scattered around ---------------------------------
    val stars = min(count(GeneratorKind.Star), 36)
    for (i in 0 until stars) {
        val a = hash01(i, 11) * TWO_PI
        val r = m * (0.20f + 0.34f * hash01(i, 12))
        val x = (c.x + cos(a) * r * (w / m) * 0.95f).coerceIn(14f * d, w - 14f * d)
        val y = (c.y + sin(a) * r).coerceIn(14f * d, h - 14f * d)
        val tw = 0.65f + 0.35f * sin(t * 2f + i * 1.7f)
        drawSparkle(Offset(x, y), (3.5f + 3.5f * hash01(i, 13)) * d * tw, lerp(Cosmic.Gold, Color.White, hash01(i, 14)), 0.9f)
    }

    // ---- Planets orbiting (back half drawn before the core) -------------------------------------
    val planets = min(count(GeneratorKind.Planet), 9)
    val lifeWorlds = count(GeneratorKind.Life)
    val civWorlds = count(GeneratorKind.Civilization)

    fun drawPlanets(front: Boolean) {
        for (i in 0 until planets) {
            val r = m * (0.19f + 0.031f * i)
            val rx = r * 1.3f
            val ry = r * 0.55f
            val a = hash01(i, 31) * TWO_PI + t * (1.1f / (1f + i * 0.5f))
            val isFront = sin(a) >= 0f
            if (isFront != front) continue
            val p = Offset(c.x + cos(a) * rx, c.y + sin(a) * ry)
            val pr = m * (0.013f + 0.004f * (i % 3))
            val (light, dark) = PlanetPalette[i % PlanetPalette.size]
            drawCircle(Brush.radialGradient(listOf(light, dark), Offset(p.x - pr * 0.3f, p.y - pr * 0.3f), pr * 1.7f), pr, p)
            if (i < lifeWorlds) drawCircle(Cosmic.Good.copy(alpha = 0.6f), pr * 1.55f, p, style = Stroke(1.3f * d))
            if (i < civWorlds) {
                for (k in 0 until 3) {
                    drawCircle(Color(0xFFFFE9A0), 0.9f * d, Offset(p.x + (k - 1) * pr * 0.45f, p.y + (k % 2) * pr * 0.35f))
                }
            }
        }
    }
    // Orbit guides
    for (i in 0 until planets) {
        val r = m * (0.19f + 0.031f * i)
        drawOval(Color.White.copy(alpha = 0.06f), Offset(c.x - r * 1.3f, c.y - r * 0.55f), Size(r * 2.6f, r * 1.1f), style = Stroke(1f * d))
    }
    drawPlanets(front = false)

    // ---- Core: star or black hole -------------------------------------------------------------
    val pulse = 1f + 0.05f * sin(t * 2.2f)
    val coreR = m * 0.072f * pulse
    val coreColor = if (surge) Cosmic.Cyan else Cosmic.Gold
    drawCircle(Brush.radialGradient(listOf(coreColor.copy(alpha = 0.50f), coreColor.copy(alpha = 0.10f), Color.Transparent), c, coreR * 4.6f), coreR * 4.6f, c)
    if (surge) {
        for (j in 0 until 2) {
            val ph = (t * 0.7f + j * 0.5f) % 1f
            drawCircle(Cosmic.Cyan.copy(alpha = 0.45f * (1f - ph)), coreR * (1.4f + 3.2f * ph), c, style = Stroke(2f * d))
        }
    }

    // Dust belt (generator): tiny grains orbiting the core
    val dust = min(count(GeneratorKind.Dust), 90)
    for (i in 0 until dust) {
        val r = m * (0.105f + 0.05f * hash01(i, 21))
        val a = hash01(i, 22) * TWO_PI + t * (0.35f + 0.4f * hash01(i, 23))
        drawCircle(
            Color(0xFFBFD4FF).copy(alpha = 0.35f + 0.45f * hash01(i, 24)),
            (0.8f + hash01(i, 25)) * d,
            Offset(c.x + cos(a) * r * 1.15f, c.y + sin(a) * r * 0.7f),
        )
    }

    if (count(GeneratorKind.BlackHole) > 0) {
        rotate(-18f + 4f * sin(t * 0.3f), c) {
            for (j in 0 until 5) {
                val sx = 2.3f - 0.22f * j
                val sy = 0.60f - 0.06f * j
                drawOval(
                    lerp(Color(0xFFFF8A3D), Color.White, j / 4f).copy(alpha = 0.55f - 0.07f * j),
                    Offset(c.x - coreR * sx, c.y - coreR * sy),
                    Size(coreR * 2f * sx, coreR * 2f * sy),
                    style = Stroke(coreR * 0.11f),
                )
            }
        }
        drawCircle(Color.Black, coreR * 0.98f, c)
        drawCircle(Color(0xFFFFE2A8), coreR * 1.0f, c, style = Stroke(coreR * 0.07f))
    } else {
        drawCircle(Brush.radialGradient(listOf(Color.White, coreColor, coreColor.copy(alpha = 0f)), c, coreR * 1.5f), coreR * 1.5f, c)
    }

    drawPlanets(front = true)

    // ---- Interaction effects ------------------------------------------------------------------
    for (r in sim.ripples) {
        val p = r.age / 0.9f
        drawCircle(coreColor.copy(alpha = 0.55f * (1f - p)), (14f + 90f * p) * d, Offset(r.x, r.y), style = Stroke(2f * d))
    }
    for (s in sim.sparks) {
        drawCircle(s.color.copy(alpha = (s.life / s.maxLife).coerceIn(0f, 1f)), s.size, Offset(s.x, s.y))
    }

    // ---- Comet ----------------------------------------------------------------------------------
    if (comet != null) {
        val (pos, dir) = cometPosition(comet, nowMs, w, h)
        val len = hypot(dir.x, dir.y)
        val ux = dir.x / len
        val uy = dir.y / len
        for (k in 0 until 18) {
            val f = k / 18f
            drawCircle(
                lerp(Color.White, Cosmic.Cyan, f).copy(alpha = 0.7f * (1f - f)),
                (7f - 5.5f * f) * d,
                Offset(pos.x - ux * f * 90f * d, pos.y - uy * f * 90f * d),
            )
        }
        drawCircle(Brush.radialGradient(listOf(Cosmic.Gold.copy(alpha = 0.6f), Color.Transparent), pos, 26f * d), 26f * d, pos)
        drawCircle(Color.White, 6f * d, pos)
        val ph = (t * 1.2f) % 1f
        drawCircle(Cosmic.Gold.copy(alpha = 0.6f * (1f - ph)), (10f + 26f * ph) * d, pos, style = Stroke(2f * d))
    }

    // ---- Floating numbers ----------------------------------------------------------------------
    for (f in sim.floaters) {
        val layout = measurer.measure(f.text, TextStyle(color = Cosmic.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold))
        drawText(layout, topLeft = Offset(f.x - layout.size.width / 2f, f.y - layout.size.height / 2f), alpha = (1f - f.age / 1.1f).coerceIn(0f, 1f))
    }

    // ---- First-run hint ---------------------------------------------------------------------------
    if (taps < 6) {
        val layout = measurer.measure("TAP THE STAR", TextStyle(color = Cosmic.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp))
        drawText(
            layout,
            topLeft = Offset(c.x - layout.size.width / 2f, c.y + coreR * 3.2f),
            alpha = 0.45f + 0.45f * sin(t * 3f),
        )
    }
}
