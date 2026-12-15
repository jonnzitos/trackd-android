package com.jonn.trackd.theme

import com.jonn.trackd.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class TextTone { AUTO, LIGHT, DARK }

/** Appearance of one widget. Colors are opaque RGB values (0xRRGGBB). */
data class WidgetConfig(
    val backgroundColor: Int,
    val accentColor: Int,
    val opacity: Int = 100,
    val textTone: TextTone = TextTone.AUTO
)

data class ResolvedTheme(
    val background: Int,
    val surface: Int,
    val text: Int,
    val textMuted: Int,
    val accent: Int,
    val onAccent: Int,
    val track: Int
)

/** [nameRes] points to a string resource so preset names follow the app language. */
data class WidgetPreset(val nameRes: Int, val config: WidgetConfig)

object WidgetPresets {
    val all: List<WidgetPreset> = listOf(
        WidgetPreset(R.string.preset_wine, WidgetConfig(0x4B1018, 0xF6C6C0)),
        WidgetPreset(R.string.preset_graphite, WidgetConfig(0x1E1F22, 0x9AD1FF)),
        WidgetPreset(R.string.preset_blue, WidgetConfig(0x10233F, 0x8FC7FF)),
        WidgetPreset(R.string.preset_green, WidgetConfig(0x173327, 0xA8E6B8)),
        WidgetPreset(R.string.preset_rose, WidgetConfig(0xF3D7D6, 0x9C3D58)),
        WidgetPreset(R.string.preset_paper, WidgetConfig(0xF3EFE7, 0x2F5D50))
    )

    val default: WidgetConfig = all.first().config
}

/** Pure color math shared by the RemoteViews renderer and JVM tests. */
object ThemeResolver {
    private const val LIGHT_TEXT = 0xF8EFEC
    private const val DARK_TEXT = 0x1B1012

    fun resolve(config: WidgetConfig): ResolvedTheme {
        val background = config.backgroundColor and 0xFFFFFF
        val accent = config.accentColor and 0xFFFFFF
        val opacity = config.opacity.coerceIn(0, 100) / 100f

        val text = when (config.textTone) {
            TextTone.LIGHT -> LIGHT_TEXT
            TextTone.DARK -> DARK_TEXT
            TextTone.AUTO -> if (contrast(LIGHT_TEXT, background) >= contrast(DARK_TEXT, background)) {
                LIGHT_TEXT
            } else {
                DARK_TEXT
            }
        }

        return ResolvedTheme(
            background = withAlpha(background, opacity),
            surface = withAlpha(blend(background, text, 0.09f), opacity),
            text = withAlpha(text, 1f),
            textMuted = withAlpha(text, 0.82f),
            accent = withAlpha(accent, 1f),
            onAccent = withAlpha(if (contrast(LIGHT_TEXT, accent) >= contrast(DARK_TEXT, accent)) LIGHT_TEXT else DARK_TEXT, 1f),
            track = withAlpha(text, 0.24f)
        )
    }

    fun withAlpha(rgb: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        return (a shl 24) or (rgb and 0xFFFFFF)
    }

    fun blend(from: Int, to: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val r = channel(from, 16) + (channel(to, 16) - channel(from, 16)) * f
        val g = channel(from, 8) + (channel(to, 8) - channel(from, 8)) * f
        val b = channel(from, 0) + (channel(to, 0) - channel(from, 0)) * f
        return (r.roundToInt() shl 16) or (g.roundToInt() shl 8) or b.roundToInt()
    }

    fun contrast(colorA: Int, colorB: Int): Double {
        val a = luminance(colorA)
        val b = luminance(colorB)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    fun luminance(rgb: Int): Double {
        return 0.2126 * linear(channel(rgb, 16)) +
            0.7152 * linear(channel(rgb, 8)) +
            0.0722 * linear(channel(rgb, 0))
    }

    private fun channel(color: Int, shift: Int): Int = (color shr shift) and 0xFF

    private fun linear(value: Int): Double {
        val s = value / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }
}
