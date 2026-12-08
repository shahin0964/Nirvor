package com.nirvor.app.ui.games

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/*
 * Premium animations for the stores: a light that sweeps across premium cards, a glowing border
 * that turns, items that float, frames that spin and little sparkles.
 */

/** A band of light that sweeps across now and then. */
internal fun Modifier.shine(strength: Float = 0.45f, millis: Int = 2600): Modifier = composed {
    val t by rememberInfiniteTransition(label = "shine").animateFloat(
        -0.6f, 1.6f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "shine",
    )
    drawWithContent {
        drawContent()
        val w = size.width
        val x = t * (w + size.height) - size.height
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = strength), Color.Transparent),
                start = Offset(x, 0f),
                end = Offset(x + size.height * 0.9f, size.height),
            ),
        )
    }
}

/** A rainbow / gold border that turns around the card. */
internal fun Modifier.glowBorder(colors: List<Color>, cornerDp: Dp, widthDp: Dp = 3.dp): Modifier = composed {
    val a by rememberInfiniteTransition(label = "glow").animateFloat(
        0f, 360f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "glow",
    )
    drawWithContent {
        drawContent()
        val width = widthDp.toPx()
        val corner = cornerDp.toPx()
        val c = center
        val rad = a * PI / 180
        val d = Offset(kotlin.math.cos(rad).toFloat(), sin(rad).toFloat()) * (size.maxDimension / 2)
        val brush = Brush.linearGradient(colors + colors.first(), c - d, c + d)
        drawRoundRect(
            brush, Offset(width / 2, width / 2),
            androidx.compose.ui.geometry.Size(size.width - width, size.height - width),
            CornerRadius(corner), style = Stroke(width),
            alpha = 0.65f + 0.35f * abs(sin(a * PI / 180)).toFloat(),
        )
    }
}

/** Floats up and down a little, with a soft breath. */
internal fun Modifier.bob(px: Float = 6f, millis: Int = 1800): Modifier = composed {
    val t by rememberInfiniteTransition(label = "bob").animateFloat(
        0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Restart), label = "bob",
    )
    graphicsLayer {
        val s = sin(t * 2 * PI).toFloat()
        translationY = s * px * density / 2
        scaleX = 1f + s * 0.03f
        scaleY = 1f + s * 0.03f
    }
}

/** Turns slowly round (for frames). */
internal fun Modifier.spin(on: Boolean = true, millis: Int = 4000): Modifier = if (!on) this else composed {
    val a by rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "spin",
    )
    graphicsLayer { rotationZ = a }
}

/** Twinkling stars over a card; put it last inside a Box, with Modifier.matchParentSize(). */
@Composable
internal fun Sparkles(modifier: Modifier = Modifier, color: Color = Color(0xFFFFF3B0), count: Int = 7) {
    val t by rememberInfiniteTransition(label = "spark").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "spark",
    )
    Canvas(modifier) {
        for (i in 0 until count) {
            // fixed places, each twinkling at its own time
            val x = ((i * 0.37f + 0.11f) % 1f) * size.width
            val y = ((i * 0.61f + 0.23f) % 1f) * size.height
            val phase = ((t + i / count.toFloat()) % 1f)
            val k = sin(phase * PI).toFloat()
            if (k <= 0.05f) continue
            val r = size.minDimension * 0.035f * k
            val p = Path().apply {
                moveTo(x, y - r * 2)
                quadraticBezierTo(x, y, x + r * 2, y)
                quadraticBezierTo(x, y, x, y + r * 2)
                quadraticBezierTo(x, y, x - r * 2, y)
                quadraticBezierTo(x, y, x, y - r * 2)
                close()
            }
            drawPath(p, color.copy(alpha = k))
        }
    }
}

internal val Rainbow = listOf(Color(0xFFF43F5E), Color(0xFFF59E0B), Color(0xFF22C55E), Color(0xFF3B82F6), Color(0xFFA855F7))
internal val GoldGlow = listOf(Color(0xFFFFE08A), Color(0xFFB8860B), Color(0xFFFFF7D1), Color(0xFFE5A900))

/**
 * 3D Glossy finish: adds a subtle bottom 3D bevel lip, a top glass highlight sheen,
 * and a crisp inner rim highlight without changing layout bounds.
 */
internal fun Modifier.glossy3D(
    cornerDp: Float = 20f,
    lipColor: Color = Color.Black.copy(alpha = 0.24f),
    sheenAlpha: Float = 0.30f,
): Modifier = drawWithContent {
    val cr = androidx.compose.ui.geometry.CornerRadius(cornerDp * density)
    // Soft drop shadow + 3D bottom bevel lip
    drawRoundRect(
        color = lipColor.copy(alpha = lipColor.alpha * 0.45f),
        topLeft = Offset(0f, 5f * density),
        size = size,
        cornerRadius = cr,
    )
    drawRoundRect(
        color = lipColor,
        topLeft = Offset(0f, 3f * density),
        size = size,
        cornerRadius = cr,
    )
    drawContent()
    // Top glass highlight sheen (top 48%)
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = sheenAlpha), Color.White.copy(alpha = 0.04f), Color.Transparent),
            startY = 0f,
            endY = size.height * 0.55f,
        ),
        topLeft = Offset(1.5f * density, 1.5f * density),
        size = androidx.compose.ui.geometry.Size(size.width - 3f * density, size.height * 0.52f),
        cornerRadius = cr,
    )
    // Crisp glossy inner rim
    drawRoundRect(
        color = Color.White.copy(alpha = 0.42f),
        topLeft = Offset(0.5f * density, 0.5f * density),
        size = androidx.compose.ui.geometry.Size(size.width - 1f * density, size.height - 1f * density),
        cornerRadius = cr,
        style = Stroke(1.2f * density),
    )
}
