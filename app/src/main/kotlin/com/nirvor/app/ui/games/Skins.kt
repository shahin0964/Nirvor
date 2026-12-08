package com.nirvor.app.ui.games

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The looks sold in the game stores: striker designs, puck and piece designs, trails behind a
 * moving striker or piece, and effects (a coin in a pocket, a piece eaten, a pen falling, a box
 * taken). The same drawing is used in the store demo and in the match.
 */

private fun polar(at: Offset, angle: Double, d: Float) = at + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * d

private fun star(at: Offset, outer: Float, inner: Float, points: Int = 5, turn: Double = -PI / 2): Path = Path().apply {
    for (i in 0 until points * 2) {
        val p = polar(at, turn + i * PI / points, if (i % 2 == 0) outer else inner)
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

private fun circlePath(at: Offset, r: Float) = Path().apply {
    addOval(androidx.compose.ui.geometry.Rect(at.x - r, at.y - r, at.x + r, at.y + r))
}

private val RainbowHues = listOf(0xFFF43F5E, 0xFFF59E0B, 0xFFFDE047, 0xFF22C55E, 0xFF3B82F6, 0xFFA855F7).map { Color(it) }

// ---------------------------------------------------------------- striker designs

/** The top face of a striker: body [c0] and pattern [c1], turned by [spin] degrees. */
internal fun DrawScope.strikerFace(style: String, at: Offset, r: Float, c: List<Color>, spin: Float = 0f) {
    val body = c.getOrElse(0) { Color.White }
    val ink = c.getOrElse(1) { Color.Red }
    drawCircle(Brush.radialGradient(listOf(lerp(body, Color.White, 0.45f), body, lerp(body, Color.Black, 0.2f)), at - Offset(r * 0.35f, r * 0.4f), r * 1.7f), r, at)
    rotate(spin, at) {
        when (style) {
            "speed" -> {
                drawCircle(ink, r * 0.86f, at, style = Stroke(r * 0.1f))
                for (i in 0 until 8) drawLine(ink, polar(at, i * PI / 4, r * 0.22f), polar(at, i * PI / 4, r * 0.8f), r * 0.08f, StrokeCap.Round)
                drawCircle(ink, r * 0.22f, at)
            }
            "symmetry" -> {
                for (i in 0 until 8) {
                    val p = polar(at, i * PI / 4, r * 0.5f)
                    drawCircle(ink.copy(alpha = 0.85f), r * 0.24f, p)
                    drawCircle(Color.White.copy(alpha = 0.5f), r * 0.09f, p)
                }
                drawCircle(ink, r * 0.2f, at)
                drawCircle(ink, r * 0.9f, at, style = Stroke(r * 0.06f))
            }
            "flag" -> {
                drawCircle(Color(0xFFF42A41), r * 0.45f, at + Offset(-r * 0.08f, 0f))
                drawCircle(Color.White.copy(alpha = 0.7f), r * 0.92f, at, style = Stroke(r * 0.06f))
            }
            "reel" -> {
                drawCircle(ink, r * 0.9f, at, style = Stroke(r * 0.12f))
                for (i in 0 until 5) drawCircle(ink, r * 0.2f, polar(at, i * 2 * PI / 5, r * 0.5f))
                drawCircle(ink, r * 0.14f, at)
            }
            "rang" -> {
                for (k in 1..3) drawCircle(ink.copy(alpha = 0.5f + k * 0.15f), r * (0.28f * k), at, style = Stroke(r * 0.05f))
                for (i in 0 until 12) drawCircle(ink, r * 0.07f, polar(at, i * PI / 6, r * 0.72f))
                for (i in 0 until 6) drawOval(ink.copy(alpha = 0.8f), polar(at, i * PI / 3, r * 0.4f) - Offset(r * 0.08f, r * 0.08f), Size(r * 0.16f, r * 0.16f))
            }
            "orchid" -> {
                drawCircle(ink.copy(alpha = 0.35f), r * 0.98f, at, style = Stroke(r * 0.16f))
                drawCircle(ink, r * 0.86f, at, style = Stroke(r * 0.05f))
                for (i in 0 until 6) {
                    val p = polar(at, i * PI / 3, r * 0.42f)
                    drawCircle(ink.copy(alpha = 0.3f), r * 0.26f, p)
                    drawCircle(ink, r * 0.26f, p, style = Stroke(r * 0.04f))
                }
                drawCircle(ink, r * 0.12f, at)
            }
            "lucky" -> {
                drawCircle(ink, r * 0.88f, at, style = Stroke(r * 0.08f))
                drawPath(star(at, r * 0.62f, r * 0.27f), ink)
                drawPath(star(at, r * 0.3f, r * 0.13f), Color.White.copy(alpha = 0.75f))
            }
            "fortune" -> {
                for (k in 0..2) drawCircle(ink, r * (0.86f - k * 0.2f), at, style = Stroke(r * 0.05f))
                val d = Path().apply {
                    moveTo(at.x, at.y - r * 0.32f); lineTo(at.x + r * 0.24f, at.y); lineTo(at.x, at.y + r * 0.32f); lineTo(at.x - r * 0.24f, at.y); close()
                }
                drawPath(d, ink)
            }
            "aura" -> {
                drawCircle(Brush.radialGradient(listOf(ink, ink.copy(alpha = 0f)), at, r * 0.9f), r * 0.9f, at)
                for (i in 0 until 12) drawLine(ink, polar(at, i * PI / 6, r * 0.3f), polar(at, i * PI / 6 + 0.25, r * 0.88f), r * 0.06f, StrokeCap.Round)
                drawCircle(Color.Black, r * 0.22f, at)
                drawCircle(ink, r * 0.12f, at)
            }
            "galaxy" -> {
                for (i in 0 until 40) {
                    val a = i * 0.55
                    drawCircle(lerp(ink, Color.White, (i % 4) / 4f), r * (0.03f + (i % 3) * 0.012f), polar(at, a, r * (0.1f + i * 0.019f)))
                }
                drawCircle(Color.White, r * 0.1f, at)
                drawCircle(ink, r * 0.9f, at, style = Stroke(r * 0.04f))
            }
            "dragon" -> {
                for (row in 0 until 3) for (i in 0 until 10) {
                    val a = i * PI / 5 + row * 0.3
                    drawArc(ink, Math.toDegrees(a).toFloat(), 150f, false, polar(at, a, r * (0.3f + row * 0.2f)) - Offset(r * 0.12f, r * 0.12f), Size(r * 0.24f, r * 0.24f), style = Stroke(r * 0.04f))
                }
                drawCircle(Color(0xFFDC2626), r * 0.2f, at)
                drawOval(Color.Black, at - Offset(r * 0.05f, r * 0.16f), Size(r * 0.1f, r * 0.32f))
            }
            else -> {
                // the classic ivory striker
                drawCircle(ink, r * 0.88f, at, style = Stroke(r * 0.12f))
                for (i in 0 until 6) drawCircle(ink, r * 0.12f, polar(at, i * PI / 3, r * 0.5f))
                drawCircle(ink, r * 0.2f, at)
            }
        }
    }
    drawCircle(Color.White.copy(alpha = 0.22f), r * 0.55f, at - Offset(r * 0.3f, r * 0.35f))
}

// ---------------------------------------------------------------- carrom pucks

internal fun DrawScope.puckFace(style: String, at: Offset, r: Float, c: Color, queen: Boolean = false) {
    drawCircle(Brush.radialGradient(listOf(lerp(c, Color.White, 0.4f), c, lerp(c, Color.Black, 0.18f)), at - Offset(r * 0.35f, r * 0.4f), r * 1.7f), r, at)
    val ring = if (c.red + c.green + c.blue > 1.5f) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.3f)
    when (style) {
        "bee" -> clipPath(circlePath(at, r)) {
            for (k in -1..1) drawRect(Color(0xFF1F2937).copy(alpha = 0.85f), Offset(at.x - r, at.y + k * r * 0.55f - r * 0.12f), Size(r * 2, r * 0.24f))
        }
        "gem" -> {
            val hex = Path().apply {
                for (i in 0 until 6) {
                    val p = polar(at, i * PI / 3, r * 0.62f)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(hex, Color.White.copy(alpha = 0.35f))
            for (i in 0 until 6) drawLine(Color.White.copy(alpha = 0.5f), at, polar(at, i * PI / 3, r * 0.62f), r * 0.05f)
        }
        "flower" -> {
            for (i in 0 until 6) drawCircle(Color.White.copy(alpha = 0.45f), r * 0.28f, polar(at, i * PI / 3, r * 0.48f))
            drawCircle(Color.White.copy(alpha = 0.8f), r * 0.2f, at)
        }
        "neon" -> {
            drawCircle(Color(0xFF0B1020), r * 0.7f, at)
            drawCircle(c, r * 0.6f, at, style = Stroke(r * 0.12f))
            drawCircle(c.copy(alpha = 0.35f), r * 0.98f, at, style = Stroke(r * 0.1f))
        }
        else -> {
            drawCircle(ring, r * 0.95f, at, style = Stroke(r * 0.07f))
            drawCircle(ring, r * 0.66f, at, style = Stroke(r * 0.08f))
            drawCircle(ring, r * 0.32f, at, style = Stroke(r * 0.08f))
        }
    }
    if (queen) drawCircle(Color(0xFFFFD54A), r * 0.2f, at)
}

// ---------------------------------------------------------------- ১৬ গুটি pieces

internal fun DrawScope.gutiFace(style: String, at: Offset, r: Float, c: Color) {
    if (style == "glow") drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.55f), c.copy(alpha = 0f)), at, r * 1.5f), r * 1.5f, at)
    drawCircle(Brush.radialGradient(listOf(lerp(c, Color.White, 0.45f), c), center = at - Offset(r * 0.3f, r * 0.35f), radius = r * 1.3f), r, at)
    drawCircle(Color.Black.copy(alpha = 0.25f), r, at, style = Stroke(r * 0.08f))
    when (style) {
        "marble" -> for (i in 0 until 3) drawArc(Color.White.copy(alpha = 0.45f), i * 120f, 100f, false, at - Offset(r * (0.3f + i * 0.18f), r * (0.3f + i * 0.18f)), Size(r * (0.6f + i * 0.36f), r * (0.6f + i * 0.36f)), style = Stroke(r * 0.07f))
        "gem" -> {
            drawPath(star(at, r * 0.7f, r * 0.45f, 6), Color.White.copy(alpha = 0.3f))
            for (i in 0 until 6) drawLine(Color.White.copy(alpha = 0.45f), at, polar(at, i * PI / 3 - PI / 2, r * 0.7f), r * 0.04f)
        }
        "wood" -> for (k in 1..3) drawCircle(lerp(c, Color.Black, 0.25f), r * 0.25f * k, at + Offset(r * 0.08f, 0f), style = Stroke(r * 0.04f))
        "star" -> drawPath(star(at, r * 0.6f, r * 0.26f), Color.White.copy(alpha = 0.85f))
        else -> drawCircle(Color.White.copy(alpha = 0.25f), r * 0.62f, at, style = Stroke(r * 0.07f))
    }
}

