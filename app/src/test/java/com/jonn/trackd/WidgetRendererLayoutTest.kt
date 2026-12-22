package com.jonn.trackd

import com.jonn.trackd.widget.WidgetPlan
import com.jonn.trackd.widget.WidgetRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRendererLayoutTest {

    @Test
    fun unknownSizeShowsEverythingInOneColumn() {
        assertEquals(WidgetPlan(1, 0, true, 0, true), WidgetRenderer.planFor(0, 0, 0))
        assertEquals(WidgetPlan(1, 3, true, 3, true), WidgetRenderer.planFor(0, -1, 3))
        assertEquals(WidgetPlan(1, 4, true, 4, true), WidgetRenderer.planFor(0, 0, 6))
    }

    @Test
    fun emptyStateShowsFooterOnlyWhenItFits() {
        assertEquals(WidgetPlan(1, 0, false, 0, true), WidgetRenderer.planFor(320, 149, 0))
        assertEquals(WidgetPlan(1, 0, true, 0, true), WidgetRenderer.planFor(320, 150, 0))
        assertEquals(WidgetPlan(1, 0, true, 0, true), WidgetRenderer.planFor(320, 306, 0))
    }

    @Test
    fun tallWidgetKeepsSingleColumnWithFullRows() {
        // 4 rows + footer = 306dp with 4dp tolerance.
        assertEquals(WidgetPlan(1, 4, true, 4, true), WidgetRenderer.planFor(320, 306, 4))
        assertEquals(WidgetPlan(1, 4, true, 4, true), WidgetRenderer.planFor(320, 302, 4))
        assertEquals(WidgetPlan(1, 4, false, 4, true), WidgetRenderer.planFor(320, 301, 4))
        assertEquals(WidgetPlan(1, 4, false, 4, true), WidgetRenderer.planFor(320, 258, 4))
    }

    @Test
    fun compactGridHidesHeaderToShowAllFourItems() {
        // 2x2 minimum size: hiding the header frees room for a second grid row.
        assertEquals(WidgetPlan(2, 2, false, 4, false), WidgetRenderer.planFor(180, 110, 4))
        assertEquals(WidgetPlan(2, 2, false, 4, false), WidgetRenderer.planFor(250, 110, 4))
        // Three items also use the freed row instead of showing only two.
        assertEquals(WidgetPlan(2, 2, false, 3, false), WidgetRenderer.planFor(180, 110, 3))
        // Wide and short: four columns fit in one row, so the header stays.
        assertEquals(WidgetPlan(4, 1, false, 4, true), WidgetRenderer.planFor(320, 110, 4))
        // With only two items the header does not cost an extra item.
        assertEquals(WidgetPlan(2, 1, false, 2, true), WidgetRenderer.planFor(180, 110, 2))
    }

    @Test
    fun gridWithHeaderKeepsTwoRowsWhenHeightAllows() {
        // 2x2 rows + header need 150dp (with 4dp tolerance).
        assertEquals(WidgetPlan(2, 2, false, 4, true), WidgetRenderer.planFor(180, 154, 4))
        assertEquals(WidgetPlan(2, 2, false, 4, true), WidgetRenderer.planFor(250, 150, 4))
        // 320dp wide prefers 2 columns once two rows fit everything.
        assertEquals(WidgetPlan(2, 2, false, 4, true), WidgetRenderer.planFor(320, 150, 4))
    }

    @Test
    fun gridFooterAppearsOnlyWhenItFits() {
        // 2x2 grid with header needs 150dp; adding the footer needs 194dp.
        assertEquals(WidgetPlan(2, 2, true, 4, true), WidgetRenderer.planFor(320, 206, 4))
        assertEquals(WidgetPlan(2, 2, true, 4, true), WidgetRenderer.planFor(320, 190, 4))
        assertEquals(WidgetPlan(2, 2, false, 4, true), WidgetRenderer.planFor(320, 189, 4))
    }

    @Test
    fun neverShowsMoreItemsThanActive() {
        assertEquals(WidgetPlan(1, 2, true, 2, true), WidgetRenderer.planFor(320, 306, 2))
        assertEquals(WidgetPlan(1, 1, true, 1, true), WidgetRenderer.planFor(320, 306, 1))
        assertEquals(WidgetPlan(1, 4, true, 4, true), WidgetRenderer.planFor(320, 600, 6))
    }

    @Test
    fun narrowGridCellsDropTitleThenBar() {
        assertTrue(WidgetRenderer.showTitleFor(96))
        assertFalse(WidgetRenderer.showTitleFor(95))
        assertTrue(WidgetRenderer.showBarFor(80))
        assertFalse(WidgetRenderer.showBarFor(79))
    }
}
