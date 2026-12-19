package com.overwater.deepseekwidget.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetUpdateTest {
    @Test
    fun dynamicSizingUsesSmallerSideOfRectangularCell() {
        assertEquals(110f, WidgetUpdate.cardSideDp(110f, 138f, supportsDynamicSize = true), 0f)
        assertEquals(110f, WidgetUpdate.cardSideDp(138f, 110f, supportsDynamicSize = true), 0f)
    }

    @Test
    fun dynamicSizingUsesSquareSideDirectly() {
        assertEquals(125f, WidgetUpdate.cardSideDp(125f, 125f, supportsDynamicSize = true), 0f)
    }

    @Test
    fun olderSystemsUseFixedSquareSide() {
        assertEquals(110f, WidgetUpdate.cardSideDp(125f, 155f, supportsDynamicSize = false), 0f)
        assertEquals(WidgetUpdate.FALLBACK_CARD_SIDE_DP, WidgetUpdate.cardSideDp(110f, 110f, false), 0f)
    }

    @Test
    fun squareBitmapNeverExceedsSizeCaps() {
        val (w, h) = WidgetUpdate.targetSize(110f, 110f, 4f)
        assertEquals(w, h)
        assert(w.toLong() * h.toLong() <= WidgetUpdate.MAX_BITMAP_AREA_PX)
        assert(w <= WidgetUpdate.MAX_BITMAP_SIDE_PX && h <= WidgetUpdate.MAX_BITMAP_SIDE_PX)
    }
}
