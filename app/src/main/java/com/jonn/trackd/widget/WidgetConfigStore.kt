package com.jonn.trackd.widget

import android.content.Context
import com.jonn.trackd.theme.TextTone
import com.jonn.trackd.theme.WidgetConfig
import com.jonn.trackd.theme.WidgetPresets
import org.json.JSONObject

/** Appearance settings, one JSON entry per appWidgetId, kept in SharedPreferences. */
class WidgetConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getConfig(widgetId: Int): WidgetConfig {
        val raw = prefs.getString(key(widgetId), null)
        return parse(raw) ?: getLastOrDefault()
    }

    fun getLastOrDefault(): WidgetConfig {
        return parse(prefs.getString(KEY_LAST, null)) ?: WidgetPresets.default
    }

    fun save(widgetId: Int, config: WidgetConfig) {
        val json = encode(config)
        prefs.edit().putString(key(widgetId), json).putString(KEY_LAST, json).apply()
    }

    fun remove(widgetIds: IntArray) {
        val editor = prefs.edit()
        for (id in widgetIds) editor.remove(key(id))
        editor.apply()
    }

    private fun key(widgetId: Int) = "widget_$widgetId"

    private fun encode(config: WidgetConfig): String = JSONObject().apply {
        put("bg", config.backgroundColor and 0xFFFFFF)
        put("accent", config.accentColor and 0xFFFFFF)
        put("opacity", config.opacity.coerceIn(0, 100))
        put("tone", config.textTone.name)
    }.toString()

    private fun parse(raw: String?): WidgetConfig? {
        if (raw.isNullOrBlank()) return null
        return try {
            val json = JSONObject(raw)
            val bg = json.optInt("bg", -1)
            val accent = json.optInt("accent", -1)
            if (bg < 0 || accent < 0) return null
            val tone = runCatching { TextTone.valueOf(json.optString("tone", TextTone.AUTO.name)) }
                .getOrDefault(TextTone.AUTO)
            WidgetConfig(
                backgroundColor = bg and 0xFFFFFF,
                accentColor = accent and 0xFFFFFF,
                opacity = json.optInt("opacity", 100).coerceIn(0, 100),
                textTone = tone
            )
        } catch (_: Throwable) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "widget_configs"
        private const val KEY_LAST = "last_theme"
    }
}
