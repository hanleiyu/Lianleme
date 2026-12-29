package com.lianleme.app.ui.figure

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.hypot

private val WallTop = Color(0xFFF6EFE7)
private val WallBottom = Color(0xFFEBDFD2)
private val FloorTop = Color(0xFFDDBD9C)
private val FloorBottom = Color(0xFFCFA983)
private val Skirting = Color(0xFFFBF7F1)
private val Skin = Color(0xFFE9B99B)
private val Hair = Color(0xFF33251F)
private val Tee = Color(0xFF8FB3A0)
private val Leggings = Color(0xFF3A4350)
private val Shoe = Color(0xFFFFFFFF)
private val ShoeSole = Color(0xFFB9C0C8)
private val Iron = Color(0xFF1F2937)
private val Shade = Color(0xFF2B2A33)

/** [progress] is read during drawing only, so animating it never recomposes. */
@Composable
fun FigureCanvas(animation: PoseAnimation, modifier: Modifier = Modifier, progress: () -> Float) {
    Canvas(modifier) {
        val scale = maxOf(size.width / Skeleton.WIDTH, size.height / Skeleton.HEIGHT)
        drawRoom()
        withTransform({
            translate((size.width - Skeleton.WIDTH * scale) / 2, (size.height - Skeleton.HEIGHT * scale) / 2)
            scale(scale, scale, Offset.Zero)
        }) {
            drawFigure(animation, Skeleton.solve(animation, progress()))
        }
    }
}

private fun DrawScope.drawRoom() {
    val floorY = size.height * 0.76f
    drawRect(Brush.verticalGradient(listOf(WallTop, WallBottom), endY = floorY), size = Size(size.width, floorY))
    drawRect(
        Brush.verticalGradient(listOf(FloorTop, FloorBottom), startY = floorY, endY = size.height),
        topLeft = Offset(0f, floorY),
        size = Size(size.width, size.height - floorY),
    )
    val skirting = size.height * 0.014f
    drawRect(Skirting, topLeft = Offset(0f, floorY - skirting), size = Size(size.width, skirting))
}

private fun DrawScope.drawFigure(animation: PoseAnimation, j: Joints) {
    val side = animation.view == View.SIDE
    val feet = listOf(j.nearAnkle, j.farAnkle)
    val left = feet.minOf { it.x } - 24f
    val right = feet.maxOf { it.x } + 30f
    drawOval(Shade.copy(alpha = 0.14f), Offset(left, Skeleton.FLOOR - 5f), Size(right - left, 12f))

    if (side) {
        drawLeg(j.farHip, j.farKnee, j.farAnkle, j.heelLift, side = true, mirrored = false, dim = 0.3f)
        drawArm(j.farShoulder, j.farElbow, j.farHand, dim = 0.22f)
        if (animation.hands == Hands.EACH) drawDumbbell(animation.dumbbell, j.farElbow, j.farHand)
        limb(j.shoulder.towards(j.hip, 5f), 17f, j.hip, 16.5f, Tee)
        drawHead(j, side = true)
        drawLeg(j.nearHip, j.nearKnee, j.nearAnkle, j.heelLift, side = true, mirrored = false)
    } else {
        drawLeg(j.farHip, j.farKnee, j.farAnkle, j.heelLift, side = false, mirrored = true)
        drawLeg(j.nearHip, j.nearKnee, j.nearAnkle, j.heelLift, side = false, mirrored = false)
        drawFrontTorso(j)
        drawHead(j, side = false)
        drawArm(j.farShoulder, j.farElbow, j.farHand)
        if (animation.hands == Hands.EACH) drawDumbbell(animation.dumbbell, j.farElbow, j.farHand)
    }
    if (animation.hands == Hands.SHARED) drawDumbbell(animation.dumbbell, j.nearElbow, (j.nearHand + j.farHand) / 2f)
    drawArm(j.nearShoulder, j.nearElbow, j.nearHand)
    if (animation.hands != Hands.SHARED) drawDumbbell(animation.dumbbell, j.nearElbow, j.nearHand)
}

private fun DrawScope.drawFrontTorso(j: Joints) {
    val down = (j.hip - j.shoulder) / 82f
    val across = Offset(down.y, -down.x)
    fun at(along: Float, sideways: Float) = j.shoulder + down * along + across * sideways
    val half = (hypot(j.nearShoulder.x - j.farShoulder.x, j.nearShoulder.y - j.farShoulder.y) / 2) + 5f
    val lift = (j.shoulder.y - (j.nearShoulder.y + j.farShoulder.y) / 2) * 0.8f
    val path = Path().apply {
        moveTo(at(-8f - lift, -9f))
        curveTo(at(-7f - lift, -half * 0.7f), at(-5f - lift, -half), at(8f - lift, -half))
        curveTo(at(34f, -half * 0.8f), at(44f, -17f), at(56f, -17f))
        curveTo(at(68f, -18f), at(78f, -23f), at(90f, -23f))
        lineTo(at(90f, 23f))
        curveTo(at(78f, 23f), at(68f, 18f), at(56f, 17f))
        curveTo(at(44f, 17f), at(34f, half * 0.8f), at(8f - lift, half))
        curveTo(at(-5f - lift, half), at(-7f - lift, half * 0.7f), at(-8f - lift, 9f))
        close()
    }
    drawPath(path, Tee)
}

