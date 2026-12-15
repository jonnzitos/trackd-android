package com.jonn.trackd.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.jonn.trackd.R
import com.jonn.trackd.data.CoverStore
import com.jonn.trackd.data.MediaCategory
import com.jonn.trackd.data.MediaItem
import com.jonn.trackd.data.ProgressRules
import com.jonn.trackd.theme.ResolvedTheme
import com.jonn.trackd.theme.ThemeResolver
import com.jonn.trackd.theme.WidgetConfig
import com.jonn.trackd.ui.ItemFormActivity
import com.jonn.trackd.ui.ItemText
import com.jonn.trackd.ui.WidgetConfigActivity

/**
 * Builds the RemoteViews tree for one widget. The same renderer is used by the
 * home-screen widget and by the live preview in WidgetConfigActivity.
 */
class WidgetRenderer(context: Context) {
    private val appContext = context.applicationContext
    private val covers = CoverStore(appContext)
    private val pkg = appContext.packageName

    fun build(
        widgetId: Int,
        active: List<MediaItem>,
        config: WidgetConfig,
        heightDp: Int = 0,
        widthDp: Int = 0,
        interactive: Boolean = true
    ): RemoteViews {
        val theme = ThemeResolver.resolve(config)
        val rv = RemoteViews(pkg, R.layout.widget_root)
        val visible = active.take(ProgressRules.MAX_ACTIVE)
        val (rowCount, showFooter) = layoutFor(heightDp, visible.size)
        val shown = visible.take(rowCount)

        // Rounded backgrounds are small generated bitmaps stretched by ImageViews.
        val effectiveWidth = if (widthDp > 0) widthDp else DEFAULT_WIDTH
        val effectiveHeight = if (heightDp > 0) heightDp else DEFAULT_HEIGHT
        val bgWidth = 132
        val bgHeight = (bgWidth * effectiveHeight / effectiveWidth).coerceIn(60, 300)
        val bgRadius = (ROOT_RADIUS_DP * bgWidth / effectiveWidth).coerceAtLeast(4f)
        rv.setImageViewBitmap(R.id.widget_bg, WidgetBitmaps.roundedRect(bgWidth, bgHeight, bgRadius, theme.background))
        rv.setImageViewBitmap(R.id.widget_palette_bg, WidgetBitmaps.circle(theme.surface, 72))
        rv.setImageViewBitmap(R.id.widget_add_bg, WidgetBitmaps.circle(theme.accent, 72))
        rv.setInt(R.id.widget_palette_icon, "setColorFilter", theme.text)
        rv.setInt(R.id.widget_add_icon, "setColorFilter", theme.onAccent)

        rv.setTextViewText(R.id.widget_active_count, visible.size.toString())
        rv.setTextViewText(
            R.id.widget_active_label,
            appContext.getString(if (visible.size == 1) R.string.widget_active_singular else R.string.widget_active_plural)
        )
        rv.setTextColor(R.id.widget_active_count, theme.text)
        rv.setTextColor(R.id.widget_active_label, theme.textMuted)

        if (interactive) {
            rv.setOnClickPendingIntent(R.id.widget_btn_palette, paletteIntent(widgetId))
            rv.setOnClickPendingIntent(R.id.widget_btn_add, addIntent(widgetId))
        }

        rv.removeAllViews(R.id.widget_rows)
        if (shown.isEmpty()) {
            rv.setViewVisibility(R.id.widget_rows, View.GONE)
            rv.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            rv.setTextColor(R.id.widget_empty_text, theme.textMuted)
        } else {
            rv.setViewVisibility(R.id.widget_empty, View.GONE)
            rv.setViewVisibility(R.id.widget_rows, View.VISIBLE)
            for (item in shown) {
                rv.addView(R.id.widget_rows, buildRow(widgetId, item, theme, interactive))
            }
        }

        rv.setViewVisibility(R.id.widget_footer, if (showFooter) View.VISIBLE else View.GONE)
        if (showFooter) {
            val categories = MediaCategory.entries
            val tileBg = WidgetBitmaps.roundedRect(55, 38, 10f, theme.surface)
            categories.forEachIndexed { index, category ->
                rv.setImageViewBitmap(FOOTER_BG_IDS[index], tileBg)
                rv.setTextViewText(FOOTER_COUNT_IDS[index], visible.count { it.category == category }.toString())
                rv.setTextColor(FOOTER_COUNT_IDS[index], theme.text)
                rv.setTextColor(FOOTER_LABEL_IDS[index], theme.textMuted)
            }
        }
        return rv
    }

