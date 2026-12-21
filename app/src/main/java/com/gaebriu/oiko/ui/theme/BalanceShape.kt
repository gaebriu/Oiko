/*
 * The polygon definitions below are copied from androidx.compose.material3.MaterialShapes
 * (Material 3 1.5.0), Copyright 2024 The Android Open Source Project, Apache License 2.0.
 * Change: every rounded corner uses Oiko's 60% corner smoothing. Material 3 keeps these roundings
 * private, so the shapes cannot be re-smoothed any other way.
 */
package com.gaebriu.oiko.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.TransformResult
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** The shapes a balance can wear. [key] is what the database stores, so it never changes. */
enum class BalanceShape(val key: String, build: () -> RoundedPolygon) {
    Circle("circle", { RoundedPolygon.circle(numVertices = 10) }),
    Square("square", { RoundedPolygon.rectangle(width = 1f, height = 1f, rounding = r(.3f)) }),
    Slanted("slanted", {
        custom(listOf(P(0.926f, 0.970f, 0.189f), P(-0.021f, 0.967f, 0.187f)), 2)
    }),
    Arch("arch", {
        RoundedPolygon(numVertices = 4, perVertexRounding = listOf(r(1f), r(1f), r(.2f), r(.2f)))
            .transformed(rotate(-135f))
    }),
    Pill("pill", {
        custom(listOf(P(0.961f, 0.039f, 0.426f), P(1.001f, 0.428f), P(1.000f, 0.609f, 1f)), 2, mirroring = true)
    }),
    Oval("oval", {
        RoundedPolygon.circle().transformed(Matrix().apply { scale(1f, 0.64f) }).transformed(rotate(-45f))
    }),
    Diamond("diamond", {
        custom(listOf(P(0.500f, 1.096f, 0.151f), P(0.040f, 0.500f, 0.159f)), 2)
    }),
    Gem("gem", {
        custom(
            listOf(P(0.499f, 1.023f, 0.241f), P(-0.005f, 0.792f, 0.208f), P(0.073f, 0.258f, 0.228f), P(0.433f, -0.000f, 0.491f)),
            1, mirroring = true,
        )
    }),
    Pentagon("pentagon", {
        custom(listOf(P(0.500f, -0.009f, 0.172f), P(1.030f, 0.365f, 0.164f), P(0.828f, 0.970f, 0.169f)), 1, mirroring = true)
    }),
    Sunny("sunny", { RoundedPolygon.star(numVerticesPerRadius = 8, innerRadius = .8f, rounding = r(.15f)) }),
    Cookie4("cookie4", { custom(listOf(P(1.237f, 1.236f, 0.258f), P(0.500f, 0.918f, 0.233f)), 4) }),
    Cookie6("cookie6", { custom(listOf(P(0.723f, 0.884f, 0.394f), P(0.500f, 1.099f, 0.398f)), 6) }),
    Clover4("clover4", { custom(listOf(P(0.500f, 0.074f), P(0.725f, -0.099f, 0.476f)), 4, mirroring = true) }),
    Flower("flower", {
        custom(listOf(P(0.370f, 0.187f), P(0.416f, 0.049f, 0.381f), P(0.479f, 0.001f, 0.095f)), 8, mirroring = true)
    }),
    Puffy("puffy", {
        custom(
            listOf(
                P(0.500f, 0.053f), P(0.545f, -0.040f, 0.405f), P(0.670f, -0.035f, 0.426f), P(0.717f, 0.066f, 0.574f),
                P(0.722f, 0.128f), P(0.777f, 0.002f, 0.360f), P(0.914f, 0.149f, 0.660f), P(0.926f, 0.289f, 0.660f),
                P(0.881f, 0.346f), P(0.940f, 0.344f, 0.126f), P(1.003f, 0.437f, 0.255f),
            ),
            2, mirroring = true,
        ).transformed(Matrix().apply { scale(1f, 0.742f) })
    }),
    Ghostish("ghostish", {
        custom(
            listOf(P(0.500f, 0f, 1f), P(1f, 0f, 1f), P(1f, 1.140f, 0.254f), P(0.575f, 0.906f, 0.253f)),
            1, mirroring = true,
        )
    }),

    /** Not offered for balances: the seal shown when a goal reaches its target. */
    SoftBurst("softburst", { custom(listOf(P(0.193f, 0.277f, 0.053f), P(0.176f, 0.055f, 0.053f)), 10) });

    val polygon: RoundedPolygon by lazy { build().normalized() }

    companion object {
        val choices = entries.filter { it != SoftBurst }
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: Circle
    }
}

private fun r(radius: Float) = CornerRounding(radius, Smoothing)

private class P(x: Float, y: Float, radius: Float = 0f) {
    val o = Offset(x, y)
    val r = if (radius == 0f) CornerRounding.Unrounded else r(radius)
}

private fun rotate(degrees: Float) = Matrix().apply { rotateZ(degrees) }

private fun RoundedPolygon.transformed(m: Matrix) = transformed { x, y ->
    val p = m.map(Offset(x, y))
    TransformResult(p.x, p.y)
}

private fun Float.toRadians() = this / 180f * PI.toFloat()

private fun Offset.angleDegrees() = atan2(y, x) * 180f / PI.toFloat()

private fun Offset.rotateDegrees(angle: Float, center: Offset): Offset {
    val a = angle.toRadians()
    val off = this - center
    return Offset(off.x * cos(a) - off.y * sin(a), off.x * sin(a) + off.y * cos(a)) + center
}

private fun repeatPoints(points: List<P>, reps: Int, center: Offset, mirroring: Boolean): List<Pair<Offset, CornerRounding>> =
    if (mirroring) buildList {
        val angles = points.map { (it.o - center).angleDegrees() }
        val distances = points.map { (it.o - center).getDistance() }
        val actualReps = reps * 2
        val sectionAngle = 360f / actualReps
        repeat(actualReps) {
            for (index in points.indices) {
                val i = if (it % 2 == 0) index else points.lastIndex - index
                if (i > 0 || it % 2 == 0) {
                    val a = (sectionAngle * it +
                        if (it % 2 == 0) angles[i] else sectionAngle - angles[i] + 2 * angles[0]).toRadians()
                    add(Offset(cos(a), sin(a)) * distances[i] + center to points[i].r)
                }
            }
        }
    } else {
        (0 until points.size * reps).map {
            val p = points[it % points.size]
            p.o.rotateDegrees((it / points.size) * 360f / reps, center) to p.r
        }
    }

private fun custom(points: List<P>, reps: Int, mirroring: Boolean = false): RoundedPolygon {
    val center = Offset(0.5f, 0.5f)
    val actual = repeatPoints(points, reps, center, mirroring)
    return RoundedPolygon(
        vertices = FloatArray(actual.size * 2) { ix -> actual[ix / 2].first.let { if (ix % 2 == 0) it.x else it.y } },
        perVertexRounding = actual.map { it.second },
        centerX = center.x,
        centerY = center.y,
    )
}
