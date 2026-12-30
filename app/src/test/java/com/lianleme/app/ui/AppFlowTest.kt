package com.lianleme.app.ui

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.lianleme.app.FakeClock
import com.lianleme.app.data.AppDatabase
import com.lianleme.app.data.SettingsStore
import com.lianleme.app.data.TrainingRepository
import com.lianleme.app.domain.AchievementTrack
import com.lianleme.app.domain.Category
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.domain.Graduation
import com.lianleme.app.domain.Unlock
import com.lianleme.app.domain.WorkoutGenerator
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.inMemoryDatabase
import com.lianleme.app.seedHistory
import com.lianleme.app.temporarySettings
import com.lianleme.app.ui.theme.LianlemeTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.random.Random

private const val FEEL_QUESTION = "这次练完感觉怎么样？"

/** Drives the real navigation, view models and database, and saves a screenshot of each screen. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalRoborazziApi::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xhdpi")
class AppFlowTest {
    @get:Rule
    val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 28)
    private val clock = FakeClock(today)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var repository: TrainingRepository
    private lateinit var viewModel: MainViewModel
    private var launchPreset by mutableStateOf<WorkoutPreset?>(null)
    private lateinit var hostView: View

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        settings = temporarySettings(CoroutineScope(SupervisorJob() + Dispatchers.IO))
        repository = TrainingRepository(db, clock, settings.settings.map { it.dumbbellWeightKg })
    }

    @After
    fun tearDown() = db.close()

    private fun launch(seeded: Boolean = true, today: LocalDate = this.today) {
        if (seeded) runBlocking { repository.seedHistory(clock, today) }
        viewModel = MainViewModel(repository, settings, scope, WorkoutGenerator(Random(7)))
        rule.setContent {
            hostView = LocalView.current.parent as View
            LianlemeTheme { AppRoot(viewModel, launchPreset) { launchPreset = null } }
        }
        waitForText("练了么")
    }

    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    /** Lets view-model coroutines run while waiting on something that is not on screen. */
    private fun waitFor(condition: () -> Boolean) = rule.waitUntil(10_000) {
        rule.waitForIdle()
        condition()
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun tap(text: String) = rule.onAllNodes(hasText(text) and hasClickAction()).onFirst().performClick()

    /** Every font size drawn inside the text, including per-span overrides. */
    private fun fontSizes(text: String): List<TextUnit> {
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val input = layouts.single().layoutInput
        return input.text.spanStyles.map { it.item.fontSize }.filter { it.isSpecified } + input.style.fontSize
    }

    private fun passTime(seconds: Long) {
        ShadowLooper.idleMainLooper(seconds, TimeUnit.SECONDS)
        rule.waitForIdle()
    }

    private fun showSystemBars(statusBar: Int, navigationBar: Int) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBar, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navigationBar))
            .build()
        rule.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(hostView, insets) }
        rule.waitForIdle()
    }

    private fun overview() = runBlocking { repository.overview.first() }

    private fun feelDialogIsOpen() = rule.onAllNodesWithText(FEEL_QUESTION).fetchSemanticsNodes().isNotEmpty()

    private fun answerFeel(choice: String) {
        waitForText(FEEL_QUESTION)
        tap(choice)
        tap("确认")
        waitFor { !feelDialogIsOpen() }
    }

    private fun skipFeel() {
        waitForText(FEEL_QUESTION)
        tap("先跳过")
        waitFor { !feelDialogIsOpen() }
    }

    private fun dismissCelebrations() {
        while (rule.onAllNodesWithText("收下徽章").fetchSemanticsNodes().isNotEmpty()) tap("收下徽章")
    }

    @Test
    fun `tabs show their screens`() {
        launch(today = LocalDate.of(2026, 12, 27))
        rule.onNodeWithText("居家力量 · 1.5kg").assertIsDisplayed()
        assertEquals("both counters use one font size throughout", 1, (fontSizes("2/3") + fontSizes("1/1")).distinct().size)
        shot("01_home")
        tap("动作库")
        waitForText("共 44 个")
        rule.onAllNodesWithText("加入")[0].performClick()
        waitForText("已选 1 个动作")
        shot("02_library")
        tap("手臂")
        waitForText("共 9 个")
        tap("统计")
        waitForText("今年力量累计 6 次")
        waitForText("今年游泳累计 12 次")
        assertEquals("tile and legend", 2, rule.onAllNodesWithText("力量").fetchSemanticsNodes().size)
        rule.onNodeWithContentDescription("周三 力量").assertExists()
        rule.onNodeWithText("哑铃").assertDoesNotExist()
        shot("07_stats")
        tap("成就")
        waitForText("已解锁")
        shot("08_achievements")
        tap("韧性")
        rule.onNodeWithText("累计开练").assertIsDisplayed()
        rule.onNodeWithText("肩背累计").assertDoesNotExist()
    }

    @Test
    fun `library keeps its place across details and tabs`() {
        launch()
        fun rowTops() = rule.onAllNodes(hasClickLabel("查看"), useUnmergedTree = true).fetchSemanticsNodes()
            // The list keeps a few recycled rows around off screen.
            .filter { it.layoutInfo.isPlaced }
            .associate { it.config[SemanticsActions.OnClick].label to it.positionInRoot.y }
        fun openDetailAndReturn() {
            rule.onAllNodes(hasClickLabel("查看"))[2].performClick()
            waitForText("单独练 1 组")
            rule.onNodeWithContentDescription("返回").performClick()
            waitForText("共 ")
            rule.waitForIdle()
        }

        tap("动作库")
        waitForText("共 44 个")
        val top = rowTops()
        rule.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(durationMillis = 400) }
        val scrolled = rowTops()
        assertTrue("the list moved", scrolled != top)
        openDetailAndReturn()
        assertEquals("back from a detail page", scrolled, rowTops())

        tap("统计")
        waitForText("本周记录")
        tap("动作库")
        waitForText("共 44 个")
        assertEquals("back from another tab", scrolled, rowTops())

        tap("下肢")
        waitForText("共 13 个")
        assertEquals("a new filter starts at the top", top.values.min(), rowTops().values.min())
        rule.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(durationMillis = 400) }
        val filtered = rowTops()
        openDetailAndReturn()
        waitForText("共 13 个")
        assertEquals("back to a filtered list", filtered, rowTops())

        rule.onAllNodesWithText("全部")[1].performClick()
        waitForText("共 44 个")
        assertEquals("clearing the filter starts at the top", top, rowTops())
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(43)
        val end = rowTops()
        openDetailAndReturn()
        assertEquals("back to the end of the list", end, rowTops())
    }

    @Test
    fun `both library filters combine and survive details and tabs`() {
        launch()
        tap("动作库")
        waitForText("共 44 个")
        tap("弹力带")
        waitForText("共 18 个")
        shot("02b_library_bands")
        tap("核心")
        waitForText("共 4 个")
        fun assertKept() {
            waitForText("共 4 个")
            rule.onNode(hasText("弹力带") and isSelectable()).assertIsSelected()
            rule.onNode(hasText("核心") and isSelectable()).assertIsSelected()
            rule.onNodeWithText("踩带斜上伐木").assertIsDisplayed()
        }
        rule.onNodeWithText("踩带斜上伐木").performClick()
        waitForText("单独练 1 组")
        rule.onNodeWithContentDescription("返回").performClick()
        assertKept()
        tap("统计")
        waitForText("本周记录")
        tap("动作库")
        assertKept()
        tap("哑铃")
        waitForText("共 5 个")
        rule.onNodeWithText("踩带斜上伐木").assertDoesNotExist()
    }

    @Test
    fun `band mode is remembered and trains bands only`() {
        launch()
        val before = overview()
        rule.onNode(hasText("哑铃") and isSelectable()).assertIsSelected()
        tap("弹力带")
        waitForText("居家力量 · 弹力带")
        waitFor { runBlocking { settings.settings.first().equipment } == Equipment.BAND }
        shot("01g_home_band")

        tap("开始训练 · 5 分钟")
        waitForText("今日跟练 · 5 分钟")
        fun assertBandsOnly() = assertTrue(
            viewModel.preview.value!!.plan.exerciseIds.all { ExerciseCatalog[it].equipment == Equipment.BAND },
        )
        assertBandsOnly()
        shot("04b_preview_band")
        tap("换一套")
        assertBandsOnly()
        rule.onAllNodesWithText("换一个").onFirst().performClick()
        assertBandsOnly()
        tap("手臂")
        waitFor { viewModel.preview.value!!.category == Category.ARMS }
        assertBandsOnly()

        tap("开始跟练")
        waitForText("准备开始")
        shot("05c_workout_band_ready")
        passTime(8)
        shot("05d_workout_band")
        passTime(400)
        waitForText("今日跟练完成 · 5 分钟")
        skipFeel()
        waitForText("弹力带累计 · Lv.1")
        dismissCelebrations()
        assertEquals(before.week.dumbbellCount + 1, overview().week.dumbbellCount)
        assertEquals(before.yearlyWorkouts + 1, overview().yearlyWorkouts)
        assertEquals(1, overview().totals.bandSessions)

        rule.onNodeWithText("再加一轮（+5 分钟）").performScrollTo().performClick()
        waitForText("准备开始")
        passTime(400)
        waitForText("今日跟练完成 · 10 分钟")
        skipFeel()
        dismissCelebrations()
        val session = overview().history.first()
        assertTrue(session.exercises.all { it.info.equipment == Equipment.BAND })
        tap("完成")
        waitForText("居家力量 · 弹力带")
        tap("成就")
        waitForText("弹力带累计")
        shot("08c_achievements_band")
        rule.onNodeWithText("弹力带累计").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `band details show no weight and graduate like dumbbells`() {
        launch()
        runBlocking { repository.setDuration("band_pull_apart", 60) }
        tap("弹力带")
        waitForText("居家力量 · 弹力带")
        tap("自由选动作")
        waitForText("共 18 个")
        rule.onNodeWithText("弹力带扩胸拉背").performClick()
        waitForText("单独练 1 组")
        waitFor { viewModel.state.value!!.exercise("band_pull_apart").progress.currentDurationSec == 60 }
        dismissCelebrations()
        rule.onNodeWithText("双手握近更重，握宽更轻").assertExists()
        waitFor { ExerciseFrames.cached("band_pull_apart", thumbnail = false) != null }
        val hasPhotos = ExerciseFrames.cached("band_pull_apart", thumbnail = false)!!.isNotEmpty()
        val (shown, hidden) = listOf("循环示范", "示范图准备中").let { if (hasPhotos) it else it.reversed() }
        waitForText(shown)
        rule.onNodeWithText(hidden).assertDoesNotExist()
        shot("03c_detail_band")
        rule.onNodeWithText("器械").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("抓距自调").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("弹力带 毕业进度").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("当前哑铃").assertDoesNotExist()
        rule.onNodeWithText("kg", substring = true).assertDoesNotExist()
        shot("03d_detail_band_rows")

        tap("单独练 1 组")
        waitForText("准备开始")
        passTime(80)
        waitForText("今日跟练完成")
        answerFeel("轻松")
        dismissCelebrations()
        waitForText("下次立刻升档")
        tap("下次立刻升档")
        waitFor {
            val front = viewModel.celebrations.value.firstOrNull()
            if (front is Celebration.Achievement) viewModel.dismissCelebration()
            front is Celebration.Graduation
        }
        rule.onNodeWithText("弹力带扩胸拉背 · 弹力带 毕业").assertIsDisplayed()
        shot("06e_graduation_band")
        dismissCelebrations()
        tap("完成")
        tap("成就")
        waitForText("毕业 1 / 18")
        rule.onNodeWithText("毕业 1 / 26").assertIsDisplayed()
        rule.onNodeWithText("当前哑铃 1.5 kg").assertIsDisplayed()
        rule.onNodeWithText("弹力带扩胸拉背 · 弹力带").performScrollTo().assertIsDisplayed()
        shot("08d_graduation_records_band")
    }

    @Test
    fun `picking by hand never mixes equipment`() {
        launch(seeded = false)
        fun addFirst() = rule.onAllNodesWithText("加入").onFirst().performClick()
        fun picked() = viewModel.selection.value.map { ExerciseCatalog[it].equipment }
        tap("动作库")
        addFirst()
        addFirst()
        waitForText("已选 2 个动作")
        tap("弹力带")
        waitForText("共 18 个")
        addFirst()
        waitForText("一次只练一种器械")
        shot("02c_equipment_conflict")
        tap("继续选哑铃")
        waitFor { viewModel.equipmentConflict.value == null }
        assertEquals(List(2) { Equipment.DUMBBELL }, picked())
        addFirst()
        waitForText("一次只练一种器械")
        tap("换成弹力带")
        waitForText("已选 1 个动作")
        assertEquals(listOf(Equipment.BAND), picked())
    }

    private fun hasClickLabel(prefix: String) = SemanticsMatcher("click label starts with $prefix") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label?.startsWith(prefix) == true
    }

    @Test
    fun `unlock dialogs name their track`() {
        launch()
        AchievementTrack.entries.forEach { track ->
            viewModel.celebrations.value = listOf(Celebration.Achievement(Unlock(track, 1)))
            waitForText("${track.title} · Lv.1")
            shot("09_unlock_${track.name.lowercase()}")
            dismissCelebrations()
        }
    }

    @Test
    fun `content stays clear of the system bars`() {
        launch()
        val statusBar = 200
        val navigationBar = 120
        val bottomLimit = hostView.height - navigationBar
        showSystemBars(statusBar, navigationBar)
        fun bounds(text: String) = rule.onAllNodesWithText(text).onFirst().fetchSemanticsNode().boundsInRoot

        assertTrue(bounds("练了么").top >= statusBar)
        assertTrue(bounds("成就").bottom <= bottomLimit)
        tap("开始训练 · 5 分钟")
        waitForText("开始跟练")
        assertTrue(bounds("换一套").top >= statusBar)
        assertTrue(bounds("开始跟练").bottom <= bottomLimit)
    }

    @Test
    fun `detail page edits the duration and only shows the weight`() {
        launch()
        tap("动作库")
        rule.onNodeWithText("哑铃侧平举").performClick()
        waitForText("起手")
        waitFor { ExerciseFrames.cached("lateral_raise", thumbnail = false) != null }
        rule.onNodeWithText("循环示范").assertIsDisplayed()
        shot("03_detail")
        rule.onNodeWithText("60秒").performScrollTo().performClick()
        waitFor { viewModel.state.value!!.exercise("lateral_raise").progress.currentDurationSec == 60 }
        dismissCelebrations()
        rule.onNodeWithText("1.5 kg").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        rule.onNodeWithText("可调").assertDoesNotExist()
        tap("加入今日跟练")
        waitForText("已选 1 个动作")
        tap("去跟练")
        waitForText("今日跟练")
        rule.onNodeWithText("换一套").assertDoesNotExist()
    }

    @Test
    fun `guided workout from preview to extra round`() {
        launch()
        val before = overview().week.dumbbellCount
        tap("开始训练 · 5 分钟")
        waitForText("今日跟练 · 5 分钟")
        shot("04_preview")
        val original = viewModel.preview.value!!.plan
        rule.onAllNodesWithText("换一个").onFirst().performClick()
        assertEquals(1, original.exerciseIds.zip(viewModel.preview.value!!.plan.exerciseIds).count { (a, b) -> a != b })
        tap("开始跟练")
        waitForText("准备开始")
        rule.onNodeWithText("00:05").assertIsDisplayed()
        passTime(17)
        rule.onNodeWithText("1 / 5").assertIsDisplayed()
        shot("05_workout")
        passTime(30)
        waitForText("休息一下")
        shot("05b_rest")
        tap("暂停")
        waitForText("已暂停")
        passTime(60)
        rule.onNodeWithText("2 / 5").assertIsDisplayed()
        tap("继续")
        passTime(260)
        waitForText("今日跟练完成 · 5 分钟")
        waitForText(FEEL_QUESTION)
        rule.onNodeWithText("确认").assertIsNotEnabled()
        shot("06a_feel_dialog")
        assertEquals(before + 1, overview().week.dumbbellCount)
        answerFeel("轻松")
        dismissCelebrations()
        waitForText("下次立刻升档")
        tap("下次立刻升档")
        waitForText("已升档")
        dismissCelebrations()
        shot("06_done")

        rule.onNodeWithText("再加一轮（+5 分钟）").performScrollTo().performClick()
        waitForText("准备开始")
        passTime(400)
        waitForText("今日跟练完成 · 10 分钟")
        assertEquals("an extra round is not another check-in", before + 1, overview().week.dumbbellCount)
        answerFeel("轻松")
        dismissCelebrations()
        assertTrue("answering the same again keeps the level-up", overview().history.first().exercises.any { it.leveledUpNow })
        tap("完成")
        waitForText("本周进度")
    }

    @Test
    fun `leaving early keeps finished sets and skipping everything saves nothing`() {
        launch(seeded = false)
        tap("开始训练 · 5 分钟")
        waitForText("开始跟练")
        tap("开始跟练")
        waitForText("准备开始")
        passTime(50)
        rule.onNodeWithContentDescription("结束跟练").performClick()
        waitForText("要结束这次跟练吗")
        tap("结束并保存")
        waitForText("今日跟练完成 · 1 分钟")
        skipFeel()
        dismissCelebrations()
        assertEquals(null, overview().history.single().feel)
        tap("完成")
        waitForText("本周进度")
        assertEquals(1, overview().history.single().exercises.size)

        tap("开始训练 · 5 分钟")
        waitForText("今日跟练 · 5 分钟")
        tap("开始跟练")
        waitForText("准备开始")
        repeat(20) { if (rule.onAllNodesWithText("跳过").fetchSemanticsNodes().isNotEmpty()) tap("跳过") }
        waitForText("本周进度")
        assertEquals(1, overview().history.size)
    }

    @Test
    fun `the feel question comes before badges and can be corrected`() {
        launch(seeded = false)
        tap("动作库")
        rule.onNodeWithText("哑铃侧平举").performClick()
        waitForText("单独练 1 组")
        tap("单独练 1 组")
        waitForText("准备开始")
        passTime(60)
        waitForText(FEEL_QUESTION)
        waitFor { viewModel.celebrations.value.isNotEmpty() }
        rule.onNodeWithText("收下徽章").assertDoesNotExist()

        skipFeel()
        waitForText("收下徽章")
        dismissCelebrations()
        fun duration() = viewModel.state.value!!.exercise("lateral_raise").progress.currentDurationSec
        assertEquals(40, duration())

        tap("记录感觉")
        tap("刚好")
        shot("06c_feel_right")
        tap("太累")
        shot("06d_feel_tired")
        assertEquals("picking is not saved before confirming", null, overview().history.single().feel)
        answerFeel("太累")
        waitForText("感觉 · 太累")
        waitFor { duration() == 30 }

        tap("感觉 · 太累")
        answerFeel("刚好")
        waitForText("感觉 · 刚好")
        waitFor { duration() == 40 }

        tap("感觉 · 刚好")
        tap("太累")
        skipFeel()
        waitForText("感觉 · 刚好")
        assertEquals(40, duration())

        tap("完成")
        tap("统计")
        waitForText("本周记录")
        rule.onNode(hasText("刚好") and hasClickAction()).assertDoesNotExist()
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("刚好"))
    }

    @Test
    fun `graduation shows the unlock dialog`() {
        launch(seeded = false)
        runBlocking { repository.setDuration("lateral_raise", 60) }
        tap("动作库")
        rule.onNodeWithText("哑铃侧平举").performClick()
        waitForText("单独练 1 组")
        waitFor { viewModel.state.value!!.exercise("lateral_raise").progress.currentDurationSec == 60 }
        tap("单独练 1 组")
        waitForText("准备开始")
        passTime(70)
        waitForText("今日跟练完成")
        answerFeel("轻松")
        dismissCelebrations()
        waitForText("下次立刻升档")
        tap("下次立刻升档")
        // Other badges may be queued first; stop as soon as the graduation reaches the front.
        waitFor {
            val front = viewModel.celebrations.value.firstOrNull()
            if (front is Celebration.Achievement) viewModel.dismissCelebration()
            front is Celebration.Graduation
        }
        rule.onNodeWithText("侧平举 · 1.5kg 毕业").assertIsDisplayed()
        shot("06b_graduation")
    }

    @Test
    fun `the weight in settings applies everywhere and keeps old graduations`() {
        launch()
        val graduated = ExerciseCatalog["shoulder_press"]
        assertEquals(listOf(Graduation(graduated, 1.5)), overview().graduations)

        rule.onNodeWithContentDescription("设置").performClick()
        repeat(2) { rule.onNodeWithContentDescription("增加哑铃重量").performClick() }
        rule.onNodeWithContentDescription("减轻哑铃重量").performClick()
        rule.onNodeWithText("2 kg").assertIsDisplayed()
        shot("01e_settings_weight")
        assertEquals("nothing is saved while stepping", 1.5, overview().weightKg, 0.0)
        tap("好了")
        waitForText("居家力量 · 2kg")
        waitForText("收下徽章")
        shot("01f_weight_badge")
        dismissCelebrations()

        tap("动作库")
        rule.onNodeWithText(graduated.name).performClick()
        waitForText("2kg 毕业进度")
        rule.onNodeWithText("2 kg").performScrollTo().assertIsDisplayed()
        shot("03b_detail_new_weight")
        rule.onNodeWithContentDescription("返回").performClick()
        tap("成就")
        waitForText("当前哑铃 2 kg")
        rule.onNodeWithText("${graduated.shortName} · 1.5kg").performScrollTo().assertIsDisplayed()
        shot("08b_graduation_records")
        rule.onNodeWithText("当前哑铃 2 kg").performScrollTo()
        tap("韧性")
        rule.onNodeWithText("毕业记录").assertDoesNotExist()
    }

    @Test
    fun `swim check-in updates home and can be undone`() {
        launch(seeded = false)
        rule.onNodeWithText("撤销").assertDoesNotExist()
        rule.onNodeWithContentDescription("游了").performClick()
        waitForText("撤销")
        waitForText("收下徽章")
        dismissCelebrations()
        assertEquals(1, overview().week.swimCount)
        shot("01c_home_swam")
        tap("撤销")
        waitFor { overview().week.swimCount == 0 }
    }

    @Test
    fun `comeback banner and weekly target`() {
        launch()
        clock.date = today.plusDays(5)
        viewModel.onAppResumed()
        waitForText("隔几天再练也算数")
        shot("01b_home_comeback")
        rule.onNodeWithContentDescription("设置").performClick()
        rule.onNodeWithContentDescription("增加每周力量次数").performClick()
        rule.onNodeWithText("每周力量").assertIsDisplayed()
        rule.onNodeWithContentDescription("减少每周力量次数").assertIsDisplayed()
        waitForText("4 次")
        rule.onNodeWithText("数据备份与恢复").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("导出 JSON 备份").assertIsDisplayed()
        rule.onNodeWithText("从备份恢复").assertIsDisplayed()
        shot("01d_settings")
        tap("好了")
        waitForText("0/4")
    }

    @Test
    fun `widget link opens the preview but never interrupts a workout`() {
        launch(seeded = false)
        launchPreset = WorkoutPreset.FIVE
        waitForText("今日跟练 · 5 分钟")
        tap("开始跟练")
        waitForText("准备开始")
        launchPreset = WorkoutPreset.FIVE
        waitFor { launchPreset == null }
        rule.onNodeWithText("准备开始").assertIsDisplayed()
    }

    @Test
    fun `history is listed on the stats tab`() {
        launch()
        tap("统计")
        waitForText("本周已完成")
        rule.onNodeWithText("感觉怎么样", substring = true).assertDoesNotExist()
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("最近训练"))
        shot("07b_history")
    }
}
