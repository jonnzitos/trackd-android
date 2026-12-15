package com.jonn.trackd.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jonn.trackd.graph

/** Receives widget -/+ clicks and updates SQLite + all widgets without opening the app. */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_ADJUST) return
        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
        val sign = intent.getIntExtra(EXTRA_SIGN, 0)
        if (itemId <= 0L || (sign != -1 && sign != 1)) return

        val pending = goAsync()
        val graph = context.applicationContext.graph
        graph.io.execute {
            try {
                graph.repository.adjustProgressSync(itemId, sign)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ADJUST = "com.jonn.trackd.action.ADJUST"
        const val EXTRA_ITEM_ID = "item_id"
        const val EXTRA_SIGN = "sign"
    }
}
