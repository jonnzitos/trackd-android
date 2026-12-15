package com.jonn.trackd.ui

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.WindowInsets

object Ui {
    /**
     * On Android 11+ the app draws edge-to-edge and applies system-bar/IME insets
     * as padding on [root]. On Android 8-10 the platform handles system bars and
     * adjustResize handles the keyboard.
     */
    fun edgeToEdge(activity: Activity, root: View, includeIme: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val window = activity.window
        window.setDecorFitsSystemWindows(false)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        window.isNavigationBarContrastEnforced = false
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val ime = if (includeIme) insets.getInsets(WindowInsets.Type.ime()).bottom else 0
            view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime))
            insets
        }
        root.requestApplyInsets()
    }

    fun dp(context: Context, value: Float): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()
}