// ---------------------------------------------------------------- trails

/** A trail along [pts] (oldest first, newest last) of something with radius [r]. [time] in seconds, for flicker. */
internal fun DrawScope.trail(style: String, pts: List<Offset>, r: Float, c: List<Color>, time: Float = 0f) {
    if (style == "none" || style.isEmpty() || pts.size < 2) return
    val n = pts.size
    val a = c.getOrElse(0) { Color.White }
    val b = c.getOrElse(1) { a }
    when (style) {
        "comet" -> pts.forEachIndexed { i, p ->
            val k = (i + 1f) / n
            drawCircle(lerp(b, a, k).copy(alpha = 0.55f * k), r * (0.3f + 0.7f * k), p)
        }
        "smoke" -> pts.forEachIndexed { i, p ->
            val k = (i + 1f) / n
            drawCircle(lerp(a, b, 1 - k).copy(alpha = 0.35f * k), r * (1.6f - 0.8f * k), p + Offset(sin(time * 5 + i).toFloat() * r * 0.2f, -(1 - k) * r * 0.8f))
        }
        "fire" -> pts.forEachIndexed { i, p ->
            val k = (i + 1f) / n
            val j = Offset(sin(time * 23 + i * 1.7).toFloat(), cos(time * 19 + i * 2.3).toFloat()) * (r * 0.25f * (1 - k))
            drawCircle(lerp(b, a, k).copy(alpha = 0.8f * k), r * (0.35f + 0.75f * k), p + j)
            drawCircle(Color.White.copy(alpha = 0.5f * k * k), r * 0.35f * k, p + j)
        }
        "sparkle" -> pts.forEachIndexed { i, p ->
            val k = (i + 1f) / n
            val tw = (0.5f + 0.5f * sin(time * 14 + i * 1.3).toFloat())
            val o = Offset(sin(i * 2.7).toFloat(), cos(i * 1.9).toFloat()) * (r * 0.9f)
            drawPath(star(p + o, r * 0.38f * k * tw + 1f, r * 0.12f * k + 0.5f, 4), lerp(b, a, tw).copy(alpha = k))
        }
        "lightning" -> {
            val path = Path()
            pts.forEachIndexed { i, p ->
                val side = if (i % 2 == 0) 1f else -1f
                val q = p + Offset(side * r * 0.5f * sin(time * 40 + i).toFloat(), side * r * 0.5f * cos(time * 37 + i).toFloat())
                if (i == 0) path.moveTo(q.x, q.y) else path.lineTo(q.x, q.y)
            }
            drawPath(path, b.copy(alpha = 0.45f), style = Stroke(r * 0.7f, cap = StrokeCap.Round))
            drawPath(path, a, style = Stroke(r * 0.2f, cap = StrokeCap.Round))
        }
        "rainbow" -> for (i in 1 until n) {
            val k = (i + 1f) / n
            drawLine(RainbowHues[i % RainbowHues.size].copy(alpha = 0.85f * k), pts[i - 1], pts[i], r * (0.5f + 1.2f * k), StrokeCap.Round)
        }
        "galaxy" -> pts.forEachIndexed { i, p ->
            val k = (i + 1f) / n
            drawCircle(lerp(b, a, k).copy(alpha = 0.45f * k), r * (0.5f + 0.8f * k), p)
            for (s in 0 until 2) drawCircle(Color.White.copy(alpha = k), r * 0.08f, p + Offset(sin(i * 3.1 + s * 2).toFloat(), cos(i * 2.3 + s).toFloat()) * (r * 0.9f))
        }
    }
}

