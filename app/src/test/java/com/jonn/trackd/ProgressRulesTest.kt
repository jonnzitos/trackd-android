package com.jonn.trackd

import com.jonn.trackd.data.ProgressRules
import com.jonn.trackd.data.ProgressUnit
import com.jonn.trackd.data.SubtitleAbbreviations
import com.jonn.trackd.data.ValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressRulesTest {

    private val ptWords = SubtitleAbbreviations(pages = "pág.", episodes = "eps.")
    private val enWords = SubtitleAbbreviations(pages = "pp.", episodes = "eps.")

    @Test
    fun percentFloorsUntilComplete() {
        assertEquals(0, ProgressRules.percent(0, 100))
        assertEquals(33, ProgressRules.percent(1, 3))
        assertEquals(99, ProgressRules.percent(999, 1000))
        assertEquals(100, ProgressRules.percent(1000, 1000))
        assertEquals(100, ProgressRules.percent(1200, 1000))
        assertEquals(0, ProgressRules.percent(50, 0))
        assertEquals(0, ProgressRules.percent(-5, 100))
    }

    @Test
    fun deltaIsClampedToRange() {
        assertEquals(30, ProgressRules.applyDelta(0, 30, 1, 200))
        assertEquals(200, ProgressRules.applyDelta(190, 30, 1, 200))
        assertEquals(0, ProgressRules.applyDelta(10, 30, -1, 200))
        assertEquals(0, ProgressRules.applyDelta(0, 5, -1, 0))
    }

    @Test
    fun durationIsCompact() {
        assertEquals("0min", ProgressRules.formatDuration(0))
        assertEquals("30min", ProgressRules.formatDuration(30))
        assertEquals("1h", ProgressRules.formatDuration(60))
        assertEquals("1h05", ProgressRules.formatDuration(65))
        assertEquals("9h", ProgressRules.formatDuration(540))
        assertEquals("200h", ProgressRules.formatDuration(12000))
    }

    @Test
    fun subtitleMatchesEachUnitInPortuguese() {
        assertEquals(
            "31% · Livro",
            ProgressRules.subtitle(31, 100, ProgressUnit.PERCENT, "Livro", ptWords)
        )
        assertEquals(
            "11% · 1h/9h",
            ProgressRules.subtitle(60, 540, ProgressUnit.MINUTES, "Jogo", ptWords)
        )
        assertEquals(
            "43% · 120/275 pág.",
            ProgressRules.subtitle(120, 275, ProgressUnit.PAGES, "Livro", ptWords)
        )
        assertEquals(
            "40% · 4/10 eps.",
            ProgressRules.subtitle(4, 10, ProgressUnit.EPISODES, "Série", ptWords)
        )
    }

    @Test
    fun subtitleUsesSuppliedLocalePiecesInEnglish() {
        assertEquals(
            "31% · Book",
            ProgressRules.subtitle(31, 100, ProgressUnit.PERCENT, "Book", enWords)
        )
        assertEquals(
            "43% · 120/275 pp.",
            ProgressRules.subtitle(120, 275, ProgressUnit.PAGES, "Book", enWords)
        )
        assertEquals(
            "40% · 4/10 eps.",
            ProgressRules.subtitle(4, 10, ProgressUnit.EPISODES, "Series", enWords)
        )
    }

    @Test
    fun validationAcceptsValidValuesAndReportsSpecificErrors() {
        assertNull(ProgressRules.validate("Duna", 100, 10, 5))
        assertEquals(ValidationError.EMPTY_TITLE, ProgressRules.validate("   ", 100, 0, 5))
        assertEquals(ValidationError.TITLE_TOO_LONG, ProgressRules.validate("x".repeat(121), 100, 0, 5))
        assertEquals(ValidationError.TOTAL_NOT_POSITIVE, ProgressRules.validate("Duna", 0, 0, 5))
        assertEquals(ValidationError.CURRENT_NEGATIVE, ProgressRules.validate("Duna", 100, -1, 5))
        assertEquals(ValidationError.CURRENT_ABOVE_TOTAL, ProgressRules.validate("Duna", 100, 101, 5))
        assertEquals(ValidationError.STEP_NOT_POSITIVE, ProgressRules.validate("Duna", 100, 0, 0))
        assertEquals(ValidationError.STEP_ABOVE_TOTAL, ProgressRules.validate("Duna", 100, 0, 101))
    }
}
