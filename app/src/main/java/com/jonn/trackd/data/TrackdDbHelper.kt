package com.jonn.trackd.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

/** Thin SQLite wrapper. All calls must run on the single IO thread. */
class TrackdDbHelper(context: Context) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {
    private val appContext = context.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                cover_file TEXT,
                unit TEXT NOT NULL,
                total INTEGER NOT NULL,
                current_value INTEGER NOT NULL,
                step INTEGER NOT NULL,
                status TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                started_at INTEGER,
                completed_at INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_items_status ON $TABLE(status)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Movies and podcasts were removed from the catalog. Delete those
            // items (and their cover files) instead of silently re-labeling them.
            deleteCategory(db, "MOVIES")
            deleteCategory(db, "PODCASTS")
        }
    }

    private fun deleteCategory(db: SQLiteDatabase, category: String) {
        val covers = ArrayList<String>()
        db.query(TABLE, arrayOf("cover_file"), "category = ?", arrayOf(category), null, null, null).use { c ->
            while (c.moveToNext()) {
                if (!c.isNull(0)) covers.add(c.getString(0))
            }
        }
        db.delete(TABLE, "category = ?", arrayOf(category))
        val coversDir = File(appContext.filesDir, "covers")
        covers.forEach { File(coversDir, it).delete() }
    }

    fun queryByStatus(status: MediaStatus): List<MediaItem> {
        val order = when (status) {
            MediaStatus.ACTIVE -> "started_at ASC, id ASC"
            MediaStatus.BACKLOG -> "created_at DESC, id DESC"
            MediaStatus.COMPLETED -> "completed_at DESC, id DESC"
        }
        val result = ArrayList<MediaItem>()
        readableDatabase.query(TABLE, COLUMNS, "status = ?", arrayOf(status.name), null, null, order).use { c ->
            while (c.moveToNext()) result.add(c.toItem())
        }
        return result
    }

    fun getById(id: Long): MediaItem? {
        readableDatabase.query(TABLE, COLUMNS, "id = ?", arrayOf(id.toString()), null, null, null).use { c ->
            return if (c.moveToFirst()) c.toItem() else null
        }
    }

    fun countActive(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE WHERE status = ?", arrayOf(MediaStatus.ACTIVE.name)).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun insert(item: MediaItem): Long {
        return writableDatabase.insertOrThrow(TABLE, null, item.toValues(includeId = false))
    }

    fun update(item: MediaItem): Int {
        return writableDatabase.update(TABLE, item.toValues(includeId = false), "id = ?", arrayOf(item.id.toString()))
    }

    fun delete(id: Long): Int {
        return writableDatabase.delete(TABLE, "id = ?", arrayOf(id.toString()))
    }

    private fun Cursor.toItem(): MediaItem {
        val startedIndex = getColumnIndexOrThrow("started_at")
        val completedIndex = getColumnIndexOrThrow("completed_at")
        return MediaItem(
            id = getLong(getColumnIndexOrThrow("id")),
            title = getString(getColumnIndexOrThrow("title")),
            category = MediaCategory.fromKey(getString(getColumnIndexOrThrow("category"))),
            coverFileName = getString(getColumnIndexOrThrow("cover_file")),
            unit = ProgressUnit.fromKey(getString(getColumnIndexOrThrow("unit"))),
            total = getInt(getColumnIndexOrThrow("total")),
            current = getInt(getColumnIndexOrThrow("current_value")),
            step = getInt(getColumnIndexOrThrow("step")),
            status = runCatching { MediaStatus.valueOf(getString(getColumnIndexOrThrow("status"))) }
                .getOrDefault(MediaStatus.BACKLOG),
            createdAt = getLong(getColumnIndexOrThrow("created_at")),
            startedAt = if (isNull(startedIndex)) null else getLong(startedIndex),
            completedAt = if (isNull(completedIndex)) null else getLong(completedIndex)
        )
    }

    private fun MediaItem.toValues(includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && id > 0) put("id", id)
        put("title", title)
        put("category", category.name)
        if (coverFileName == null) putNull("cover_file") else put("cover_file", coverFileName)
        put("unit", unit.name)
        put("total", total)
        put("current_value", current)
        put("step", step)
        put("status", status.name)
        put("created_at", createdAt)
        if (startedAt == null) putNull("started_at") else put("started_at", startedAt)
        if (completedAt == null) putNull("completed_at") else put("completed_at", completedAt)
    }

    companion object {
        private const val DB_NAME = "trackd.db"
        private const val DB_VERSION = 2
        private const val TABLE = "items"
        private val COLUMNS = arrayOf(
            "id", "title", "category", "cover_file", "unit", "total", "current_value", "step",
            "status", "created_at", "started_at", "completed_at"
        )
    }
}
