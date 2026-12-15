package com.jonn.trackd.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.jonn.trackd.graph

class TrackdWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_LOCALE_CHANGED) {
            // System language changed: re-render widgets so their texts follow the new locale.
            val pending = goAsync()
            val io = context.applicationContext.graph.io
            io.execute {
                try {
                    WidgetUpdater.updateAll(context)
                } finally {
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        val io = context.applicationContext.graph.io
        io.execute {
            try {
                WidgetUpdater.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pending = goAsync()
        val io = context.applicationContext.graph.io
        io.execute {
            try {
                WidgetUpdater.updateOne(context, appWidgetId)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val pending = goAsync()
        val io = context.applicationContext.graph.io
        val appContext = context.applicationContext
        io.execute {
            try {
                WidgetConfigStore(appContext).remove(appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }
}
