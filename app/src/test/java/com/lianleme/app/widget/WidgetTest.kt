package com.lianleme.app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.lianleme.app.FakeClock
import com.lianleme.app.LianlemeApp
import com.lianleme.app.MainActivity
import com.lianleme.app.R
import com.lianleme.app.container
import com.lianleme.app.data.Settings
import com.lianleme.app.data.TrainingRepository
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.inMemoryDatabase
import com.lianleme.app.seedHistory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = LianlemeApp::class, qualifiers = "w393dp-h852dp-xhdpi")
class WidgetTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun seededContent(): WidgetContent = runBlocking {
        val clock = FakeClock(LocalDate.of(2026, 12, 27))
        val repository = TrainingRepository(inMemoryDatabase(), clock)
        repository.seedHistory(clock, LocalDate.of(2026, 12, 27))
        WidgetContent(repository.overview.first(), Settings())
    }

    private fun inflate(size: WidgetSize, widthDp: Int, heightDp: Int, content: WidgetContent = seededContent()): View {
        val density = context.resources.displayMetrics.density
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val host = FrameLayout(activity)
        val view = WidgetRenderer.render(context, content, size).apply(activity, host)
        host.setBackgroundColor(Color.rgb(205, 215, 205))
        host.addView(view, FrameLayout.LayoutParams((widthDp * density).toInt(), (heightDp * density).toInt()))
        activity.setContentView(host)
        ShadowLooper.idleMainLooper()
        return view
    }

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun wording(view: View): List<String> = when (view) {
        is ViewGroup -> view.children.flatMap(::wording).toList()
        else -> listOfNotNull((view as? TextView)?.text?.toString())
    }

    private fun View.swimButtons(): Int = when (this) {
        is ViewGroup -> children.sumOf { it.swimButtons() } + if (id == R.id.swim_button) 1 else 0
        else -> if (id == R.id.swim_button) 1 else 0
    }

    @Test
    fun `each size renders its counts and all three actions`() {
        val sizes = mapOf(
            WidgetSize.ROW to (320 to 64),
            WidgetSize.COMPACT to (160 to 160),
            WidgetSize.NARROW to (270 to 160),
            WidgetSize.STANDARD to (340 to 160),
            WidgetSize.EXPANDED to (340 to 262),
        )
        sizes.forEach { (size, dp) ->
            val view = inflate(size, dp.first, dp.second)
            assertTrue(view.text(R.id.dumbbell_count).endsWith("2/3"))
            assertTrue(view.text(R.id.swim_count).endsWith("1/1"))
            assertEquals("练 5 分钟", view.text(R.id.start_five))
            assertEquals("游了", view.text(R.id.swim_button))
            assertTrue(wording(view).none { it == "10 分钟" || it == "5 分钟" })
            listOf(R.id.start_five, R.id.swim_button).forEach {
                assertTrue(view.findViewById<View>(it).hasOnClickListeners())
            }
            if (size == WidgetSize.EXPANDED) {
                assertEquals(1, view.findViewById<ViewGroup>(android.R.id.background).swimButtons())
            }
            view.captureRoboImage("build/outputs/roborazzi/widget_${size.name.lowercase()}.png")
        }
    }

    @Test
    fun `the weekly count is labelled as strength, not dumbbells`() {
        fun wording(view: View): List<String> = when (view) {
            is ViewGroup -> view.children.flatMap(::wording).toList()
            else -> listOfNotNull((view as? TextView)?.text?.toString())
        } + listOfNotNull(view.contentDescription?.toString())

        val expected = mapOf(
            WidgetSize.MINI to listOf("力量 2/3"),
            WidgetSize.MINI_WIDE to listOf("力量 2/3", "游泳 1/1"),
            WidgetSize.ROW to listOf("力量 2/3"),
            WidgetSize.COMPACT to listOf("本周 2/3"),
            WidgetSize.NARROW to listOf("力量 2/3"),
            WidgetSize.STANDARD to listOf("力量 2/3"),
            WidgetSize.EXPANDED to listOf("力量 2/3", "居家力量 · 1.5kg"),
        )
        expected.forEach { (size, texts) ->
            val shown = wording(inflate(size, 340, 262))
            assertTrue("$size $shown", shown.containsAll(texts))
            assertTrue("$size $shown", shown.none { "哑铃" in it })
        }
    }

    @Test
    fun `smallest supported sizes keep every control readable`() {
        WidgetSize.entries.forEach { size ->
            val view = inflate(size, size.minWidthDp + 10, size.minHeightDp + 10)
            val mini = size == WidgetSize.MINI || size == WidgetSize.MINI_WIDE
            val labels = if (mini) {
                listOf(R.id.swim_count, R.id.dumbbell_count)
            } else {
                listOf(R.id.start_five, R.id.swim_button, R.id.swim_count, R.id.dumbbell_count)
            }
            labels.forEach {
                val label = view.findViewById<TextView>(it)
                assertTrue("$size ${label.text}", label.height >= label.paint.textSize)
                assertTrue("$size ${label.text}", label.paint.measureText(label.text.toString()) <= label.width)
            }
            if (mini) {
                listOf(R.id.start_five, R.id.swim_button).forEach {
                    assertTrue("$size $it", view.findViewById<View>(it).hasOnClickListeners())
                }
            }
            view.findViewById<TextView>(R.id.widget_title)?.let {
                assertTrue("$size title", it.paint.measureText(it.text.toString()) <= it.width)
            }
            view.captureRoboImage("build/outputs/roborazzi/widget_min_${size.name.lowercase()}.png")
        }
    }

    @Test
    fun `layout follows the size the launcher grants`() {
        assertEquals(WidgetSize.COMPACT, WidgetSize.fitting(155, 170))
        assertEquals(WidgetSize.STANDARD, WidgetSize.fitting(340, 180))
        // Four cells on a five-column launcher, as measured on AOSP Launcher3.
        assertEquals(WidgetSize.NARROW, WidgetSize.fitting(270, 200))
        assertEquals(WidgetSize.EXPANDED, WidgetSize.fitting(340, 270))
        assertEquals(WidgetSize.COMPACT, WidgetSize.fitting(155, 270))
        assertEquals(WidgetSize.MINI, WidgetSize.fitting(40, 40))
        assertEquals(WidgetSize.MINI, WidgetSize.fitting(70, 70))
        assertEquals(WidgetSize.MINI, WidgetSize.fitting(99, 70))
        assertEquals(WidgetSize.MINI_WIDE, WidgetSize.fitting(100, 40))
        assertEquals(WidgetSize.MINI_WIDE, WidgetSize.fitting(140, 70))
        assertEquals(WidgetSize.MINI_WIDE, WidgetSize.fitting(110, 40))
        assertEquals(WidgetSize.MINI_WIDE, WidgetSize.fitting(180, 80))
        assertEquals(WidgetSize.MINI_WIDE, WidgetSize.fitting(219, 70))
        assertEquals(WidgetSize.ROW, WidgetSize.fitting(250, 56))
        assertEquals(WidgetSize.ROW, WidgetSize.fitting(320, 64))
        assertEquals(WidgetSize.ROW, WidgetSize.fitting(240, 48))
        assertEquals(WidgetSize.ROW, WidgetSize.fitting(340, 99))
        assertEquals(WidgetSize.COMPACT, WidgetSize.fitting(240, 100))
        assertEquals(WidgetSize.NARROW, WidgetSize.fitting(250, 100))
        assertEquals(WidgetSize.STANDARD, WidgetSize.fitting(280, 100))
        assertEquals(WidgetSize.EXPANDED, WidgetSize.fitting(250, 232))
    }

    @Test
    fun `one row layout shows strength and swim counts with the two actions`() {
        val content = seededContent().copy(settings = Settings(weeklySwimTarget = 2))
        listOf(250 to 56, 320 to 64, 240 to 48).forEach { (width, height) ->
            assertEquals("$width x $height", WidgetSize.ROW, WidgetSize.fitting(width, height))
            val view = inflate(WidgetSize.ROW, width, height, content)
            assertEquals("2/3", view.text(R.id.dumbbell_count))
            assertEquals("1/2", view.text(R.id.swim_count))
            assertEquals("力量 2/3", view.findViewById<TextView>(R.id.dumbbell_count).contentDescription)
            assertEquals("游泳 1/2", view.findViewById<TextView>(R.id.swim_count).contentDescription)
            assertEquals("练 5 分钟", view.text(R.id.start_five))
            assertEquals("游了", view.text(R.id.swim_button))
            listOf(android.R.id.background, R.id.start_five, R.id.swim_button).forEach {
                assertTrue("$width x $height $it", view.findViewById<View>(it).hasOnClickListeners())
            }
            view.captureRoboImage("build/outputs/roborazzi/widget_row_${width}x${height}.png")
        }
    }

    @Test
    fun `row counts stay measured after the strength total changes`() {
        val before = seededContent()
        val after = before.copy(
            overview = before.overview.copy(week = before.overview.week.copy(dumbbellCount = 3)),
        )
        listOf(250 to 56, 320 to 64, 240 to 48).forEach { (width, height) ->
            val first = inflate(WidgetSize.ROW, width, height, before)
            assertEquals("2/3", first.text(R.id.dumbbell_count))
            val updated = inflate(WidgetSize.ROW, width, height, after)
            val count = updated.findViewById<TextView>(R.id.dumbbell_count)
            assertEquals("3/3", count.text.toString())
            assertTrue("$width x $height width ${count.width}", count.width >= count.paint.measureText("3/3"))
            assertTrue("$width x $height swim", updated.text(R.id.swim_count).isNotBlank())
            assertTrue(count.width > 0)
        }
    }

    @Test
    fun `mini widget shows only the two count pills and uses them as buttons`() {
        val content = seededContent().copy(settings = Settings(weeklySwimTarget = 2))
        listOf(70 to 70, 40 to 40).forEach { (width, height) ->
            assertEquals("$width x $height", WidgetSize.MINI, WidgetSize.fitting(width, height))
            val view = inflate(WidgetSize.MINI, width, height, content)
            assertEquals("2/3", view.text(R.id.dumbbell_count))
            assertEquals("1/2", view.text(R.id.swim_count))
            assertEquals("力量 2/3", view.findViewById<TextView>(R.id.dumbbell_count).contentDescription)
            assertEquals("游泳 1/2", view.findViewById<TextView>(R.id.swim_count).contentDescription)
            assertTrue(wording(view).none { it == "练 5 分钟" || it == "游了" })
            listOf(android.R.id.background, R.id.start_five, R.id.swim_button).forEach {
                assertTrue("$width x $height $it", view.findViewById<View>(it).hasOnClickListeners())
            }
            view.captureRoboImage("build/outputs/roborazzi/widget_mini_${width}x${height}.png")
        }
    }

    @Test
    fun `wide mini widget labels both counts inside the pills`() {
        val content = seededContent()
        listOf(110 to 40, 140 to 70, 180 to 56).forEach { (width, height) ->
            assertEquals("$width x $height", WidgetSize.MINI_WIDE, WidgetSize.fitting(width, height))
            val view = inflate(WidgetSize.MINI_WIDE, width, height, content)
            assertEquals("力量 2/3", view.text(R.id.dumbbell_count))
            assertEquals("游泳 1/1", view.text(R.id.swim_count))
            assertTrue(wording(view).none { it == "练 5 分钟" || it == "游了" })
            listOf(R.id.dumbbell_count, R.id.swim_count).forEach {
                val label = view.findViewById<TextView>(it)
                assertTrue("$width x $height ${label.text}", label.paint.measureText(label.text.toString()) <= label.width)
            }
            listOf(android.R.id.background, R.id.start_five, R.id.swim_button).forEach {
                assertTrue("$width x $height $it", view.findViewById<View>(it).hasOnClickListeners())
            }
            view.captureRoboImage("build/outputs/roborazzi/widget_mini_wide_${width}x${height}.png")
        }
    }

    @Test
    fun `refresh redraws a placed mini widget`() {
        val manager = shadowOf(AppWidgetManager.getInstance(context))
        val id = manager.createWidget(MiniTrainingWidget::class.java, R.layout.widget_mini)
        runBlocking { TrainingWidget.refresh(context) }
        ShadowLooper.idleMainLooper()
        val view = manager.getViewFor(id)
        assertTrue(view.findViewById<TextView>(R.id.dumbbell_count).text.toString().endsWith("0/3"))
        assertTrue(view.findViewById<TextView>(R.id.swim_count).text.toString().endsWith("0/1"))
        // A 2x1 placement uses the labelled Scheme B wording.
        val wide = WidgetRenderer.render(
            context,
            WidgetContent(runBlocking { context.container.repository.overview.first() }, Settings()),
            WidgetSize.MINI_WIDE,
        ).apply(context, FrameLayout(context))
        assertEquals("力量 0/3", wide.findViewById<TextView>(R.id.dumbbell_count).text.toString())
        assertEquals("游泳 0/1", wide.findViewById<TextView>(R.id.swim_count).text.toString())
        assertTrue(view.findViewById<View>(R.id.start_five).hasOnClickListeners())
        assertTrue(view.findViewById<View>(R.id.swim_button).hasOnClickListeners())
    }

    @Test
    fun `tapping swim on a placed widget records it and redraws the counter`() {
        val manager = shadowOf(AppWidgetManager.getInstance(context))
        val id = manager.createWidget(TrainingWidget::class.java, R.layout.widget_standard)
        fun counter() = manager.getViewFor(id).findViewById<TextView>(R.id.swim_count).text.toString()
        runBlocking { TrainingWidget.refresh(context) }
        ShadowLooper.idleMainLooper()
        assertTrue(counter(), counter().endsWith("0/1"))

        manager.getViewFor(id).findViewById<View>(R.id.swim_button).performClick()
        ShadowLooper.idleMainLooper()
        // Robolectric records explicit broadcasts but does not deliver them to manifest receivers.
        val sent = shadowOf(context as Application).broadcastIntents.single()
        assertEquals(WidgetSwimReceiver::class.java.name, sent.component?.className)
        WidgetSwimReceiver().onReceive(context, sent)
        val deadline = System.nanoTime() + 5_000_000_000
        while (!counter().endsWith("1/1") && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertTrue(counter(), counter().endsWith("1/1"))
        assertEquals(1, runBlocking { context.container.repository.overview.first() }.week.swimCount)
    }

    @Test
    fun `the weight chosen in settings reaches the widget`() {
        val content = runBlocking {
            context.container.settings.save(Settings(dumbbellWeightKg = 2.5))
            WidgetContent(context.container.repository.overview.first(), Settings())
        }
        val view = WidgetRenderer.render(context, content, WidgetSize.EXPANDED).apply(context, FrameLayout(context))
        assertEquals("居家力量 · 2.5kg", view.text(R.id.weight_label))
    }

    @Test
    fun `the widget names the equipment its start buttons use`() {
        val content = seededContent().copy(settings = Settings(equipment = Equipment.BAND))
        val view = WidgetRenderer.render(context, content, WidgetSize.EXPANDED).apply(context, FrameLayout(context))
        assertEquals("居家力量 · 弹力带", view.text(R.id.weight_label))
    }

    @Test
    fun `deep links map to presets`() {
        assertEquals(WorkoutPreset.FIVE, MainActivity.presetFrom(MainActivity.workoutIntent(context, WorkoutPreset.FIVE)))
        assertEquals(WorkoutPreset.FIVE, MainActivity.presetFrom(Intent(Intent.ACTION_VIEW, Uri.parse("lianleme://workout/10"))))
        assertNull(MainActivity.presetFrom(Intent(Intent.ACTION_VIEW, Uri.parse("lianleme://workout/7"))))
        assertNull(MainActivity.presetFrom(MainActivity.openIntent(context)))
        val fromRecents = MainActivity.workoutIntent(context, WorkoutPreset.FIVE)
            .addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        assertNull(MainActivity.presetFrom(fromRecents))
    }
}
