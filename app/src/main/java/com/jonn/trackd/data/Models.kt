package com.jonn.trackd.data

import com.jonn.trackd.R

/**
 * Fixed media categories. Labels live in string resources so the UI can follow
 * the system language (Portuguese is the default, English is in values-en).
 */
enum class MediaCategory(
    val labelRes: Int,
    val singularRes: Int,
    val placeholderColor: Int,
    val defaultUnit: ProgressUnit
) {
    BOOKS(R.string.category_books, R.string.category_books_singular, 0x7B5E57, ProgressUnit.PAGES),
    GAMES(R.string.category_games, R.string.category_games_singular, 0x4F5D95, ProgressUnit.MINUTES),
    MOVIES(R.string.category_movies, R.string.category_movies_singular, 0x9C3B3B, ProgressUnit.MINUTES),
    SERIES(R.string.category_series, R.string.category_series_singular, 0x6A4C93, ProgressUnit.EPISODES),
    PODCASTS(R.string.category_podcasts, R.string.category_podcasts_singular, 0x1F6F78, ProgressUnit.EPISODES);

    companion object {
        fun fromKey(key: String?): MediaCategory =
            entries.firstOrNull { it.name == key } ?: BOOKS
    }
}

enum class ProgressUnit(val chipLabelRes: Int, val defaultStep: Int, val amountLabelRes: Int) {
    PAGES(R.string.unit_pages_label, 5, R.string.unit_pages_amount),
    MINUTES(R.string.unit_minutes_label, 30, R.string.unit_minutes_amount),
    EPISODES(R.string.unit_episodes_label, 1, R.string.unit_episodes_amount),
    PERCENT(R.string.unit_percent_label, 5, R.string.unit_percent_amount);

    companion object {
        fun fromKey(key: String?): ProgressUnit =
            entries.firstOrNull { it.name == key } ?: PAGES
    }
}

enum class MediaStatus {
    ACTIVE,
    BACKLOG,
    COMPLETED
}

data class MediaItem(
    val id: Long = 0L,
    val title: String,
    val category: MediaCategory,
    val coverFileName: String? = null,
    val unit: ProgressUnit,
    val total: Int,
    val current: Int,
    val step: Int,
    val status: MediaStatus,
    val createdAt: Long = 0L,
    val startedAt: Long? = null,
    val completedAt: Long? = null
)

/** Fields needed to create a new item; [addToActive] controls the initial status. */
data class NewItemDraft(
    val title: String,
    val category: MediaCategory,
    val unit: ProgressUnit,
    val total: Int,
    val current: Int,
    val step: Int,
    val addToActive: Boolean
)

enum class ItemAction {
    NONE,
    START,
    COMPLETE,
    MOVE_TO_BACKLOG,
    REOPEN
}

enum class OperationResult {
    OK,
    LIMIT_REACHED,
    NOT_FOUND,
    INVALID
}

data class SaveOutcome(
    val result: OperationResult,
    val itemId: Long = 0L,
    val coverFailed: Boolean = false
)
