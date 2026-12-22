package com.jonn.trackd.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.SeekBar
import com.jonn.trackd.R
import java.util.Locale
import kotlin.math.roundToInt

/** Small offline HSV + hexadecimal color picker built on platform SeekBars. */
object ColorPickerDialog {
    fun show(activity: Activity, initialColor: Int, onPicked: (Int) -> Unit) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_color_picker, null)
        val preview = view.findViewById<View>(R.id.picker_preview)
        val hue = view.findViewById<SeekBar>(R.id.picker_hue)
        val saturation = view.findViewById<SeekBar>(R.id.picker_saturation)
        val brightness = view.findViewById<SeekBar>(R.id.picker_brightness)
        val hex = view.findViewById<EditText>(R.id.picker_hex)

        val accent = ColorStateList.valueOf(activity.getColor(R.color.accent))
        val track = ColorStateList.valueOf(0x40FFFFFF)
        listOf(hue, saturation, brightness).forEach {
            it.progressTintList = accent
            it.thumbTintList = accent
            it.progressBackgroundTintList = track
        }

        var current = initialColor and 0xFFFFFF
        var updating = false
        val hsv = FloatArray(3)

        fun updatePreview() {
            preview.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12f * activity.resources.displayMetrics.density
                setColor(current)
                setStroke((1f * activity.resources.displayMetrics.density).roundToInt(), 0x40FFFFFF)
            }
        }

        fun formatHex(color: Int): String = String.format(Locale.US, "#%06X", color and 0xFFFFFF)

        fun slidersFromCurrent() {
            updating = true
            Color.colorToHSV(current, hsv)
            hue.progress = hsv[0].roundToInt().coerceIn(0, 360)
            saturation.progress = (hsv[1] * 100f).roundToInt().coerceIn(0, 100)
            brightness.progress = (hsv[2] * 100f).roundToInt().coerceIn(0, 100)
            updating = false
        }

        fun writeHex() {
            updating = true
            hex.setText(formatHex(current))
            hex.setSelection(hex.text.length)
            updating = false
        }

        fun colorFromSliders() {
            hsv[0] = (hue.progress % 360).toFloat()
            hsv[1] = saturation.progress / 100f
            hsv[2] = brightness.progress / 100f
            current = Color.HSVToColor(hsv) and 0xFFFFFF
            writeHex()
            updatePreview()
        }

        slidersFromCurrent()
        writeHex()
        updatePreview()

        val seekListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!updating && fromUser) colorFromSliders()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        }
        hue.setOnSeekBarChangeListener(seekListener)
        saturation.setOnSeekBarChangeListener(seekListener)
        brightness.setOnSeekBarChangeListener(seekListener)

        hex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (updating) return
                val raw = s?.toString()?.trim()?.removePrefix("#") ?: return
                if (raw.length != 6 || raw.any { it.digitToIntOrNull(16) == null }) return
                val parsed = raw.toLong(16).toInt() and 0xFFFFFF
                if (parsed != current) {
                    current = parsed
                    slidersFromCurrent()
                    updatePreview()
                }
            }
        })

        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.color_picker_title)
            .setView(view)
            .setNegativeButton(R.string.dialog_cancel, null)
            .setPositiveButton(R.string.color_picker_ok, null)
            .create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            onPicked(current)
            dialog.dismiss()
        }
    }
}
