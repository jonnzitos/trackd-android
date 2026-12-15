package com.jonn.trackd.ui

import android.content.Context
import com.jonn.trackd.R
import com.jonn.trackd.data.MediaCategory
import com.jonn.trackd.data.MediaItem
import com.jonn.trackd.data.ProgressRules
import com.jonn.trackd.data.ProgressUnit
import com.jonn.trackd.data.SubtitleAbbreviations
import com.jonn.trackd.data.ValidationError

/**
 * Resolves the localized pieces of item text (category names, abbreviations and
 * validation messages) using the current configuration of [Context].
 */
object ItemText {
    fun pluralLabel(context: Context, category: MediaCategory): String =
        context.getString(category.labelRes)

    fun singularLabel(context: Context, category: MediaCategory): String =
        context.getString(category.singularRes)

    fun unitChip(context: Context, unit: ProgressUnit): String = context.getString(unit.chipLabelRes)

    fun unitAmount(context: Context, unit: ProgressUnit): String =
        context.getString(unit.amountLabelRes)

    /** e.g. "43% · 120/275 pág." (pt) or "43% · 120/275 pp." (en). */
    fun progressLine(context: Context, item: MediaItem): String =
        progressLine(context, item.current, item.total, item.unit, item.category)

    fun progressLine(context: Context, current: Int, total: Int, unit: ProgressUnit, category: MediaCategory): String {
        return ProgressRules.subtitle(
            current = current,
            total = total,
            unit = unit,
            categorySingular = singularLabel(context, category),
            abbreviations = SubtitleAbbreviations(
                pages = context.getString(R.string.abbrev_pages),
                episodes = context.getString(R.string.abbrev_episodes)
            )
        )
    }

    /** e.g. "Livro · 43% · 120/275 pág." for the list screen. */
    fun listSubtitle(context: Context, item: MediaItem): String {
        return context.getString(
            R.string.list_subtitle,
            singularLabel(context, item.category),
            progressLine(context, item)
        )
    }

    fun validationMessage(context: Context, error: ValidationError): String {
        val resId = when (error) {
            ValidationError.EMPTY_TITLE -> R.string.validation_empty_title
            ValidationError.TITLE_TOO_LONG -> R.string.validation_title_too_long
            ValidationError.TOTAL_NOT_POSITIVE -> R.string.validation_total_not_positive
            ValidationError.CURRENT_NEGATIVE -> R.string.validation_current_negative
            ValidationError.CURRENT_ABOVE_TOTAL -> R.string.validation_current_above_total
            ValidationError.STEP_NOT_POSITIVE -> R.string.validation_step_not_positive
            ValidationError.STEP_ABOVE_TOTAL -> R.string.validation_step_above_total
        }
        return context.getString(resId)
    }
}
