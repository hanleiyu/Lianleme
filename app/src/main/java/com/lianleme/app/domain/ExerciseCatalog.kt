package com.lianleme.app.domain

import com.lianleme.app.domain.Category.ARMS
import com.lianleme.app.domain.Category.CORE
import com.lianleme.app.domain.Category.LOWER
import com.lianleme.app.domain.Category.SHOULDER_BACK

/**
 * 26 dumbbell and 18 flat band exercises, all standing. Ids double as asset folder names under
 * `assets/exercises/`, so renaming one also means renaming its folder and migrating progress.
 */
object ExerciseCatalog {
    private val dumbbells = listOf(
        ExerciseInfo("lateral_raise", "哑铃侧平举", SHOULDER_BACK, "双脚与肩同宽站直，哑铃垂在大腿两侧", "双臂向两侧平举至肩高，慢放"),
        ExerciseInfo("shoulder_press", "站姿哑铃推举", SHOULDER_BACK, "收紧腹部站直，哑铃举到耳朵两侧", "向上推到手臂伸直，慢放回耳侧"),
        ExerciseInfo("front_raise", "哑铃前平举", SHOULDER_BACK, "双脚与肩同宽站直，哑铃放在大腿前", "双臂向前抬到肩高，慢放"),
        ExerciseInfo("reverse_fly", "俯身反向飞鸟", SHOULDER_BACK, "屈髋俯身背部挺直，哑铃垂在胸口下方", "双臂向两侧打开，夹紧肩胛"),
        ExerciseInfo("rear_delt_row", "俯身后束划船", SHOULDER_BACK, "屈髋俯身背部挺直，双臂自然下垂", "手肘向外上方拉，拉到与肩同高"),
        ExerciseInfo("gorilla_row", "猩猩划船", SHOULDER_BACK, "双脚宽站屈髋俯身，哑铃垂在小腿前", "左右手交替上拉到腰侧，躯干别转"),
        ExerciseInfo("dumbbell_shrug", "哑铃耸肩", SHOULDER_BACK, "双脚与肩同宽站直，哑铃垂在身体两侧", "双肩垂直耸向耳朵，停一秒慢放"),

        ExerciseInfo("dumbbell_curl", "站姿哑铃弯举", ARMS, "站直，手肘贴紧身体，掌心朝前", "弯起哑铃到肩前，手肘别晃"),
        ExerciseInfo("hammer_curl", "锤式弯举", ARMS, "站直，手肘贴紧身体，掌心相对", "拇指朝上弯起到肩前，慢放"),
        ExerciseInfo("reverse_curl", "反握弯举", ARMS, "站直，手肘贴紧身体，掌心朝后", "手背朝上弯起到胸前，慢放"),
        ExerciseInfo("triceps_extension", "站姿颈后臂屈伸", ARMS, "站直，双手托住一只哑铃举过头顶", "手肘朝前弯到颈后，再向上伸直"),
        ExerciseInfo("tricep_kickback", "俯身臂屈伸", ARMS, "屈髋俯身，上臂夹紧身体与地面平行", "小臂向后伸直，停一秒慢收"),

        ExerciseInfo("goblet_squat", "高脚杯深蹲", LOWER, "双脚略宽于肩，双手把哑铃托在胸前", "屁股向后坐到大腿平行，再站起"),
        ExerciseInfo("dumbbell_squat", "哑铃深蹲", LOWER, "双脚与肩同宽，哑铃垂在身体两侧", "挺胸下蹲到大腿平行，再站起"),
        ExerciseInfo("sumo_squat", "哑铃相扑深蹲", LOWER, "双脚宽站脚尖外展，哑铃垂在两腿中间", "膝盖对准脚尖下蹲，夹臀站起"),
        ExerciseInfo("reverse_lunge", "哑铃后撤弓步", LOWER, "双脚并拢站直，哑铃垂在身体两侧", "一脚后撤下蹲，前脚跟发力站起", true),
        ExerciseInfo("split_squat", "哑铃分腿蹲", LOWER, "一脚在前一脚在后站稳，后脚跟抬起", "垂直向下蹲，后膝接近地面再起", true),
        ExerciseInfo("lateral_lunge", "高脚杯侧弓步", LOWER, "双脚并拢站直，双手把哑铃托在胸前", "向侧面跨一大步坐下，再蹬回来", true),
        ExerciseInfo("romanian_deadlift", "哑铃罗马尼亚硬拉", LOWER, "双脚与髋同宽，哑铃放在大腿前", "屁股向后推，哑铃贴腿滑到小腿"),
        ExerciseInfo("single_leg_deadlift", "单腿硬拉", LOWER, "单脚站稳膝盖微弯，哑铃垂在大腿前", "身体前倾后腿抬起，成一条直线", true),
        ExerciseInfo("calf_raise", "哑铃提踵", LOWER, "双脚与髋同宽站直，哑铃垂在身体两侧", "踮到最高停一秒，慢慢放下"),

        ExerciseInfo("side_bend", "单手哑铃侧屈", CORE, "双脚与肩同宽，单手持哑铃垂在体侧", "向哑铃一侧弯腰，侧腹发力拉回", true),
        ExerciseInfo("wood_chopper", "站姿斜向劈砍", CORE, "双脚宽站，双手握哑铃举到一侧头顶", "斜向劈到另一侧膝外，转髋带动", true),
        ExerciseInfo("dumbbell_thruster", "哑铃火箭推", CORE, "双脚与肩同宽，哑铃架在双肩前方", "下蹲后站起，顺势把哑铃推过头顶"),
        ExerciseInfo("dumbbell_halo", "站姿哑铃绕头 (Halo)", CORE, "收紧腹部站直，双手握哑铃在额头前", "哑铃贴着头慢慢绕圈，身体别晃"),
        ExerciseInfo("standing_twist", "站姿哑铃转体", CORE, "双脚与肩同宽，双手把哑铃举在胸前", "收紧腹部左右转体，骨盆朝前"),
    )

