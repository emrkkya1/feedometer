package app.feedometer.ui.components

import androidx.compose.ui.unit.*
import org.junit.Assert.*
import org.junit.Test

class FmPopoverPositionTest {
    private val provider = FmPopoverPosition(8, 4)
    @Test fun belowAnchorInLtr() {
        assertEquals(IntOffset(40, 104), provider.calculatePosition(IntRect(40, 50, 140, 100), IntSize(400, 800), LayoutDirection.Ltr, IntSize(180, 200)))
    }
    @Test fun rightAlignedInRtl() {
        assertEquals(IntOffset(120, 104), provider.calculatePosition(IntRect(200, 50, 300, 100), IntSize(400, 800), LayoutDirection.Rtl, IntSize(180, 200)))
    }
    @Test fun flipsUpAndClampsHorizontalEdge() {
        assertEquals(IntOffset(212, 496), provider.calculatePosition(IntRect(350, 700, 390, 750), IntSize(400, 800), LayoutDirection.Ltr, IntSize(180, 200)))
    }
    @Test fun clampsAnchorAtWindowStart() {
        assertEquals(IntOffset(8, 8), provider.calculatePosition(IntRect(-30, -20, 20, 0), IntSize(400, 800), LayoutDirection.Rtl, IntSize(180, 200)))
    }
}
