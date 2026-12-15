package com.jonn.trackd

import com.jonn.trackd.widget.WidgetRenderer
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetRendererLayoutTest {

    @Test
    fun unknownHeightShowsEverything() {
        assertEquals(0 to true, WidgetRenderer.layoutFor(0, 0))
        assertEquals(3 to true, WidgetRenderer.layoutFor(-1, 3))
        assertEquals(4 to true, WidgetRenderer.layoutFor(0, 6))
    }

    @Test
    fun emptyStateShowsFooterOnlyWhenItFits() {
        assertEquals(0 to false, WidgetRenderer.layoutFor(149, 0))
        assertEquals(0 to true, WidgetRenderer.layoutFor(150, 0))
        assertEquals(0 to true, WidgetRenderer.layoutFor(306, 0))
    }

    @Test
    fun fourRowsNeedFullHeight() {
        // Total card: 4 rows + footer = 306dp, with 4dp tolerance.
        assertEquals(4 to true, WidgetRenderer.layoutFor(306, 4))
        assertEquals(4 to true, WidgetRenderer.layoutFor(302, 4))
        assertEquals(4 to false, WidgetRenderer.layoutFor(301, 4))
        assertEquals(4 to false, WidgetRenderer.layoutFor(258, 4))
        // 3 rows + footer needs 256dp (252 with tolerance).
        assertEquals(3 to true, WidgetRenderer.layoutFor(257, 4))
        assertEquals(3 to true, WidgetRenderer.layoutFor(252, 4))
        assertEquals(3 to false, WidgetRenderer.layoutFor(251, 4))
        assertEquals(3 to false, WidgetRenderer.layoutFor(208, 4))
        // 2 rows + footer needs 206dp (202 with tolerance).
        assertEquals(2 to true, WidgetRenderer.layoutFor(207, 4))
        assertEquals(2 to true, WidgetRenderer.layoutFor(202, 4))
        assertEquals(2 to false, WidgetRenderer.layoutFor(201, 4))
        assertEquals(2 to false, WidgetRenderer.layoutFor(158, 4))
        // 1 row + footer needs 156dp (152 with tolerance).
        assertEquals(1 to true, WidgetRenderer.layoutFor(157, 4))
        assertEquals(1 to true, WidgetRenderer.layoutFor(152, 4))
        assertEquals(1 to false, WidgetRenderer.layoutFor(151, 4))
        assertEquals(1 to true, WidgetRenderer.layoutFor(152, 1))
        assertEquals(1 to false, WidgetRenderer.layoutFor(108, 1))
    }

    @Test
    fun neverShowsMoreRowsThanActiveItems() {
        assertEquals(2 to true, WidgetRenderer.layoutFor(306, 2))
        assertEquals(1 to true, WidgetRenderer.layoutFor(306, 1))
        assertEquals(4 to true, WidgetRenderer.layoutFor(600, 6))
    }
}
