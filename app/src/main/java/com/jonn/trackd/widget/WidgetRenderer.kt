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
 * Responsive widget plan. One column keeps the full row layout; two to four
 * columns use compact cover-first cells so more active items fit on small widgets.
 */
internal data class WidgetPlan(
    val columns: Int,
    val rows: Int,
    val footer: Boolean,
    val shown: Int,
    val header: Boolean
)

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
        val plan = planFor(widthDp, heightDp, visible.size)
        val shown = visible.take(plan.shown)
        val density = appContext.resources.displayMetrics.density

        // Rounded backgrounds are small generated bitmaps stretched by ImageViews.
        val effectiveWidth = if (widthDp > 0) widthDp else DEFAULT_WIDTH
        val effectiveHeight = if (heightDp > 0) heightDp else DEFAULT_HEIGHT

        // In tight grids the header is hidden to free vertical space for another row.
        rv.setViewVisibility(R.id.widget_header, if (plan.header) View.VISIBLE else View.GONE)
        if (!plan.header) {
            val padH = (HORIZONTAL_PADDING / 2 * density).toInt()
            val padV = (COMPACT_PADDING_DP * density).toInt()
            rv.setViewPadding(R.id.widget_content, padH, padV, padH, padV)
        }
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
            if (plan.columns <= 1) {
                for (item in shown) {
                    rv.addView(R.id.widget_rows, buildRow(widgetId, item, theme, interactive))
                }
            } else {
                val cellWidth = cellWidthFor(effectiveWidth, plan.columns)
                for (chunk in shown.chunked(plan.columns)) {
                    rv.addView(
                        R.id.widget_rows,
                        buildGridRow(widgetId, chunk, plan.columns, cellWidth, theme, interactive)
                    )
                }
            }
        }

        rv.setViewVisibility(R.id.widget_footer, if (plan.footer) View.VISIBLE else View.GONE)
        if (plan.footer) {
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

    /**
     * Compact cell: the cover is always visible; the title and the bar are hidden
     * on narrow columns, where the percentage alone is enough.
     */
    private fun buildGridRow(
        widgetId: Int,
        items: List<MediaItem>,
        columns: Int,
        cellWidth: Int,
        theme: ResolvedTheme,
        interactive: Boolean
    ): RemoteViews {
        val row = RemoteViews(pkg, R.layout.widget_grid_row)
        val showTitle = showTitleFor(cellWidth)
        val showBar = showBarFor(cellWidth)

        for (index in 0 until ProgressRules.MAX_ACTIVE) {
            val slotId = GRID_SLOT_IDS[index]
            if (index >= columns) {
                row.setViewVisibility(slotId, View.GONE)
                continue
            }
            if (index >= items.size) {
                // Keep the empty slot in place so a short last row does not stretch.
                row.setViewVisibility(slotId, View.INVISIBLE)
                continue
            }

            val item = items[index]
            row.setViewVisibility(slotId, View.VISIBLE)
            row.setImageViewBitmap(
                GRID_COVER_IDS[index],
                covers.coverOrPlaceholder(item, GRID_COVER_WIDTH, GRID_COVER_HEIGHT)
            )
            row.setTextViewText(GRID_TITLE_IDS[index], item.title)
            row.setViewVisibility(GRID_TITLE_IDS[index], if (showTitle) View.VISIBLE else View.GONE)
            row.setTextColor(GRID_TITLE_IDS[index], theme.text)

            val percent = ProgressRules.percent(item.current, item.total)
            row.setTextViewText(GRID_PERCENT_IDS[index], "$percent%")
            row.setTextColor(GRID_PERCENT_IDS[index], theme.textMuted)
            row.setViewVisibility(GRID_PROGRESS_IDS[index], if (showBar) View.VISIBLE else View.GONE)
            if (showBar) {
                row.setImageViewBitmap(
                    GRID_PROGRESS_IDS[index],
                    WidgetBitmaps.progress(percent, theme.track, theme.accent)
                )
            }

            val buttonBg = WidgetBitmaps.circle(theme.surface, 40)
            row.setImageViewBitmap(GRID_MINUS_BG_IDS[index], buttonBg)
            row.setImageViewBitmap(GRID_PLUS_BG_IDS[index], buttonBg)
            row.setTextColor(GRID_MINUS_TEXT_IDS[index], theme.text)
            row.setTextColor(GRID_PLUS_TEXT_IDS[index], theme.text)

            if (interactive) {
                row.setOnClickPendingIntent(slotId, openItemIntent(widgetId, item.id))
                row.setOnClickPendingIntent(GRID_MINUS_IDS[index], adjustIntent(widgetId, item.id, -1))
                row.setOnClickPendingIntent(GRID_PLUS_IDS[index], adjustIntent(widgetId, item.id, 1))
            }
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

        // Must match the vertical sizes used in widget_root.xml / widget_row.xml / widget_grid_row.xml.
        private const val DEFAULT_WIDTH = 320
        private const val DEFAULT_HEIGHT = 306
        private const val ROOT_RADIUS_DP = 20f
        // Must match widget_root.xml padding (10dp top/bottom + 38dp header + 4dp rows margin).
        private const val BASE_HEIGHT = 62
        // Header hidden: 8dp top/bottom padding + 4dp rows margin.
        private const val COMPACT_BASE_HEIGHT = 20
        private const val COMPACT_PADDING_DP = 8
        private const val ROW_HEIGHT = 50
        private const val GRID_ROW_HEIGHT = 44
        private const val FOOTER_HEIGHT = 44
        private const val EMPTY_NO_FOOTER = 110
        private const val TOLERANCE = 4
        private const val HORIZONTAL_PADDING = 28
        private const val GRID_GAP = 4
        private const val MIN_CELL_WIDTH = 70
        private const val TITLE_MIN_CELL_WIDTH = 96
        private const val BAR_MIN_CELL_WIDTH = 80

        // Widget covers stay small so the RemoteViews payload is well under the Binder limit.
        private const val COVER_WIDTH = 120
        private const val COVER_HEIGHT = 160
        private const val GRID_COVER_WIDTH = 84
        private const val GRID_COVER_HEIGHT = 112

        /**
         * Chooses columns, visible rows, footer, how many items are shown and whether
         * the header stays visible. Pure function kept on the companion so it can be
         * covered by JVM tests.
         */
        internal fun planFor(widthDp: Int, heightDp: Int, count: Int): WidgetPlan {
            val total = count.coerceIn(0, ProgressRules.MAX_ACTIVE)
            if (heightDp <= 0) {
                return if (total == 0) {
                    WidgetPlan(1, 0, true, 0, true)
                } else {
                    WidgetPlan(1, total, true, total, true)
                }
            }
            if (total == 0) {
                val footer = heightDp >= EMPTY_NO_FOOTER + FOOTER_HEIGHT - TOLERANCE
                return WidgetPlan(1, 0, footer, 0, true)
            }

            val singleRowsFit = maxOf(1, (heightDp - BASE_HEIGHT + TOLERANCE) / ROW_HEIGHT)
            if (singleRowsFit >= total) {
                val footer = heightDp >= requiredHeight(total, grid = false, header = true) + FOOTER_HEIGHT - TOLERANCE
                return WidgetPlan(1, total, footer, total, true)
            }

            val effectiveWidth = if (widthDp > 0) widthDp else DEFAULT_WIDTH
            val maxColumns = maxColumnsFor(effectiveWidth)
            if (maxColumns >= 2) {
                val withHeader = gridPlan(heightDp, total, maxColumns, header = true)
                val withoutHeader = gridPlan(heightDp, total, maxColumns, header = false)
                // Hiding the header is only worth it when it fits at least one extra item.
                val best = if (withoutHeader != null && (withHeader == null || withoutHeader.shown > withHeader.shown)) {
                    withoutHeader
                } else {
                    withHeader
                }
                if (best != null && best.shown > 0) return best
            }

            val rows = minOf(singleRowsFit, total)
            val footer = heightDp >= requiredHeight(rows, grid = false, header = true) + FOOTER_HEIGHT - TOLERANCE
            return WidgetPlan(1, rows, footer, rows, true)
        }

        private fun gridPlan(heightDp: Int, total: Int, maxColumns: Int, header: Boolean): WidgetPlan? {
            val base = baseHeight(header)
            val rowsFit = maxOf(1, (heightDp - base + TOLERANCE) / GRID_ROW_HEIGHT)
            var best: WidgetPlan? = null
            for (columns in 2..maxColumns) {
                val rowsNeeded = (total + columns - 1) / columns
                val rows = minOf(rowsFit, rowsNeeded)
                val shown = minOf(total, columns * rows)
                if (best == null || shown > best.shown) {
                    val footer = heightDp >= base + rows * GRID_ROW_HEIGHT + FOOTER_HEIGHT - TOLERANCE
                    best = WidgetPlan(columns, rows, footer, shown, header)
                }
                if (shown == total) {
                    // Smallest column count that shows every active item.
                    break
                }
            }
            return best
        }

        private fun baseHeight(header: Boolean): Int = if (header) BASE_HEIGHT else COMPACT_BASE_HEIGHT

        private fun maxColumnsFor(widthDp: Int): Int {
            val content = widthDp - HORIZONTAL_PADDING
            var best = 1
            for (columns in 2..ProgressRules.MAX_ACTIVE) {
                val cell = (content - (columns - 1) * GRID_GAP) / columns
                if (cell >= MIN_CELL_WIDTH) best = columns
            }
            return best
        }

        private fun cellWidthFor(widthDp: Int, columns: Int): Int {
            val content = maxOf(0, widthDp - HORIZONTAL_PADDING)
            return (content - (columns - 1) * GRID_GAP) / columns
        }

        internal fun showTitleFor(cellWidthDp: Int): Boolean = cellWidthDp >= TITLE_MIN_CELL_WIDTH

        internal fun showBarFor(cellWidthDp: Int): Boolean = cellWidthDp >= BAR_MIN_CELL_WIDTH

        private fun requiredHeight(rows: Int, grid: Boolean, header: Boolean): Int {
            return baseHeight(header) + (if (grid) GRID_ROW_HEIGHT else ROW_HEIGHT) * rows
        }

        private val GRID_SLOT_IDS = intArrayOf(
            R.id.grid_slot_0, R.id.grid_slot_1, R.id.grid_slot_2, R.id.grid_slot_3
        )
        private val GRID_COVER_IDS = intArrayOf(
            R.id.grid_cover_0, R.id.grid_cover_1, R.id.grid_cover_2, R.id.grid_cover_3
        )
        private val GRID_TITLE_IDS = intArrayOf(
            R.id.grid_title_0, R.id.grid_title_1, R.id.grid_title_2, R.id.grid_title_3
        )
        private val GRID_PERCENT_IDS = intArrayOf(
            R.id.grid_percent_0, R.id.grid_percent_1, R.id.grid_percent_2, R.id.grid_percent_3
        )
        private val GRID_PROGRESS_IDS = intArrayOf(
            R.id.grid_progress_0, R.id.grid_progress_1, R.id.grid_progress_2, R.id.grid_progress_3
        )
        private val GRID_MINUS_IDS = intArrayOf(
            R.id.grid_minus_0, R.id.grid_minus_1, R.id.grid_minus_2, R.id.grid_minus_3
        )
        private val GRID_MINUS_BG_IDS = intArrayOf(
            R.id.grid_minus_bg_0, R.id.grid_minus_bg_1, R.id.grid_minus_bg_2, R.id.grid_minus_bg_3
        )
        private val GRID_MINUS_TEXT_IDS = intArrayOf(
            R.id.grid_minus_text_0, R.id.grid_minus_text_1, R.id.grid_minus_text_2, R.id.grid_minus_text_3
        )
        private val GRID_PLUS_IDS = intArrayOf(
            R.id.grid_plus_0, R.id.grid_plus_1, R.id.grid_plus_2, R.id.grid_plus_3
        )
        private val GRID_PLUS_BG_IDS = intArrayOf(
            R.id.grid_plus_bg_0, R.id.grid_plus_bg_1, R.id.grid_plus_bg_2, R.id.grid_plus_bg_3
        )
        private val GRID_PLUS_TEXT_IDS = intArrayOf(
            R.id.grid_plus_text_0, R.id.grid_plus_text_1, R.id.grid_plus_text_2, R.id.grid_plus_text_3
        )

        val FOOTER_BG_IDS = intArrayOf(
            R.id.footer_bg_0, R.id.footer_bg_1, R.id.footer_bg_2
        )
        val FOOTER_COUNT_IDS = intArrayOf(
            R.id.footer_count_0, R.id.footer_count_1, R.id.footer_count_2
        )
        val FOOTER_LABEL_IDS = intArrayOf(
            R.id.footer_label_0, R.id.footer_label_1, R.id.footer_label_2
        )
    }
}
