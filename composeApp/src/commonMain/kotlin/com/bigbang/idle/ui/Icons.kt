package com.bigbang.idle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.bigbang.idle.game.GeneratorKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Deterministic pseudo-random in [0,1) from an index, so scenery never needs stored state. */
fun hash01(i: Int, salt: Int = 0): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFFFF) / 16777215f
}

/** A concave 4-point star, the classic "sparkle". */
fun sparklePath(c: Offset, s: Float): Path = Path().apply {
    moveTo(c.x, c.y - s)
    quadraticTo(c.x, c.y, c.x + s, c.y)
    quadraticTo(c.x, c.y, c.x, c.y + s)
    quadraticTo(c.x, c.y, c.x - s, c.y)
    quadraticTo(c.x, c.y, c.x, c.y - s)
    close()
}

fun DrawScope.drawSparkle(center: Offset, size: Float, color: Color, alpha: Float = 1f) {
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = 0.35f * alpha), Color.Transparent), center, size * 1.6f),
        size * 1.6f, center,
    )
    drawPath(sparklePath(center, size), color.copy(alpha = alpha))
    drawCircle(Color.White.copy(alpha = alpha), size * 0.18f, center)
}

fun DrawScope.drawGalaxy(center: Offset, radius: Float, rotation: Float, tint: Color, dotScale: Float) {
    drawCircle(
        Brush.radialGradient(listOf(tint.copy(alpha = 0.40f), Color.Transparent), center, radius),
        radius, center,
    )
    val arms = 2
    val points = 56
    for (a in 0 until arms) {
        for (k in 1..points) {
            val f = k / points.toFloat()
            val ang = rotation + a * PI.toFloat() + f * 5.0f
            val jitter = (hash01(k + a * 100, 9) - 0.5f) * radius * 0.14f
            val r = radius * f + jitter
            val p = Offset(center.x + cos(ang) * r, center.y + sin(ang) * r * 0.55f)
            drawCircle(
                lerp(Color.White, tint, f).copy(alpha = 0.85f - 0.65f * f),
                (1.9f - 1.2f * f) * dotScale,
                p,
            )
        }
    }
    drawCircle(Color.White.copy(alpha = 0.9f), radius * 0.07f, center)
}

/** Little drawn emblem for each generator, used in the build list. */
@Composable
fun GeneratorIcon(kind: GeneratorKind, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = center
        val r = min(size.width, size.height) / 2f
        when (kind) {
            GeneratorKind.Dust -> {
                for (i in 0 until 9) {
                    val a = hash01(i, 1) * 6.283f
                    val d = r * (0.15f + 0.65f * hash01(i, 2))
                    drawCircle(
                        Color(0xFFBFD4FF).copy(alpha = 0.55f + 0.4f * hash01(i, 3)),
                        r * (0.06f + 0.07f * hash01(i, 4)),
                        Offset(c.x + cos(a) * d, c.y + sin(a) * d),
                    )
                }
            }
            GeneratorKind.Star -> drawSparkle(c, r * 0.8f, Cosmic.Gold)
            GeneratorKind.Planet -> {
                val pr = r * 0.52f
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFFFC38A), Color(0xFFB4562E)), Offset(c.x - pr * 0.3f, c.y - pr * 0.3f), pr * 1.6f),
                    pr, c,
                )
                rotate(-20f, c) {
                    drawOval(Color(0xFFFFE2B8).copy(alpha = 0.85f), Offset(c.x - r * 0.95f, c.y - r * 0.2f), Size(r * 1.9f, r * 0.4f), style = Stroke(r * 0.07f))
                }
            }
            GeneratorKind.Life -> {
                val pr = r * 0.62f
                drawCircle(Brush.radialGradient(listOf(Color(0xFF7FD6FF), Color(0xFF1F5FBF)), Offset(c.x - pr * 0.3f, c.y - pr * 0.3f), pr * 1.6f), pr, c)
                drawCircle(Cosmic.Good.copy(alpha = 0.9f), pr * 0.28f, Offset(c.x - pr * 0.25f, c.y - pr * 0.05f))
                drawCircle(Cosmic.Good.copy(alpha = 0.9f), pr * 0.2f, Offset(c.x + pr * 0.35f, c.y + pr * 0.3f))
                drawCircle(Cosmic.Good.copy(alpha = 0.5f), pr * 1.25f, c, style = Stroke(r * 0.06f))
            }
            GeneratorKind.Civilization -> {
                val heights = floatArrayOf(0.45f, 0.8f, 0.6f, 1.0f, 0.55f)
                val bw = r * 0.34f
                val base = c.y + r * 0.7f
                heights.forEachIndexed { i, hgt ->
                    val x = c.x - r * 0.85f + i * bw * 0.95f
                    val top = base - r * 1.5f * hgt
                    drawRect(Color(0xFF7C6BFF), Offset(x, top), Size(bw * 0.85f, base - top))
                    for (w in 0 until 3) {
                        val wy = top + r * 0.18f + w * r * 0.28f
                        if (wy < base - r * 0.15f) drawRect(Cosmic.Gold, Offset(x + bw * 0.2f, wy), Size(bw * 0.2f, r * 0.12f))
                    }
                }
            }
            GeneratorKind.Galaxy -> drawGalaxy(c, r * 0.95f, 0.4f, Cosmic.Magenta, r / 22f)
            GeneratorKind.BlackHole -> {
                rotate(-18f, c) {
                    drawOval(Color(0xFFFFB347), Offset(c.x - r * 0.95f, c.y - r * 0.22f), Size(r * 1.9f, r * 0.44f), style = Stroke(r * 0.1f))
                }
                drawCircle(Color.Black, r * 0.45f, c)
                drawCircle(Color(0xFFFFE2A8), r * 0.46f, c, style = Stroke(r * 0.06f))
            }
            GeneratorKind.Universe -> {
                for (i in 0 until 4) {
                    drawCircle(
                        lerp(Cosmic.Cyan, Cosmic.Magenta, i / 3f).copy(alpha = 0.9f - i * 0.15f),
                        r * (0.28f + i * 0.2f), c, style = Stroke(r * 0.06f),
                    )
                }
                drawCircle(Color.White, r * 0.1f, c)
            }
        }
    }
}

@Composable
fun SparkleIcon(modifier: Modifier = Modifier, color: Color = Cosmic.Gold) {
    Canvas(modifier) { drawSparkle(center, min(size.width, size.height) * 0.42f, color) }
}

@Composable
fun PlayIcon(modifier: Modifier = Modifier, color: Color = Color(0xFF1A1030)) {
    Canvas(modifier) {
        val p = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.08f)
            lineTo(size.width * 0.92f, size.height * 0.5f)
            lineTo(size.width * 0.18f, size.height * 0.92f)
            close()
        }
        drawPath(p, color)
    }
}
