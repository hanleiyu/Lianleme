package com.lianleme.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.lianleme.app.container
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * One resizable widget with layouts for 1x1, 4x1, 2x2, 4x2 and 4x3. It renders RemoteViews directly
 * instead of using Glance, whose WorkManager-backed sessions get delayed by aggressive battery
 * management.
 */
class TrainingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        launchAsync(context) { refresh(context) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        launchAsync(context) { refresh(context) }

    companion object {
        suspend fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, TrainingWidget::class.java))
            val miniIds = manager.getAppWidgetIds(ComponentName(context, MiniTrainingWidget::class.java))
            if (ids.isEmpty() && miniIds.isEmpty()) return
            val container = context.container
            container.repository.refreshToday()
            // overview is a cold combine of the latest Room rows; first() waits for that snapshot.
            val content = WidgetContent(container.repository.overview.first(), container.settings.settings.first())
            ids.forEach { id -> manager.updateAppWidget(id, viewsFor(context, content, manager.getAppWidgetOptions(id))) }
            miniIds.forEach { id ->
                manager.updateAppWidget(id, miniViews(context, content, manager.getAppWidgetOptions(id)))
            }
        }

        private fun miniViews(context: Context, content: WidgetContent, options: Bundle): RemoteViews {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                return RemoteViews(
                    listOf(WidgetSize.MINI, WidgetSize.MINI_WIDE).associate { size ->
                        SizeF(size.minWidthDp.toFloat(), size.minHeightDp.toFloat()) to
                            WidgetRenderer.render(context, content, size)
                    },
                )
            }
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WidgetSize.MINI_WIDE.minWidthDp)
            val size = if (width >= WidgetSize.MINI_WIDE.minWidthDp) WidgetSize.MINI_WIDE else WidgetSize.MINI
            return WidgetRenderer.render(context, content, size)
        }

        private fun viewsFor(context: Context, content: WidgetContent, options: Bundle): RemoteViews {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // The launcher picks the largest layout that fits, so resizing needs no round trip.
                return RemoteViews(
                    WidgetSize.entries.associate { size ->
                        SizeF(size.minWidthDp.toFloat(), size.minHeightDp.toFloat()) to
                            WidgetRenderer.render(context, content, size)
                    },
                )
            }
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WidgetSize.STANDARD.minWidthDp)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, WidgetSize.STANDARD.minHeightDp)
            return WidgetRenderer.render(context, content, WidgetSize.fitting(width, height))
        }
    }
}

/** Picker entry for the 1x1 / 2x1 pill-only widget. */
class MiniTrainingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        launchAsync(context) { TrainingWidget.refresh(context) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        launchAsync(context) { TrainingWidget.refresh(context) }
}

/** Not exported: only this app's own widget may record a swim. */
class WidgetSwimReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        launchAsync(context) { context.container.repository.addSwimFromWidget() }

    companion object {
        fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, WidgetSwimReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

private fun BroadcastReceiver.launchAsync(context: Context, block: suspend () -> Unit) {
    val pending = goAsync()
    context.container.scope.launch {
        try {
            block()
        } finally {
            pending?.finish()
        }
    }
}
