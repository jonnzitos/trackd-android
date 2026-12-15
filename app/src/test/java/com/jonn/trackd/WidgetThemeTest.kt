package com.jonn.trackd

import com.jonn.trackd.theme.TextTone
import com.jonn.trackd.theme.ThemeResolver
import com.jonn.trackd.theme.WidgetConfig
import com.jonn.trackd.theme.WidgetPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetThemeTest {

    private val lightText = 0xFFF8EFEC.toInt()
    private val darkText = 0xFF1B1012.toInt()

    @Test
    fun defaultPresetUsesLightText() {
        val resolved = ThemeResolver.resolve(WidgetPresets.default)
        assertEquals(0xFF4B1018.toInt(), resolved.background)
        assertEquals(lightText, resolved.text)
        assertEquals(0xFFF6C6C0.toInt(), resolved.accent)
    }

    @Test
    fun lightBackgroundPicksDarkText() {
        // "Papel" preset: 0xF3EFE7 background. Names come from string resources.
        val paper = WidgetPresets.all.first { it.config.backgroundColor == 0xF3EFE7 }.config
        val resolved = ThemeResolver.resolve(paper)
        assertEquals(darkText, resolved.text)
    }

    @Test
    fun opacityControlsBackgroundAndSurfaceAlpha() {
        val transparent = ThemeResolver.resolve(WidgetConfig(0x4B1018, 0xF6C6C0, opacity = 0))
        assertEquals(0, transparent.background ushr 24)
        assertEquals(0, transparent.surface ushr 24)
        assertEquals(255, transparent.accent ushr 24)
        assertEquals(255, transparent.text ushr 24)

        val half = ThemeResolver.resolve(WidgetConfig(0x4B1018, 0xF6C6C0, opacity = 50))
        assertEquals(128, half.background ushr 24)
        assertEquals(128, half.surface ushr 24)
    }

    @Test
    fun manualTextToneOverridesAutomaticChoice() {
        val forcedDark = ThemeResolver.resolve(WidgetConfig(0x4B1018, 0xF6C6C0, textTone = TextTone.DARK))
        assertEquals(darkText, forcedDark.text)
        val forcedLight = ThemeResolver.resolve(WidgetConfig(0xF3EFE7, 0x2F5D50, textTone = TextTone.LIGHT))
        assertEquals(lightText, forcedLight.text)
    }

    @Test
    fun accentForegroundContrastsWithAccent() {
        val withLightAccent = ThemeResolver.resolve(WidgetConfig(0x4B1018, 0xF6C6C0))
        assertEquals(darkText, withLightAccent.onAccent)
        val withDarkAccent = ThemeResolver.resolve(WidgetConfig(0x4B1018, 0x101010))
        assertEquals(lightText, withDarkAccent.onAccent)
    }

    @Test
    fun colorMathHelpers() {
        assertEquals(0x80FF0000.toInt(), ThemeResolver.withAlpha(0xFF0000, 0.5f))
        assertEquals(0x808080, ThemeResolver.blend(0x000000, 0xFFFFFF, 0.5f))
        assertEquals(21.0, ThemeResolver.contrast(0x000000, 0xFFFFFF), 0.001)
        assertTrue(ThemeResolver.luminance(0x4B1018) < 0.1)
    }
}
