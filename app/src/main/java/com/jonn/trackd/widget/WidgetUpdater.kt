package com.jonn.trackd.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.jonn.trackd.data.MediaStatus
import com.jonn.trackd.graph

/**
 * Re-renders widgets on the current IO thread. No polling, alarms or services:
 * every redraw is caused by a data change, a theme change or a resize.
 */
object WidgetUpdater {
    fun updateAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(ComponentName(appContext, TrackdWidgetProvider::class.java))
        if (ids.isEmpty()) return
        render(appContext, manager, ids.toList())
    }

    fun updateOne(context: Context, widgetId: Int) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        render(appContext, manager, listOf(widgetId))
    }

    private fun render(context: Context, manager: AppWidgetManager, ids: List<Int>) {
        // Reuses the singleton repository (read-only query: no recursive update).
        // Always called on the graph IO thread, so opening the database is safe here.
        val active = context.applicationContext.graph.repository.listSync(MediaStatus.ACTIVE)
        val store = WidgetConfigStore(context)
        val renderer = WidgetRenderer(context)
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val remoteViews = renderer.build(
                widgetId = id,
                active = active,
                config = store.getConfig(id),
                heightDp = minHeight,
                widthDp = minWidth,
                interactive = true
            )
            manager.updateAppWidget(id, remoteViews)
        }
    }
}
