package com.lianleme.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.lianleme.app.MainActivity
import com.lianleme.app.R
import com.lianleme.app.data.Overview
import com.lianleme.app.data.Settings
import com.lianleme.app.domain.DayMark
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.domain.strengthTitle

data class WidgetContent(val overview: Overview, val settings: Settings)

/** Minimum size in dp at which each layout is used, smallest first. */
enum class WidgetSize(val minWidthDp: Int, val minHeightDp: Int, @param:LayoutRes val layout: Int) {
    /** 1x1: the two count pills are the only controls. Listed first so a tiny widget stays mini. */
    MINI(40, 40, R.layout.widget_mini_compact),

    /** 2x1: the same pills, with 力量 / 游泳 labels beside the counts. */
    MINI_WIDE(100, 40, R.layout.widget_mini),

    /** One row tall. Listed before COMPACT so a short widget never falls through to the square layout. */
    ROW(220, 40, R.layout.widget_row),
    COMPACT(100, 100, R.layout.widget_compact),

    /** Four cells on a five-column launcher: the icons alone name the two counts. */
    NARROW(250, 100, R.layout.widget_standard),
    STANDARD(280, 100, R.layout.widget_standard),
    EXPANDED(250, 232, R.layout.widget_expanded);

    companion object {
        fun fitting(widthDp: Int, heightDp: Int): WidgetSize =
            entries.lastOrNull { widthDp >= it.minWidthDp && heightDp >= it.minHeightDp } ?: MINI
    }
}

object WidgetRenderer {
    private val dayDots = listOf(
        R.id.day_0, R.id.day_1, R.id.day_2, R.id.day_3, R.id.day_4, R.id.day_5, R.id.day_6,
    )

    fun render(context: Context, content: WidgetContent, size: WidgetSize): RemoteViews =
        RemoteViews(context.packageName, size.layout).apply {
            bindCounts(context, content, size)
            if (size == WidgetSize.EXPANDED) bindExpanded(content)
            bindClicks(context)
        }

    private fun RemoteViews.bindCounts(context: Context, content: WidgetContent, size: WidgetSize) {
        val dumbbell = "${content.overview.week.dumbbellCount}/${content.settings.weeklyDumbbellTarget}"
        val swim = "${content.overview.week.swimCount}/${content.settings.weeklySwimTarget}"
        when (size) {
            WidgetSize.COMPACT -> {
                setTextViewText(R.id.dumbbell_count, highlighted("本周 ", dumbbell, context.getColor(R.color.green)))
                setTextViewText(R.id.swim_count, "泳 $swim")
            }
            WidgetSize.MINI, WidgetSize.ROW, WidgetSize.NARROW -> {
                setTextViewText(R.id.dumbbell_count, dumbbell)
                setTextViewText(R.id.swim_count, swim)
                setContentDescription(R.id.dumbbell_count, "力量 $dumbbell")
                setContentDescription(R.id.swim_count, "游泳 $swim")
            }
            WidgetSize.MINI_WIDE -> {
                setTextViewText(R.id.dumbbell_count, "力量 $dumbbell")
                setTextViewText(R.id.swim_count, "游泳 $swim")
            }
            WidgetSize.STANDARD -> {
                setTextViewText(R.id.dumbbell_count, "力量 $dumbbell")
                setTextViewText(R.id.swim_count, "游泳 $swim")
            }
            WidgetSize.EXPANDED -> {
                setTextViewText(R.id.dumbbell_count, highlighted("力量 ", dumbbell, context.getColor(R.color.green)))
                setTextViewText(R.id.swim_count, swim)
            }
        }
    }

    private fun RemoteViews.bindExpanded(content: WidgetContent) {
        val overview = content.overview
        setTextViewText(R.id.week_label, "第 ${overview.week.isoWeek} 周")
        setTextViewText(R.id.weight_label, strengthTitle(content.settings.equipment, overview.weightKg))
        val target = content.settings.weeklyDumbbellTarget
        setProgressBar(R.id.dumbbell_progress, target, overview.week.dumbbellCount.coerceAtMost(target), false)
        overview.week.days.zip(dayDots).forEach { (day, id) -> setImageViewResource(id, dotFor(day)) }
    }

    private fun RemoteViews.bindClicks(context: Context) {
        setOnClickPendingIntent(android.R.id.background, activity(context, MainActivity.openIntent(context)))
        setOnClickPendingIntent(R.id.start_five, activity(context, MainActivity.workoutIntent(context, WorkoutPreset.FIVE)))
        setOnClickPendingIntent(R.id.swim_button, WidgetSwimReceiver.pendingIntent(context))
    }

    private fun activity(context: Context, intent: Intent): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun dotFor(day: DayMark): Int = when {
        day.dumbbell && day.swim -> R.drawable.widget_dot_both
        day.dumbbell -> R.drawable.widget_dot_dumbbell
        day.swim -> R.drawable.widget_dot_swim
        day.isToday -> R.drawable.widget_dot_today
        else -> R.drawable.widget_dot_empty
    }

    private fun highlighted(prefix: String, value: String, color: Int): CharSequence =
        SpannableStringBuilder(prefix).append(value, ForegroundColorSpan(color), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}
