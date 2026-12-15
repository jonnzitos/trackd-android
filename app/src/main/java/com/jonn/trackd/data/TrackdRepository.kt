package com.jonn.trackd.data

import android.content.Context
import android.net.Uri
import com.jonn.trackd.widget.WidgetUpdater

/**
 * Single source of truth for item writes. Mutating methods are synchronous and
 * must be called on the graph's single IO thread. Every change refreshes all
 * home-screen widgets before returning.
 */
class TrackdRepository(context: Context) {
    private val appContext = context.applicationContext
    private val helper = TrackdDbHelper(appContext)
    private val covers = CoverStore(appContext)

    fun listSync(status: MediaStatus): List<MediaItem> = helper.queryByStatus(status)

    fun getSync(id: Long): MediaItem? = helper.getById(id)

    fun countActiveSync(): Int = helper.countActive()

    fun createSync(draft: NewItemDraft, coverUri: Uri?): SaveOutcome {
        val title = draft.title.trim()
        val percentUnit = draft.unit == ProgressUnit.PERCENT
        val total = if (percentUnit) 100 else draft.total
        val current = if (percentUnit) draft.current.coerceIn(0, 100) else draft.current
        if (ProgressRules.validate(title, total, current, draft.step) != null) {
            return SaveOutcome(OperationResult.INVALID)
        }

        val now = System.currentTimeMillis()
        val canStart = draft.addToActive && helper.countActive() < ProgressRules.MAX_ACTIVE
        var item = MediaItem(
            title = title,
            category = draft.category,
            unit = draft.unit,
            total = total,
            current = current,
            step = draft.step,
            status = if (canStart) MediaStatus.ACTIVE else MediaStatus.BACKLOG,
            createdAt = now,
            startedAt = if (canStart) now else null
        )

        val id = helper.insert(item)
        item = item.copy(id = id)
        var coverFailed = false
        if (coverUri != null) {
            val fileName = covers.saveFromUri(id, coverUri)
            if (fileName != null) {
                item = item.copy(coverFileName = fileName)
                helper.update(item)
            } else {
                coverFailed = true
            }
        }
        notifyChanged()
        return SaveOutcome(OperationResult.OK, id, coverFailed)
    }

    fun saveSync(
        item: MediaItem,
        action: ItemAction,
        newCoverUri: Uri?,
        removeCover: Boolean
    ): SaveOutcome {
        val existing = helper.getById(item.id) ?: return SaveOutcome(OperationResult.NOT_FOUND)
        val title = item.title.trim()
        val percentUnit = item.unit == ProgressUnit.PERCENT
        val total = if (percentUnit) 100 else item.total
        var current = if (percentUnit) item.current.coerceIn(0, 100) else item.current
        if (ProgressRules.validate(title, total, current, item.step) != null) {
            return SaveOutcome(OperationResult.INVALID)
        }

        val now = System.currentTimeMillis()
        var status = existing.status
        var startedAt = existing.startedAt
        var completedAt = existing.completedAt

        when (action) {
            ItemAction.NONE -> Unit
            ItemAction.START -> if (existing.status == MediaStatus.BACKLOG) {
                if (helper.countActive() >= ProgressRules.MAX_ACTIVE) {
                    return SaveOutcome(OperationResult.LIMIT_REACHED)
                }
                status = MediaStatus.ACTIVE
                startedAt = now
                completedAt = null
            }

            ItemAction.COMPLETE -> if (existing.status == MediaStatus.ACTIVE) {
                status = MediaStatus.COMPLETED
                current = total
                completedAt = now
            }

            ItemAction.MOVE_TO_BACKLOG -> if (existing.status == MediaStatus.ACTIVE) {
                status = MediaStatus.BACKLOG
                startedAt = null
                completedAt = null
            }

            ItemAction.REOPEN -> if (existing.status == MediaStatus.COMPLETED) {
                status = MediaStatus.BACKLOG
                current = 0
                startedAt = null
                completedAt = null
            }
        }

        var coverFile = existing.coverFileName
        var coverFailed = false
        if (newCoverUri != null) {
            val saved = covers.saveFromUri(existing.id, newCoverUri)
            if (saved != null) coverFile = saved else coverFailed = true
        } else if (removeCover) {
            covers.delete(coverFile)
            coverFile = null
        }

        val updated = existing.copy(
            title = title,
            category = item.category,
            coverFileName = coverFile,
            unit = item.unit,
            total = total,
            current = current,
            step = item.step,
            status = status,
            startedAt = startedAt,
            completedAt = completedAt
        )
        helper.update(updated)
        notifyChanged()
        return SaveOutcome(OperationResult.OK, updated.id, coverFailed)
    }

    /** Used by the widget's -/+ buttons. Keeps 100% items active until confirmed in the app. */
    fun adjustProgressSync(itemId: Long, sign: Int): OperationResult {
        val item = helper.getById(itemId) ?: return OperationResult.NOT_FOUND
        if (item.status != MediaStatus.ACTIVE) return OperationResult.INVALID
        val next = ProgressRules.applyDelta(item.current, item.step, sign, item.total)
        if (next == item.current) return OperationResult.OK
        helper.update(item.copy(current = next))
        notifyChanged()
        return OperationResult.OK
    }

    fun deleteSync(itemId: Long): OperationResult {
        val item = helper.getById(itemId) ?: return OperationResult.NOT_FOUND
        covers.delete(item.coverFileName)
        helper.delete(itemId)
        notifyChanged()
        return OperationResult.OK
    }

    private fun notifyChanged() {
        WidgetUpdater.updateAll(appContext)
    }
}
