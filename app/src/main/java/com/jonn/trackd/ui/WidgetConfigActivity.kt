package com.jonn.trackd.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.jonn.trackd.AppGraph
import com.jonn.trackd.R
import com.jonn.trackd.data.MediaCategory
import com.jonn.trackd.data.MediaItem
import com.jonn.trackd.data.MediaStatus
import com.jonn.trackd.data.ProgressUnit
import com.jonn.trackd.graph
import com.jonn.trackd.theme.TextTone
import com.jonn.trackd.theme.ThemeResolver
import com.jonn.trackd.theme.WidgetConfig
import com.jonn.trackd.theme.WidgetPreset
import com.jonn.trackd.theme.WidgetPresets
import com.jonn.trackd.widget.WidgetConfigStore
import com.jonn.trackd.widget.WidgetRenderer
import com.jonn.trackd.widget.WidgetUpdater
import java.util.Locale

class WidgetConfigActivity : Activity() {
    private lateinit var appGraph: AppGraph
    private lateinit var store: WidgetConfigStore
    private lateinit var renderer: WidgetRenderer

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var config: WidgetConfig = WidgetPresets.default
    private var previewItems: List<MediaItem> = emptyList()
    private var saving = false

    private lateinit var previewHost: FrameLayout
    private lateinit var presetContainer: LinearLayout
    private lateinit var bgSwatches: LinearLayout
    private lateinit var accentSwatches: LinearLayout
    private lateinit var opacitySeek: SeekBar
    private lateinit var opacityValue: TextView
    private lateinit var toneAuto: TextView
    private lateinit var toneLight: TextView
    private lateinit var toneDark: TextView
    private lateinit var btnSave: TextView
    private lateinit var btnCancel: TextView
    private lateinit var btnBack: TextView