    /** Written for a plain open-ended strip: no handles and no door anchor. */
    private val bands = listOf(
        band("band_pull_apart", "弹力带扩胸拉背", SHOULDER_BACK, "站直握住带子，双臂向前平举到肩高", "双手向两侧拉开，带子拉到胸前", GRIP_WIDTH),
        band("band_external_rotation", "弹力带站姿肩外旋", SHOULDER_BACK, "大臂夹紧身体，手肘弯 90 度握带", "小臂向外打开，手肘别离开腰侧", GRIP_WIDTH),
        band("band_overhead_pulldown", "弹力带过头下拉", SHOULDER_BACK, "双手握住带子，手臂伸直举过头顶", "边向两侧拉开，边下拉到胸口上方", GRIP_WIDTH),
        band("band_bent_over_row", "踩带俯身划船", SHOULDER_BACK, "双脚踩住带子，屈髋俯身，背部挺直", "手肘贴身向后拉，夹紧肩胛慢放", FOOT_WIDTH),
        band("band_lateral_raise", "踩带侧平举", SHOULDER_BACK, "双脚踩住带子，双手握两端垂在体侧", "双臂向两侧抬到肩高，慢放", FOOT_WIDTH),
        band("band_upright_row", "踩带直立划船", SHOULDER_BACK, "双脚踩住带子，双手在大腿前握紧", "手肘带动向上提到胸口，慢放", FOOT_WIDTH),

        band("band_bicep_curl", "踩带二头弯举", ARMS, "双脚踩住带子，手肘贴身，掌心朝前", "双手弯起到肩前，手肘别晃", FOOT_WIDTH),
        band("band_hammer_curl", "踩带锤式弯举", ARMS, "双脚踩住带子，手肘贴身，掌心相对", "拇指朝上弯起到肩前，慢放", FOOT_WIDTH),
        band("band_overhead_triceps", "踩带颈后臂屈伸", ARMS, "脚踩住带子一头，双手在颈后握紧", "大臂贴近耳朵，向上伸直手臂", GRIP_LENGTH),
        band("band_tricep_kickback", "踩带俯身臂屈伸", ARMS, "双脚踩住带子，屈髋俯身，夹紧大臂", "小臂向后伸直，停一秒慢收", GRIP_LENGTH),

        band("band_squat", "踩带深蹲", LOWER, "双脚与肩同宽踩住带子，双手握到肩前", "屁股向后坐到大腿平行，再站起", GRIP_LENGTH),
        band("band_rdl", "踩带罗马尼亚硬拉", LOWER, "双脚踩住带子，双手在大腿前握紧", "屁股向后推，背挺直，夹臀站起", GRIP_LENGTH),
        band("band_good_morning", "踩带早安式", LOWER, "双脚踩住带子，两端拉到肩上握紧", "膝盖微弯向前屈髋，夹臀站起", GRIP_LENGTH),
        band("band_split_squat", "踩带分腿蹲", LOWER, "前脚踩住带子，后脚撤步，双手握到肩前", "垂直向下蹲，后膝接近地面再起", GRIP_LENGTH, true),

        band("band_wood_chopper", "踩带斜上伐木", CORE, "一脚踩住带子，双手在同侧膝旁握紧", "转髋带动，斜向上拉到对侧头顶", GRIP_LENGTH, true),
        band("band_side_bend", "踩带站姿侧屈", CORE, "一脚踩住带子，同侧手握紧垂在体侧", "向另一侧弯腰拉长带子，慢慢回正", GRIP_LENGTH, true),
        band("band_standing_twist", "弹力带站姿转体", CORE, "双手拉紧带子，手臂平举在胸前", "收紧腹部左右转体，骨盆朝前", GRIP_WIDTH),
        band("band_overhead_side_bend", "过头拉带侧屈", CORE, "双手拉紧带子，手臂伸直举过头顶", "带子别松，向一侧弯腰再拉回", GRIP_WIDTH, true),
    )

