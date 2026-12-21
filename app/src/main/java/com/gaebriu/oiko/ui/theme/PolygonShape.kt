package com.gaebriu.oiko.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/** A normalized RoundedPolygon (0..1 on both axes) stretched over the composable's size. */
class PolygonShape(private val polygon: RoundedPolygon) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(polygon.cubics.toPath().scaled(size))

    override fun equals(other: Any?) = other is PolygonShape && other.polygon == polygon
    override fun hashCode() = polygon.hashCode()
}

/** The path of [morph] at [progress], stretched over [size]. */
fun Morph.path(progress: Float, size: Size): Path = asCubics(progress).toPath().scaled(size)

fun List<Cubic>.toPath(path: Path = Path()): Path {
    path.rewind()
    path.moveTo(first().anchor0X, first().anchor0Y)
    for (c in this) path.cubicTo(c.control0X, c.control0Y, c.control1X, c.control1Y, c.anchor1X, c.anchor1Y)
    path.close()
    return path
}

private fun Path.scaled(size: Size): Path = apply { transform(Matrix().apply { scale(size.width, size.height) }) }
