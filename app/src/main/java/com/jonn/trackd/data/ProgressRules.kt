package com.jonn.trackd.data

/** Reasons [ProgressRules.validate] can reject a form submission. */
enum class ValidationError {
    EMPTY_TITLE,
    TITLE_TOO_LONG,
    TOTAL_NOT_POSITIVE,
    CURRENT_NEGATIVE,
    CURRENT_ABOVE_TOTAL,
    STEP_NOT_POSITIVE,
    STEP_ABOVE_TOTAL
}

/** Localized abbreviations supplied by the UI layer when building subtitles. */
data class SubtitleAbbreviations(val pages: String, val episodes: String)

/** Pure progress rules shared by the app, the widget and JVM tests. */
object ProgressRules {
    const val MAX_ACTIVE = 4
    private const val MAX_TITLE_LENGTH = 120

    /** Floor percentage, except when the item is complete. */
    fun percent(current: Int, total: Int): Int {
        if (total <= 0) return 0
        val value = current.coerceIn(0, total)
        if (value >= total) return 100
        return ((value.toLong() * 100L) / total.toLong()).toInt().coerceIn(0, 99)
    }

    fun applyDelta(current: Int, step: Int, sign: Int, total: Int): Int {
        val delta = step * sign
        return (current + delta).coerceIn(0, total.coerceAtLeast(0))
    }

    /**
     * Compact line shown under the title in the app and in the widget.
     * Text that changes with the language ([categorySingular], [abbreviations])
     * is passed in by the caller so this function stays free of Android APIs.
     */
    fun subtitle(
        current: Int,
        total: Int,
        unit: ProgressUnit,
        categorySingular: String,
        abbreviations: SubtitleAbbreviations
    ): String {
        val pct = percent(current, total)
        return when (unit) {
            ProgressUnit.PERCENT -> "$pct% · $categorySingular"
            ProgressUnit.MINUTES ->
                "$pct% · ${formatDuration(current)}/${formatDuration(total)}"
            ProgressUnit.PAGES -> "$pct% · $current/$total ${abbreviations.pages}"
            ProgressUnit.EPISODES -> "$pct% · $current/$total ${abbreviations.episodes}"
        }
    }

    fun formatDuration(minutes: Int): String {
        val value = minutes.coerceAtLeast(0)
        val hours = value / 60
        val rest = value % 60
        return when {
            hours == 0 -> "${rest}min"
            rest == 0 -> "${hours}h"
            else -> "${hours}h${rest.toString().padStart(2, '0')}"
        }
    }

    /** Returns the first validation problem, or null when the values are valid. */
    fun validate(title: String, total: Int, current: Int, step: Int): ValidationError? {
        if (title.isBlank()) return ValidationError.EMPTY_TITLE
        if (title.trim().length > MAX_TITLE_LENGTH) return ValidationError.TITLE_TOO_LONG
        if (total <= 0) return ValidationError.TOTAL_NOT_POSITIVE
        if (current < 0) return ValidationError.CURRENT_NEGATIVE
        if (current > total) return ValidationError.CURRENT_ABOVE_TOTAL
        if (step <= 0) return ValidationError.STEP_NOT_POSITIVE
        if (step > total) return ValidationError.STEP_ABOVE_TOTAL
        return null
    }
}