    private fun buildRow(widgetId: Int, item: MediaItem, theme: ResolvedTheme, interactive: Boolean): RemoteViews {
        val row = RemoteViews(pkg, R.layout.widget_row)
        row.setImageViewBitmap(R.id.row_cover, covers.coverOrPlaceholder(item, COVER_WIDTH, COVER_HEIGHT))
        row.setTextViewText(R.id.row_title, item.title)
        row.setTextViewText(R.id.row_subtitle, ItemText.progressLine(appContext, item))
        row.setTextColor(R.id.row_title, theme.text)
        row.setTextColor(R.id.row_subtitle, theme.textMuted)

        val percent = ProgressRules.percent(item.current, item.total)
        row.setImageViewBitmap(R.id.row_progress, WidgetBitmaps.progress(percent, theme.track, theme.accent))

        val buttonBg = WidgetBitmaps.circle(theme.surface, 40)
        row.setImageViewBitmap(R.id.row_minus_bg, buttonBg)
        row.setImageViewBitmap(R.id.row_plus_bg, buttonBg)
        row.setTextColor(R.id.row_minus_text, theme.text)
        row.setTextColor(R.id.row_plus_text, theme.text)

        if (interactive) {
            row.setOnClickPendingIntent(R.id.row_tap, openItemIntent(widgetId, item.id))
            row.setOnClickPendingIntent(R.id.row_minus, adjustIntent(widgetId, item.id, -1))
            row.setOnClickPendingIntent(R.id.row_plus, adjustIntent(widgetId, item.id, 1))
        }
        return row
    }

    private fun adjustIntent(widgetId: Int, itemId: Long, sign: Int): PendingIntent {
        val intent = Intent(appContext, WidgetActionReceiver::class.java).apply {
            action = WidgetActionReceiver.ACTION_ADJUST
            data = Uri.parse("trackd://adjust/$widgetId/$itemId/$sign")
            putExtra(WidgetActionReceiver.EXTRA_ITEM_ID, itemId)
            putExtra(WidgetActionReceiver.EXTRA_SIGN, sign)
        }
        return PendingIntent.getBroadcast(appContext, widgetId, intent, PI_FLAGS)
    }

    private fun openItemIntent(widgetId: Int, itemId: Long): PendingIntent {
        val intent = Intent(appContext, ItemFormActivity::class.java).apply {
            action = ACTION_OPEN_ITEM
            data = Uri.parse("trackd://item/$widgetId/$itemId")
            putExtra(ItemFormActivity.EXTRA_ITEM_ID, itemId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(appContext, widgetId, intent, PI_FLAGS)
    }

    private fun paletteIntent(widgetId: Int): PendingIntent {
        val intent = Intent(appContext, WidgetConfigActivity::class.java).apply {
            action = ACTION_CUSTOMIZE
            data = Uri.parse("trackd://customize/$widgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(appContext, widgetId, intent, PI_FLAGS)
    }

    private fun addIntent(widgetId: Int): PendingIntent {
        val intent = Intent(appContext, ItemFormActivity::class.java).apply {
            action = ACTION_QUICK_ADD
            data = Uri.parse("trackd://add/$widgetId")
            putExtra(ItemFormActivity.EXTRA_QUICK_ADD, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(appContext, widgetId, intent, PI_FLAGS)
    }

    companion object {
        private const val ACTION_OPEN_ITEM = "com.jonn.trackd.OPEN_ITEM"
        private const val ACTION_CUSTOMIZE = "com.jonn.trackd.CONFIGURE_WIDGET"
        private const val ACTION_QUICK_ADD = "com.jonn.trackd.QUICK_ADD"
        private const val PI_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        // Must match the vertical sizes used in widget_root.xml / widget_row.xml.
        private const val DEFAULT_WIDTH = 320
        private const val DEFAULT_HEIGHT = 306
        private const val ROOT_RADIUS_DP = 20f
        private const val BASE_HEIGHT = 62
        private const val ROW_HEIGHT = 50
        private const val FOOTER_HEIGHT = 44
        private const val EMPTY_NO_FOOTER = 110
        private const val TOLERANCE = 4

        // Widget covers stay small so the RemoteViews payload is well under the Binder limit.
        private const val COVER_WIDTH = 120
        private const val COVER_HEIGHT = 160

        /**
         * Chooses how many rows fit and whether the category footer fits too.
         * Pure function kept on the companion so it can be covered by JVM tests.
         */
        internal fun layoutFor(heightDp: Int, count: Int): Pair<Int, Boolean> {
            if (heightDp <= 0) {
                return if (count <= 0) 0 to true else count.coerceAtMost(ProgressRules.MAX_ACTIVE) to true
            }
            if (count <= 0) {
                val footer = heightDp >= EMPTY_NO_FOOTER + FOOTER_HEIGHT - TOLERANCE
                return 0 to footer
            }
            val max = count.coerceAtMost(ProgressRules.MAX_ACTIVE)
            for (rows in max downTo 1) {
                if (heightDp >= requiredHeight(rows, footer = false) - TOLERANCE) {
                    return rows to (heightDp >= requiredHeight(rows, footer = true) - TOLERANCE)
                }
            }
            return 1 to false
        }

        private fun requiredHeight(rows: Int, footer: Boolean): Int {
            return BASE_HEIGHT + ROW_HEIGHT * rows + if (footer) FOOTER_HEIGHT else 0
        }

        val FOOTER_BG_IDS = intArrayOf(
            R.id.footer_bg_0, R.id.footer_bg_1, R.id.footer_bg_2, R.id.footer_bg_3, R.id.footer_bg_4
        )
        val FOOTER_COUNT_IDS = intArrayOf(
            R.id.footer_count_0, R.id.footer_count_1, R.id.footer_count_2, R.id.footer_count_3, R.id.footer_count_4
        )
        val FOOTER_LABEL_IDS = intArrayOf(
            R.id.footer_label_0, R.id.footer_label_1, R.id.footer_label_2, R.id.footer_label_3, R.id.footer_label_4
        )
    }
}