    private val presetChips = ArrayList<Pair<WidgetPreset, TextView>>()
    private val toneChips = LinkedHashMap<TextTone, TextView>()
    private val handler = Handler(Looper.getMainLooper())
    private val previewRunnable = Runnable { renderPreview() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_widget_config)
        Ui.edgeToEdge(this, findViewById(R.id.screen_root))

        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }

        appGraph = applicationContext.graph
        store = WidgetConfigStore(this)
        renderer = WidgetRenderer(this)
        config = savedConfig(savedInstanceState) ?: store.getConfig(widgetId)
        previewItems = sampleItems()

        previewHost = findViewById(R.id.preview_host)
        presetContainer = findViewById(R.id.preset_container)
        bgSwatches = findViewById(R.id.bg_swatches)
        accentSwatches = findViewById(R.id.accent_swatches)
        opacitySeek = findViewById(R.id.opacity_seek)
        opacityValue = findViewById(R.id.opacity_value)
        toneAuto = findViewById(R.id.tone_auto)
        toneLight = findViewById(R.id.tone_light)
        toneDark = findViewById(R.id.tone_dark)
        btnSave = findViewById(R.id.btn_save)
        btnCancel = findViewById(R.id.btn_cancel)
        btnBack = findViewById(R.id.btn_back)

        buildPresetChips()
        setupToneChips()
        setupOpacitySlider()

        btnBack.setOnClickListener { cancel() }
        btnCancel.setOnClickListener { cancel() }
        btnSave.setOnClickListener { save() }

        refreshUi()

        appGraph.runAsync({ appGraph.repository.listSync(MediaStatus.ACTIVE) }) { active ->
            if (active.isNotEmpty()) {
                previewItems = active
                schedulePreview()
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(previewRunnable)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_BG, config.backgroundColor)
        outState.putInt(KEY_ACCENT, config.accentColor)
        outState.putInt(KEY_OPACITY, config.opacity)
        outState.putString(KEY_TONE, config.textTone.name)
    }

    private fun savedConfig(state: Bundle?): WidgetConfig? {
        if (state == null || !state.containsKey(KEY_BG)) return null
        val tone = runCatching { TextTone.valueOf(state.getString(KEY_TONE).orEmpty()) }
            .getOrDefault(TextTone.AUTO)
        return WidgetConfig(
            backgroundColor = state.getInt(KEY_BG),
            accentColor = state.getInt(KEY_ACCENT),
            opacity = state.getInt(KEY_OPACITY, 100),
            textTone = tone
        )
    }

    private fun buildPresetChips() {
        presetContainer.removeAllViews()
        presetChips.clear()
        for (preset in WidgetPresets.all) {
            val chip = createPillChip(getString(preset.nameRes), false)
            chip.setOnClickListener {
                config = config.copy(
                    backgroundColor = preset.config.backgroundColor,
                    accentColor = preset.config.accentColor,
                    textTone = preset.config.textTone
                )
                refreshUi()
            }
            presetChips.add(preset to chip)
            presetContainer.addView(chip)
        }
    }

    private fun setupToneChips() {
        toneChips[TextTone.AUTO] = toneAuto
        toneChips[TextTone.LIGHT] = toneLight
        toneChips[TextTone.DARK] = toneDark
        toneChips.forEach { (tone, chip) ->
            chip.setOnClickListener {
                config = config.copy(textTone = tone)
                refreshUi()
            }
        }
    }

    private fun setupOpacitySlider() {
        opacitySeek.max = 100
        opacitySeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val newOpacity = 100 - progress
                if (newOpacity != config.opacity) {
                    config = config.copy(opacity = newOpacity)
                    opacityValue.text = "$progress%"
                    schedulePreview()
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    private fun refreshUi() {
        presetChips.forEach { (preset, chip) ->
            styleChip(
                chip,
                preset.config.backgroundColor == config.backgroundColor &&
                    preset.config.accentColor == config.accentColor
            )
        }
        toneChips.forEach { (tone, chip) -> styleChip(chip, tone == config.textTone) }
        renderSwatchRow(bgSwatches, BG_QUICK_COLORS, config.backgroundColor, isBackground = true)
        renderSwatchRow(accentSwatches, ACCENT_QUICK_COLORS, config.accentColor, isBackground = false)

        val transparency = 100 - config.opacity.coerceIn(0, 100)
        if (opacitySeek.progress != transparency) opacitySeek.progress = transparency
        opacityValue.text = "$transparency%"
        schedulePreview()
    }

    private fun renderSwatchRow(container: LinearLayout, colors: IntArray, selectedColor: Int, isBackground: Boolean) {
        container.removeAllViews()
        for (color in colors) {
            container.addView(createSwatch(color, color == selectedColor) {
                config = if (isBackground) config.copy(backgroundColor = color) else config.copy(accentColor = color)
                refreshUi()
            })
        }
        val customSelected = colors.none { it == selectedColor }
        val customChip = createPillChip(getString(R.string.config_custom), customSelected)
        customChip.setOnClickListener {
            ColorPickerDialog.show(this, selectedColor) { picked ->
                config = if (isBackground) config.copy(backgroundColor = picked) else config.copy(accentColor = picked)
                refreshUi()
            }
        }
        container.addView(customChip)
    }

    private fun createSwatch(color: Int, selected: Boolean, onClick: () -> Unit): FrameLayout {
        val frame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(42f)).apply { marginEnd = dp(8f) }
            isClickable = true
            isFocusable = true
            contentDescription = String.format(Locale.US, "#%06X", color and 0xFFFFFF)
            setOnClickListener { onClick() }
        }
        val rgb = color and 0xFFFFFF
        val circle = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(34f), dp(34f), Gravity.CENTER)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF000000.toInt() or rgb)
                setStroke(
                    if (selected) dp(2f) else dp(1f),
                    if (selected) getColor(R.color.text_primary) else 0x40FFFFFF
                )
            }
        }
        frame.addView(circle)
        if (selected) {
            val light = 0xF8EFEC
            val dark = 0x1B1012
            val foreground = if (ThemeResolver.contrast(rgb, light) >= ThemeResolver.contrast(rgb, dark)) light else dark
            val check = TextView(this).apply {
                text = "✓"
                textSize = 15f
                gravity = Gravity.CENTER
                includeFontPadding = false
                setTextColor(0xFF000000.toInt() or foreground)
                layoutParams = FrameLayout.LayoutParams(dp(34f), dp(34f), Gravity.CENTER)
            }
            frame.addView(check)
        }
        return frame
    }

    private fun createPillChip(label: String, selected: Boolean): TextView = TextView(this).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        setPadding(dp(14f), dp(9f), dp(14f), dp(9f))
        isClickable = true
        isFocusable = true
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            marginEnd = dp(8f)
            gravity = Gravity.CENTER_VERTICAL
        }
        styleChip(this, selected)
    }

    private fun styleChip(chip: TextView, selected: Boolean) {
        chip.isSelected = selected
        chip.setBackgroundResource(if (selected) R.drawable.bg_filter_selected else R.drawable.bg_filter_unselected)
        chip.setTextColor(getColor(if (selected) R.color.on_accent else R.color.text_secondary))
    }

    private fun schedulePreview() {
        handler.removeCallbacks(previewRunnable)
        handler.postDelayed(previewRunnable, 40L)
    }

    private fun renderPreview() {
        if (isFinishing || isDestroyed) return
        val remoteViews = renderer.build(
            widgetId = widgetId,
            active = previewItems,
            config = config,
            heightDp = 306,
            widthDp = 320,
            interactive = false
        )
        previewHost.removeAllViews()
        val preview: View = remoteViews.apply(this, previewHost)
        previewHost.addView(preview)
    }

    private fun save() {
        if (saving) return
        saving = true
        btnSave.isEnabled = false
        btnSave.alpha = 0.55f
        btnCancel.isEnabled = false
        btnBack.isEnabled = false
        val snapshot = config
        appGraph.runAsync(
            work = {
                store.save(widgetId, snapshot)
                WidgetUpdater.updateOne(applicationContext, widgetId)
            },
            onMain = {
                val data = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                setResult(RESULT_OK, data)
                Toast.makeText(this, R.string.config_saved, Toast.LENGTH_SHORT).show()
                finish()
            },
            onError = {
                saving = false
                btnSave.isEnabled = true
                btnSave.alpha = 1f
                btnCancel.isEnabled = true
                btnBack.isEnabled = true
                Toast.makeText(this, R.string.save_error, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun cancel() {
        if (saving) return
        setResult(RESULT_CANCELED)
        finish()
    }

    private fun dp(value: Float): Int = Ui.dp(this, value)

    /** Placeholder items for the live preview when there are no active items yet. */
    private fun sampleItems(): List<MediaItem> = listOf(
        MediaItem(
            id = -1L, title = getString(R.string.sample_book_title), category = MediaCategory.BOOKS,
            unit = ProgressUnit.PAGES, total = 660, current = 214, step = 5, status = MediaStatus.ACTIVE
        ),
        MediaItem(
            id = -2L, title = "Hades II", category = MediaCategory.GAMES,
            unit = ProgressUnit.MINUTES, total = 12000, current = 2400, step = 30, status = MediaStatus.ACTIVE
        ),
        MediaItem(
            id = -3L, title = getString(R.string.sample_series_title), category = MediaCategory.SERIES,
            unit = ProgressUnit.EPISODES, total = 10, current = 4, step = 1, status = MediaStatus.ACTIVE
        ),
        MediaItem(
            id = -4L, title = "Andor", category = MediaCategory.SERIES,
            unit = ProgressUnit.EPISODES, total = 12, current = 5, step = 1, status = MediaStatus.ACTIVE
        )
    )

    companion object {
        private const val KEY_BG = "cfg_bg"
        private const val KEY_ACCENT = "cfg_accent"
        private const val KEY_OPACITY = "cfg_opacity"
        private const val KEY_TONE = "cfg_tone"

        private val BG_QUICK_COLORS = intArrayOf(
            0x4B1018, 0x1E1F22, 0x10233F, 0x173327, 0x2E1A47, 0x4A2712, 0xF3D7D6, 0xF3EFE7
        )
        private val ACCENT_QUICK_COLORS = intArrayOf(
            0xF6C6C0, 0x9AD1FF, 0x8FC7FF, 0xA8E6B8, 0xFFD58A, 0xF7B6C8, 0xFF8A80, 0x2F5D50
        )
    }
}