private fun DrawScope.drawHead(j: Joints, side: Boolean) {
    val up = (j.head - j.shoulder) / 37f
    val forward = Offset(-up.y, up.x)
    limb(j.shoulder + up * 2f, 7.5f, j.shoulder + up * 20f, 6.5f, lerp(Skin, Shade, 0.1f))
    if (side) {
        drawCircle(Hair, 9f, j.head - forward * 19f + up * 7f)
        drawCircle(Hair, 19f, j.head - forward * 2f + up * 2f)
        drawFace(j.head + forward * 5f - up * 1f)
    } else {
        drawCircle(Hair, 8.5f, j.head + up * 22f)
        drawCircle(Hair, 19.5f, j.head + up * 1f)
        drawFace(j.head - up * 3.5f)
    }
}

private fun DrawScope.drawFace(center: Offset) {
    drawOval(Skin, center - Offset(14f, 15.5f), Size(28f, 31f))
}

private fun DrawScope.drawLeg(
    hip: Offset,
    knee: Offset,
    ankle: Offset,
    heelLift: Float,
    side: Boolean,
    mirrored: Boolean,
    dim: Float = 0f,
) {
    val fabric = lerp(Leggings, Color.Black, dim)
    // Side-view feet follow the shin once it tips over, as in a lunge's back leg.
    val tilt = if (side) {
        val lean = (ankle.x - knee.x) / 62f
        if (lean < -0.5f) (-lean - 0.35f) * 95f else heelLift * 1.7f
    } else {
        0f
    }
    rotate(tilt, ankle) {
        val shoe = lerp(Shoe, Shade, dim * 0.5f)
        if (side) {
            drawRoundRect(shoe, ankle + Offset(-9f, -4f), Size(33f, 12f), CornerRadius(6f))
            drawRoundRect(ShoeSole, ankle + Offset(-9f, 5f), Size(33f, 3.5f), CornerRadius(2f))
        } else {
            val x = if (mirrored) -15f else -8f
            drawRoundRect(shoe, ankle + Offset(x, -4f), Size(23f, 12f), CornerRadius(6f))
            drawRoundRect(ShoeSole, ankle + Offset(x, 5f), Size(23f, 3.5f), CornerRadius(2f))
        }
    }
    limb(knee, 10f, ankle, 6.5f, fabric)
    limb(hip, 15.5f, knee, 10f, fabric)
}

private fun DrawScope.drawArm(shoulder: Offset, elbow: Offset, hand: Offset, dim: Float = 0f) {
    val skin = lerp(Skin, Shade, dim)
    limb(elbow, 6f, hand, 5f, skin)
    limb(shoulder, 7.5f, elbow, 6f, skin)
    drawCircle(skin, 6f, hand)
    limb(shoulder, 10.5f, shoulder + (elbow - shoulder) * 0.42f, 9.5f, lerp(lerp(Tee, Shade, 0.08f), Shade, dim))
}

private fun DrawScope.drawDumbbell(style: Dumbbell, elbow: Offset, hand: Offset) {
    when (style) {
        Dumbbell.END_ON -> {
            drawCircle(Iron, 10.5f, hand)
            drawCircle(Color(0xFF4B5563), 5.5f, hand)
        }
        Dumbbell.LEVEL -> drawBar(hand, 0f)
        Dumbbell.UPRIGHT -> drawBar(hand, 90f)
    }
}

private fun DrawScope.drawBar(center: Offset, degrees: Float) = rotate(degrees, center) {
    drawRoundRect(Color(0xFF6B7280), center - Offset(15f, 2.5f), Size(30f, 5f), CornerRadius(2f))
    drawRoundRect(Iron, center - Offset(20f, 8.5f), Size(11f, 17f), CornerRadius(3.5f))
    drawRoundRect(Iron, center + Offset(9f, -8.5f), Size(11f, 17f), CornerRadius(3.5f))
}

/** A tapered capsule. */
private fun DrawScope.limb(from: Offset, fromRadius: Float, to: Offset, toRadius: Float, color: Color) {
    val delta = to - from
    val length = hypot(delta.x, delta.y)
    drawCircle(color, fromRadius, from)
    drawCircle(color, toRadius, to)
    if (length < 0.5f) return
    val normal = Offset(-delta.y, delta.x) / length
    drawPath(
        Path().apply {
            moveTo(from + normal * fromRadius)
            lineTo(to + normal * toRadius)
            lineTo(to - normal * toRadius)
            lineTo(from - normal * fromRadius)
            close()
        },
        color,
    )
}

private fun Offset.towards(other: Offset, distance: Float): Offset {
    val delta = other - this
    return this + delta * (distance / hypot(delta.x, delta.y).coerceAtLeast(1f))
}

private fun Path.moveTo(p: Offset) = moveTo(p.x, p.y)
private fun Path.lineTo(p: Offset) = lineTo(p.x, p.y)
private fun Path.curveTo(a: Offset, b: Offset, c: Offset) = cubicTo(a.x, a.y, b.x, b.y, c.x, c.y)
