package com.lianleme.app.ui.figure

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Angles are absolute degrees: 0 points down, 90 points forward (side view) or outward
 * (front view), 180 points up. "Near" is the limb closest to the viewer in the side view and the
 * viewer's right limb in the front view.
 */
sealed interface Arm {
    data class Angles(val upper: Float, val fore: Float) : Arm

    /** Places the hand relative to the middle of the shoulders and solves the elbow. */
    data class Reach(val x: Float, val y: Float) : Arm
}

data class Leg(val thigh: Float, val shin: Float)

data class Pose(
    val near: Arm,
    val far: Arm = near,
    val nearLeg: Leg = Leg(0f, 0f),
    val farLeg: Leg = nearLeg,
    val torso: Float = 0f,
    val hipX: Float = 0f,
    val shrug: Float = 0f,
    val heelLift: Float = 0f,
    val shoulderScale: Float = 1f,
)

enum class View { FRONT, SIDE }

enum class Dumbbell { END_ON, LEVEL, UPRIGHT }

data class PoseAnimation(
    val view: View,
    val start: Pose,
    val end: Pose,
    val dumbbell: Dumbbell = Dumbbell.LEVEL,
    val hands: Hands = Hands.EACH,
)

enum class Hands { EACH, SHARED, NEAR_ONLY }

/** Joint positions in the 300 x 400 figure space, feet resting on the floor line. */
data class Joints(
    val head: Offset,
    val shoulder: Offset,
    val hip: Offset,
    val nearShoulder: Offset,
    val farShoulder: Offset,
    val nearElbow: Offset,
    val farElbow: Offset,
    val nearHand: Offset,
    val farHand: Offset,
    val nearHip: Offset,
    val farHip: Offset,
    val nearKnee: Offset,
    val farKnee: Offset,
    val nearAnkle: Offset,
    val farAnkle: Offset,
    val heelLift: Float,
)

object Skeleton {
    const val WIDTH = 300f
    const val HEIGHT = 400f
    const val FLOOR = 346f
    private const val TORSO = 82f
    private const val UPPER_ARM = 41f
    private const val FOREARM = 39f
    private const val THIGH = 65f
    private const val SHIN = 62f
    private const val HEAD = 37f

    fun solve(animation: PoseAnimation, t: Float): Joints {
        val a = animation.start
        val b = animation.end
        val front = animation.view == View.FRONT
        val torso = lerp(a.torso, b.torso, t)
        val hip = Offset(WIDTH / 2 + lerp(a.hipX, b.hipX, t), 0f)
        val shoulder = hip + polar(180f - torso, TORSO)
        val shrug = Offset(0f, -lerp(a.shrug, b.shrug, t))
        val halfShoulders = if (front) 25f * lerp(a.shoulderScale, b.shoulderScale, t) else 0f
        val halfHips = if (front) 12f else 0f
        val across = polar(90f - torso, 1f)
        val nearShoulder = shoulder + across * halfShoulders + shrug
        val farShoulder = shoulder - across * halfShoulders + shrug
        val farSign = if (front) -1f else 1f

        val (nearElbow, nearHand) = arm(a.near, b.near, t, nearShoulder, shoulder, 1f, front)
        val (farElbow, farHand) = arm(a.far, b.far, t, farShoulder, shoulder, farSign, front)
        val nearHip = hip + Offset(halfHips, 0f)
        val farHip = hip - Offset(halfHips, 0f)
        val (nearKnee, nearAnkle) = leg(a.nearLeg, b.nearLeg, t, nearHip, 1f)
        val (farKnee, farAnkle) = leg(a.farLeg, b.farLeg, t, farHip, farSign)

        val heel = lerp(a.heelLift, b.heelLift, t)
        val drop = Offset(0f, FLOOR - 8f - heel - maxOf(nearAnkle.y, farAnkle.y))
        return Joints(
            head = shoulder + polar(180f - torso, HEAD) + drop,
            shoulder = shoulder + drop,
            hip = hip + drop,
            nearShoulder = nearShoulder + drop,
            farShoulder = farShoulder + drop,
            nearElbow = nearElbow + drop,
            farElbow = farElbow + drop,
            nearHand = nearHand + drop,
            farHand = farHand + drop,
            nearHip = nearHip + drop,
            farHip = farHip + drop,
            nearKnee = nearKnee + drop,
            farKnee = farKnee + drop,
            nearAnkle = nearAnkle + drop,
            farAnkle = farAnkle + drop,
            heelLift = heel,
        )
    }

    private fun leg(a: Leg, b: Leg, t: Float, hip: Offset, sign: Float): Pair<Offset, Offset> {
        val knee = hip + polar(sign * lerp(a.thigh, b.thigh, t), THIGH)
        return knee to knee + polar(sign * lerp(a.shin, b.shin, t), SHIN)
    }

    private fun arm(
        a: Arm,
        b: Arm,
        t: Float,
        shoulder: Offset,
        middle: Offset,
        sign: Float,
        front: Boolean,
    ): Pair<Offset, Offset> = when {
        a is Arm.Angles && b is Arm.Angles -> {
            val elbow = shoulder + polar(sign * lerp(a.upper, b.upper, t), UPPER_ARM)
            elbow to elbow + polar(sign * lerp(a.fore, b.fore, t), FOREARM)
        }
        a is Arm.Reach && b is Arm.Reach -> {
            val hand = middle + Offset(lerp(a.x, b.x, t), lerp(a.y, b.y, t))
            reach(shoulder, hand, if (front) -sign else 1f)
        }
        else -> error("Both keyframes of an arm must use the same kind of pose")
    }

    private fun reach(shoulder: Offset, target: Offset, bend: Float): Pair<Offset, Offset> {
        val delta = target - shoulder
        val distance = hypot(delta.x, delta.y).coerceIn(12f, UPPER_ARM + FOREARM - 0.5f)
        val direction = atan2(delta.x, delta.y)
        val cosine = (UPPER_ARM * UPPER_ARM + distance * distance - FOREARM * FOREARM) / (2 * UPPER_ARM * distance)
        val elbowAngle = direction - bend * acos(cosine.coerceIn(-1f, 1f))
        val elbow = shoulder + Offset(sin(elbowAngle), cos(elbowAngle)) * UPPER_ARM
        val hand = shoulder + Offset(sin(direction), cos(direction)) * distance
        return elbow to hand
    }

    private fun polar(degrees: Float, length: Float): Offset {
        val radians = (degrees * PI / 180).toFloat()
        return Offset(sin(radians), cos(radians)) * length
    }
}
