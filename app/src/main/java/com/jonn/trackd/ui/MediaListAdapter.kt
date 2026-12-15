package com.jonn.trackd.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.jonn.trackd.TrackdApp
import com.jonn.trackd.R
import com.jonn.trackd.data.CoverStore
import com.jonn.trackd.data.MediaItem
import com.jonn.trackd.data.ProgressRules
import java.util.concurrent.ExecutorService

/** Lightweight ListView adapter with async, recycled-safe cover loading. */
class MediaListAdapter(context: Context, private val covers: CoverStore) : BaseAdapter() {
    private val appContext = context.applicationContext
    private val inflater = LayoutInflater.from(context)
    private val io: ExecutorService = (appContext as TrackdApp).graph.io
    private val main = Handler(Looper.getMainLooper())
    private val items = ArrayList<MediaItem>()

    fun submit(newItems: List<MediaItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun itemAt(position: Int): MediaItem = items[position]

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): Any = items[position]
    override fun getItemId(position: Int): Long = items[position].id
    override fun hasStableIds(): Boolean = true

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: inflater.inflate(R.layout.item_row, parent, false)
        val holder = (view.tag as? Holder) ?: Holder(view).also { view.tag = it }
        val item = items[position]

        holder.title.text = item.title
        holder.subtitle.text = ItemText.listSubtitle(appContext, item)
        holder.progress.progress = ProgressRules.percent(item.current, item.total)

        holder.cover.tag = item.id
        holder.cover.setImageBitmap(covers.placeholder(item.category, item.title, COVER_W, COVER_H))
        // Only memory lookups happen on the UI thread; disk decodes go to the IO thread.
        val cached = covers.cachedCover(item.coverFileName, COVER_W, COVER_H)
        if (cached != null) {
            holder.cover.setImageBitmap(cached)
        } else if (!item.coverFileName.isNullOrBlank()) {
            val fileName = item.coverFileName
            io.execute {
                val bitmap = covers.loadCover(fileName, COVER_W, COVER_H)
                if (bitmap != null) {
                    main.post {
                        if (holder.cover.tag == item.id) holder.cover.setImageBitmap(bitmap)
                    }
                }
            }
        }
        return view
    }

    private class Holder(view: View) {
        val cover: ImageView = view.findViewById(R.id.row_cover)
        val title: TextView = view.findViewById(R.id.row_title)
        val subtitle: TextView = view.findViewById(R.id.row_subtitle)
        val progress: ProgressBar = view.findViewById(R.id.row_progress)
    }

    companion object {
        private const val COVER_W = 192
        private const val COVER_H = 256
    }
}