// ---------------------------------------------------------------- effects

/** An effect at [at] of size [r], [t] going from 0 to 1. */
internal fun DrawScope.burst(style: String, at: Offset, r: Float, t: Float, c: List<Color>) {
    if (style == "none" || style.isEmpty() || t !in 0f..1f) return
    val a = c.getOrElse(0) { Color.White }
    val b = c.getOrElse(1) { a }
    val fade = 1f - t
    when (style) {
        "burst" -> {
            drawCircle(a.copy(alpha = 0.6f * fade), r * (0.4f + 1.4f * t), at, style = Stroke(r * 0.25f * fade + 1f))
            for (i in 0 until 10) {
                val ang = i * PI / 5
                drawLine(b.copy(alpha = fade), polar(at, ang, r * (0.5f + t)), polar(at, ang, r * (0.8f + 1.6f * t)), r * 0.14f * fade + 1f, StrokeCap.Round)
            }
        }
        "ripple" -> for (k in 0..2) {
            val tt = (t * 1.4f - k * 0.2f).coerceIn(0f, 1f)
            if (tt <= 0f || tt >= 1f) continue
            drawCircle(lerp(a, b, k / 2f).copy(alpha = 0.8f * (1 - tt)), r * (0.3f + 1.8f * tt), at, style = Stroke(r * 0.18f * (1 - tt) + 1f))
        }
        "fire" -> for (i in 0 until 14) {
            val ang = i * 2 * PI / 14 + i * 0.3
            val d = r * (0.3f + 1.6f * t) * (0.6f + (i % 3) * 0.2f)
            val p = polar(at, ang, d) - Offset(0f, r * 1.2f * t * t)
            drawCircle(lerp(a, b, t).copy(alpha = fade), r * (0.38f * fade + 0.05f), p)
        }
        "plasma" -> {
            drawCircle(Brush.radialGradient(listOf(a.copy(alpha = 0.9f * fade), b.copy(alpha = 0.5f * fade), Color.Transparent), at, r * (0.6f + 1.4f * t)), r * (0.6f + 1.4f * t), at)
            for (i in 0 until 6) {
                val ang = i * PI / 3 + t * 6
                var p = at
                val path = Path().apply { moveTo(at.x, at.y) }
                for (s in 1..4) {
                    p = polar(at, ang + (if (s % 2 == 0) 0.3 else -0.3), r * (0.4f + 1.5f * t) * s / 4f)
                    path.lineTo(p.x, p.y)
                }
                drawPath(path, a.copy(alpha = fade), style = Stroke(r * 0.07f + 1f))
            }
        }
        "confetti" -> for (i in 0 until 16) {
            val ang = i * 2 * PI / 16 + i
            val p = polar(at, ang, r * (0.3f + 2f * t)) + Offset(0f, r * 1.4f * t * t)
            val col = if (i % 3 == 0) a else if (i % 3 == 1) b else RainbowHues[i % RainbowHues.size]
            rotate(t * 540f + i * 40f, p) {
                drawRect(col.copy(alpha = fade), p - Offset(r * 0.14f, r * 0.07f), Size(r * 0.28f, r * 0.14f))
            }
        }
        "stars" -> for (i in 0 until 9) {
            val ang = i * 2 * PI / 9 + t * 2
            val p = polar(at, ang, r * (0.3f + 1.7f * t))
            drawPath(star(p, r * 0.3f * fade + 1f, r * 0.12f * fade + 0.5f, 5, t * 8.0), lerp(a, b, (i % 3) / 2f).copy(alpha = fade))
        }
        "blackhole" -> {
            val s = if (t < 0.5f) t * 2 else (1 - t) * 2
            drawCircle(Brush.radialGradient(listOf(Color.Black, b.copy(alpha = 0.8f), Color.Transparent), at, r * (0.4f + 1.2f * s)), r * (0.4f + 1.2f * s), at)
            for (k in 0 until 3) {
                rotate(t * 720f + k * 120f, at) {
                    drawArc(a.copy(alpha = 0.9f * s), 0f, 120f, false, at - Offset(r * (0.5f + k * 0.25f), r * (0.5f + k * 0.25f)), Size(r * (1f + k * 0.5f), r * (1f + k * 0.5f)), style = Stroke(r * 0.08f))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- দাগ টানা lines

/** One line of দাগ টানা from [a] to [b] in [color], in the bought line [style]. */
internal fun DrawScope.styledLine(style: String, a: Offset, b: Offset, color: Color, w: Float, time: Float = 0f) {
    when (style) {
        "chalk" -> {
            drawLine(Color.White.copy(alpha = 0.85f), a, b, w, StrokeCap.Round)
            drawLine(color.copy(alpha = 0.55f), a, b, w * 0.7f, StrokeCap.Round)
            for (i in 0..6) drawCircle(Color.White.copy(alpha = 0.6f), w * 0.12f, a + (b - a) * (i / 6f) + Offset(0f, (if (i % 2 == 0) 1 else -1) * w * 0.3f))
        }
        "marker" -> drawLine(color.copy(alpha = 0.8f), a, b, w * 1.5f, StrokeCap.Square)
        "rope" -> {
            drawLine(Color(0xFF8B5E34), a, b, w * 1.1f, StrokeCap.Round)
            val n = 8
            for (i in 0 until n) {
                val p = a + (b - a) * ((i + 0.5f) / n)
                drawLine(color, p - Offset(w * 0.35f, w * 0.35f), p + Offset(w * 0.35f, w * 0.35f), w * 0.3f, StrokeCap.Round)
            }
        }
        "neon" -> {
            val glow = 0.35f + 0.15f * sin(time * 6).toFloat()
            drawLine(color.copy(alpha = glow), a, b, w * 2.6f, StrokeCap.Round)
            drawLine(color, a, b, w, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.85f), a, b, w * 0.35f, StrokeCap.Round)
        }
        "gold" -> {
            drawLine(Color(0xFFB8860B), a, b, w * 1.1f, StrokeCap.Round)
            drawLine(Color(0xFFFFE08A), a, b, w * 0.55f, StrokeCap.Round)
            val p = a + (b - a) * ((time * 0.6f) % 1f)
            drawCircle(Color.White.copy(alpha = 0.9f), w * 0.4f, p)
        }
        else -> {
            drawLine(color, a, b, w, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.35f), a - Offset(0f, w * 0.18f), b - Offset(0f, w * 0.18f), w * 0.28f, StrokeCap.Round)
        }
    }
}
