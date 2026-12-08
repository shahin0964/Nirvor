package com.nirvor.app.ui.games

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp

/*
 * 2.5D for every board: the board leans back like a table seen from a chair, boards have a front
 * edge, and pieces stand up from the board. Taps and drags still land on the right point: Compose
 * maps them back through the layer, so the games keep working in board coordinates.
 */

private const val TILT = 24f

/** Leans the board back. Put it before pointerInput so touches are mapped through it. */
internal fun Modifier.tableTilt(on: Boolean): Modifier = if (!on) this else graphicsLayer {
    rotationX = TILT
    cameraDistance = 11f * density
    // the near edge grows with the tilt: keep the board inside its place
    scaleX = 0.92f
    scaleY = 0.97f
}

internal fun darker(c: Color, by: Float = 0.35f) = lerp(c, Color.Black, by)

/** The thick front edge and the shadow of a board, drawn before its top. */
internal fun DrawScope.slabEdge(topLeft: Offset, size: Size, corner: Float, color: Color, depth: Float) {
    drawRoundRect(Color.Black.copy(alpha = 0.18f), topLeft + Offset(depth * 0.25f, depth * 2.1f), size, CornerRadius(corner))
    drawRoundRect(Color.Black.copy(alpha = 0.14f), topLeft + Offset(0f, depth * 1.5f), size, CornerRadius(corner))
    drawRoundRect(
        Brush.verticalGradient(listOf(darker(color, 0.25f), darker(color, 0.55f)), topLeft.y + size.height - corner, topLeft.y + size.height + depth),
        topLeft + Offset(0f, depth),
        size,
        CornerRadius(corner),
    )
}

/**
 * The side and shadow of a round piece of height [h] standing on [at]. Returns where its top face
 * is: draw the face there.
 */
internal fun DrawScope.pieceSide(at: Offset, r: Float, color: Color, h: Float): Offset {
    drawCircle(Color.Black.copy(alpha = 0.26f), r * 1.04f, at + Offset(r * 0.1f, r * 0.14f))
    val side = darker(color, 0.38f)
    drawCircle(side, r, at)
    drawRect(
        Brush.horizontalGradient(listOf(darker(color, 0.5f), darker(color, 0.22f), darker(color, 0.5f)), at.x - r, at.x + r),
        Offset(at.x - r, at.y - h),
        Size(r * 2, h),
    )
    return at - Offset(0f, h)
}