    val all: List<ExerciseInfo> = (dumbbells + bands).map { it.copy(tempo = tempoFor(it.id)) }

    private val byId = all.associateBy { it.id }

    operator fun get(id: String): ExerciseInfo = byId.getValue(id)

    fun find(id: String?): ExerciseInfo? = byId[id]

    fun of(equipment: Equipment): List<ExerciseInfo> = all.filter { it.equipment == equipment }

    private fun tempoFor(id: String): ExerciseTempo = when (id) {
        "calf_raise", "dumbbell_shrug", "band_pull_apart",
        "band_external_rotation", "standing_twist", "band_standing_twist",
        -> ExerciseTempo.SHORT
        "goblet_squat", "dumbbell_squat", "sumo_squat", "reverse_lunge", "split_squat",
        "lateral_lunge", "romanian_deadlift", "dumbbell_thruster", "band_squat", "band_rdl",
        "band_good_morning", "band_split_squat",
        -> ExerciseTempo.LOWER
        "single_leg_deadlift", "dumbbell_halo" -> ExerciseTempo.BALANCE
        else -> ExerciseTempo.STANDARD
    }

    private fun band(
        id: String,
        name: String,
        category: Category,
        startCue: String,
        actionCue: String,
        tensionCue: String,
        isUnilateral: Boolean = false,
    ) = ExerciseInfo(id, name, category, startCue, actionCue, isUnilateral, Equipment.BAND, tensionCue)
}

private const val GRIP_WIDTH = "双手握近更重，握宽更轻"
private const val FOOT_WIDTH = "双脚踩宽更重，踩窄更轻"
private const val GRIP_LENGTH = "双手握短更重，握长更轻"
