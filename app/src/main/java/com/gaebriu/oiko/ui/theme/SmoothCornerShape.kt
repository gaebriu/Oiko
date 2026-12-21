package com.gaebriu.oiko.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon

/** Corner smoothing used everywhere in Oiko: 60%, the "squircle" look. */
const val Smoothing = 0.6f

/**
 * A rounded rectangle whose corners blend into the sides (corner smoothing), built with the same
 * graphics-shapes algorithm as the balance shapes and the app icon. Being a CornerBasedShape, it can
 * go straight into MaterialTheme.shapes, so every Material component picks it up.
 */
class SmoothCornerShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
    private val smoothing: Float = Smoothing,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {

    constructor(radius: Dp) : this(CornerSize(radius), CornerSize(radius), CornerSize(radius), CornerSize(radius))

    constructor(top: Dp, bottom: Dp) : this(CornerSize(top), CornerSize(top), CornerSize(bottom), CornerSize(bottom))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) =
        SmoothCornerShape(topStart, topEnd, bottomEnd, bottomStart, smoothing)

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        if (topStart + topEnd + bottomEnd + bottomStart == 0f) return Outline.Rectangle(size.toRect())
        val ltr = layoutDirection == LayoutDirection.Ltr
        val corners = listOf(
            if (ltr) topStart else topEnd,
            if (ltr) topEnd else topStart,
            if (ltr) bottomEnd else bottomStart,
            if (ltr) bottomStart else bottomEnd,
        ).map { CornerRounding(it, smoothing) }
        val polygon = RoundedPolygon(
            vertices = floatArrayOf(0f, 0f, size.width, 0f, size.width, size.height, 0f, size.height),
            perVertexRounding = corners,
        )
        return Outline.Generic(polygon.cubics.toPath())
    }

    override fun equals(other: Any?): Boolean =
        other is SmoothCornerShape && topStart == other.topStart && topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd && bottomStart == other.bottomStart && smoothing == other.smoothing

    override fun hashCode(): Int =
        ((((topStart.hashCode() * 31 + topEnd.hashCode()) * 31 + bottomEnd.hashCode()) * 31 +
            bottomStart.hashCode()) * 31) + smoothing.hashCode()

    override fun toString() = "SmoothCornerShape($topStart, $topEnd, $bottomEnd, $bottomStart, $smoothing)"
}

