package com.lianleme.app.ui.figure

import com.lianleme.app.ui.figure.Arm.Angles
import com.lianleme.app.ui.figure.Arm.Reach

/** Two keyframes per dumbbell exercise for the drawing shown when its photo frames are missing. */
object PoseLibrary {
    private val hang = Angles(4f, 8f)
    private val stand = Leg(0f, 0f)
    private val shoulderWidth = Leg(7f, 4f)
    private val soft = Leg(10f, -8f)
    private val gobletSide = Angles(28f, 142f)
    private val gobletFront = Reach(0f, 30f)
    private val squat = Leg(84f, -26f)

    private val standing = Pose(near = hang)
    private val standingFront = Pose(near = hang, nearLeg = shoulderWidth)

    private val animations: Map<String, PoseAnimation> = mapOf(
        "lateral_raise" to front(standingFront, standingFront.copy(near = Angles(86f, 88f), far = Angles(86f, 88f))),
        "shoulder_press" to front(
            standingFront.copy(near = Angles(78f, 172f), far = Angles(78f, 172f)),
            standingFront.copy(near = Angles(160f, 176f), far = Angles(160f, 176f)),
        ),
        "front_raise" to side(standing, standing.copy(near = Angles(88f, 90f), far = Angles(82f, 84f)), Dumbbell.END_ON),
        "reverse_fly" to side(
            Pose(near = Angles(-4f, 6f), far = Angles(12f, 16f), torso = 62f, nearLeg = Leg(16f, -10f), hipX = -26f),
            Pose(near = Angles(-78f, -84f), far = Angles(98f, 104f), torso = 62f, nearLeg = Leg(16f, -10f), hipX = -26f),
            Dumbbell.END_ON,
        ),
        "rear_delt_row" to side(
            Pose(near = Angles(0f, 0f), far = Angles(10f, 8f), torso = 58f, nearLeg = Leg(18f, -12f), hipX = -26f),
            Pose(near = Angles(-96f, 2f), far = Angles(72f, -4f), torso = 58f, nearLeg = Leg(18f, -12f), hipX = -26f),
            Dumbbell.END_ON,
        ),
        "gorilla_row" to side(
            Pose(near = Angles(-112f, -8f), far = Angles(10f, 4f), torso = 70f, nearLeg = Leg(48f, -30f), farLeg = Leg(24f, -34f), hipX = -28f),
            Pose(near = Angles(-2f, 2f), far = Angles(-104f, -4f), torso = 70f, nearLeg = Leg(48f, -30f), farLeg = Leg(24f, -34f), hipX = -28f),
        ),
        "dumbbell_shrug" to front(standingFront, standingFront.copy(shrug = 13f)),

        "dumbbell_curl" to side(standing, standing.copy(near = Angles(6f, 142f), far = Angles(12f, 136f)), Dumbbell.END_ON),
        "hammer_curl" to side(standing, standing.copy(near = Angles(4f, 128f), far = Angles(10f, 122f)), Dumbbell.UPRIGHT),
        "reverse_curl" to side(standing, standing.copy(near = Angles(2f, 104f), far = Angles(8f, 98f)), Dumbbell.END_ON),
        "triceps_extension" to side(
            Pose(near = Angles(176f, 182f)),
            Pose(near = Angles(166f, 316f)),
            Dumbbell.UPRIGHT,
            Hands.SHARED,
        ),
        "tricep_kickback" to side(
            Pose(near = Angles(-66f, 14f), torso = 56f, nearLeg = Leg(18f, -12f), hipX = -20f),
            Pose(near = Angles(-66f, -78f), torso = 56f, nearLeg = Leg(18f, -12f), hipX = -20f),
        ),

        "goblet_squat" to side(
            Pose(near = gobletSide),
            Pose(near = gobletSide, nearLeg = squat, torso = 26f, hipX = -28f),
            Dumbbell.UPRIGHT,
            Hands.SHARED,
        ),
        "dumbbell_squat" to side(
            standing,
            Pose(near = Angles(2f, 4f), nearLeg = squat, torso = 32f, hipX = -28f),
        ),
        "sumo_squat" to front(
            Pose(near = Reach(0f, 78f), nearLeg = Leg(26f, 18f)),
            Pose(near = Reach(0f, 78f), nearLeg = Leg(70f, -2f)),
            Dumbbell.UPRIGHT,
            Hands.SHARED,
        ),
        "reverse_lunge" to side(
            standing,
            Pose(near = hang, nearLeg = Leg(80f, -4f), farLeg = Leg(-12f, -84f), torso = 6f, hipX = -6f),
        ),
        "split_squat" to side(
            Pose(near = hang, nearLeg = Leg(27f, 4f), farLeg = Leg(-20f, -36f), torso = 2f),
            Pose(near = hang, nearLeg = Leg(74f, -4f), farLeg = Leg(-16f, -76f), torso = 6f),
        ),
        "lateral_lunge" to front(
            Pose(near = gobletFront, nearLeg = Leg(3f, 2f)),
            Pose(near = gobletFront, nearLeg = Leg(66f, -10f), farLeg = Leg(45f, 46f), torso = 10f, hipX = 8f),
            Dumbbell.UPRIGHT,
            Hands.SHARED,
        ),
        "romanian_deadlift" to side(
            Pose(near = Angles(8f, 14f), nearLeg = soft),
            Pose(near = Angles(-2f, 2f), nearLeg = Leg(20f, -10f), torso = 72f, hipX = -34f),
        ),
        "single_leg_deadlift" to side(
            Pose(near = Angles(8f, 12f), nearLeg = Leg(6f, -4f), farLeg = Leg(-8f, -22f)),
            Pose(near = Angles(0f, 2f), nearLeg = Leg(10f, -8f), farLeg = Leg(-78f, -80f), torso = 72f),
        ),
        "calf_raise" to side(standing, standing.copy(heelLift = 16f)),

        "side_bend" to front(
            Pose(near = Angles(2f, 2f), far = Angles(44f, -58f), nearLeg = shoulderWidth, torso = 24f),
            Pose(near = Angles(2f, 2f), far = Angles(40f, -56f), nearLeg = shoulderWidth, torso = -6f),
            hands = Hands.NEAR_ONLY,
        ),
        "wood_chopper" to front(
            Pose(near = Reach(-46f, -62f), nearLeg = Leg(17f, 12f), torso = -4f),
            Pose(near = Reach(52f, 66f), nearLeg = Leg(24f, 4f), farLeg = Leg(20f, 14f), torso = 12f),
            hands = Hands.SHARED,
        ),
        "dumbbell_thruster" to side(
            Pose(near = Angles(44f, 164f), nearLeg = squat, torso = 22f, hipX = -28f),
            Pose(near = Angles(174f, 180f), nearLeg = stand),
            Dumbbell.END_ON,
        ),
        "dumbbell_halo" to front(
            Pose(near = Reach(-40f, -44f), nearLeg = shoulderWidth),
            Pose(near = Reach(40f, -44f), nearLeg = shoulderWidth),
            Dumbbell.UPRIGHT,
            Hands.SHARED,
        ),
        "standing_twist" to front(
            Pose(near = Reach(-58f, 44f), nearLeg = Leg(9f, 6f), shoulderScale = 0.78f),
            Pose(near = Reach(58f, 44f), nearLeg = Leg(9f, 6f), shoulderScale = 0.78f),
            hands = Hands.SHARED,
        ),
    )

    val ids: Set<String> get() = animations.keys

    operator fun get(exerciseId: String): PoseAnimation? = animations[exerciseId]

    private fun front(start: Pose, end: Pose, dumbbell: Dumbbell = Dumbbell.LEVEL, hands: Hands = Hands.EACH) =
        PoseAnimation(View.FRONT, start, end, dumbbell, hands)

    private fun side(start: Pose, end: Pose, dumbbell: Dumbbell = Dumbbell.LEVEL, hands: Hands = Hands.EACH) =
        PoseAnimation(View.SIDE, start, end, dumbbell, hands)
}
