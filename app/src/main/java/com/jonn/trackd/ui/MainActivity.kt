package com.jonn.trackd.ui

import android.app.Activity
import android.os.Bundle
import android.widget.ListView
import android.widget.TextView
import com.jonn.trackd.R
import com.jonn.trackd.data.MediaStatus
import com.jonn.trackd.graph

class MainActivity : Activity() {
    private lateinit var adapter: MediaListAdapter
    private lateinit var emptyTitle: TextView
    private lateinit var emptyHint: TextView
    private val filterButtons = HashMap<MediaStatus, TextView>()
    private var currentStatus = MediaStatus.ACTIVE
    private var loadToken = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Ui.edgeToEdge(this, findViewById(R.id.screen_root))

        val graph = applicationContext.graph
        adapter = MediaListAdapter(this, graph.coverStore)
        emptyTitle = findViewById(R.id.empty_title)
        emptyHint = findViewById(R.id.empty_hint)

        val list = findViewById<ListView>(R.id.list)
        list.adapter = adapter
        list.emptyView = findViewById(R.id.empty_state)
        list.setOnItemClickListener { _, _, position, _ ->
            startActivity(ItemFormActivity.intentForItem(this, adapter.itemAt(position).id))
        }

        filterButtons[MediaStatus.ACTIVE] = findViewById(R.id.filter_active)
        filterButtons[MediaStatus.BACKLOG] = findViewById(R.id.filter_backlog)
        filterButtons[MediaStatus.COMPLETED] = findViewById(R.id.filter_completed)
        filterButtons.forEach { (status, button) -> button.setOnClickListener { selectFilter(status) } }

        findViewById<TextView>(R.id.btn_add).setOnClickListener {
            startActivity(ItemFormActivity.intentForNew(this))
        }

        val initial = savedInstanceState?.getString(KEY_FILTER)
            ?.let { runCatching { MediaStatus.valueOf(it) }.getOrNull() }
            ?: MediaStatus.ACTIVE
        currentStatus = initial
        applyFilterStyle()
        updateEmptyText()
    }

    override fun onResume() {
        super.onResume()
        loadItems()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_FILTER, currentStatus.name)
    }

    private fun selectFilter(status: MediaStatus) {
        if (status == currentStatus) return
        currentStatus = status
        applyFilterStyle()
        updateEmptyText()
        loadItems()
    }

    private fun applyFilterStyle() {
        filterButtons.forEach { (status, button) ->
            val selected = status == currentStatus
            button.isSelected = selected
            button.setBackgroundResource(if (selected) R.drawable.bg_filter_selected else R.drawable.bg_filter_unselected)
            button.setTextColor(getColor(if (selected) R.color.on_accent else R.color.text_secondary))
        }
    }

    private fun updateEmptyText() {
        when (currentStatus) {
            MediaStatus.ACTIVE -> {
                emptyTitle.setText(R.string.empty_active_title)
                emptyHint.setText(R.string.empty_active_hint)
            }
            MediaStatus.BACKLOG -> {
                emptyTitle.setText(R.string.empty_backlog_title)
                emptyHint.setText(R.string.empty_backlog_hint)
            }
            MediaStatus.COMPLETED -> {
                emptyTitle.setText(R.string.empty_completed_title)
                emptyHint.setText(R.string.empty_completed_hint)
            }
        }
    }

    private fun loadItems() {
        val token = ++loadToken
        val status = currentStatus
        val graph = applicationContext.graph
        graph.runAsync({ graph.repository.listSync(status) }) { items ->
            if (token == loadToken && status == currentStatus) adapter.submit(items)
        }
    }

    companion object {
        private const val KEY_FILTER = "filter"
    }
}
