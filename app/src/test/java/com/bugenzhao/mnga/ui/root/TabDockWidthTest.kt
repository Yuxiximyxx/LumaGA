package com.bugenzhao.mnga.ui.root

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Contract of the dock width: the per-count table of the 2026-12-06
 * layout spec (§4 — 2 tabs 224dp, 3 tabs 288dp, 4 tabs 320dp, 5+ tabs
 * the screen width − 32dp), capped at screen width − 32dp and at the
 * absolute [TabDockMaxWidth]. Before v1.8.10 the rule was the v1.7.2
 * hug-the-tabs formula (count × [TabDockSlotWidth] + inner padding).
 */
class TabDockWidthTest {

    @Test
    fun `two tabs take the spec table width`() {
        assertEquals(224.dp, tabDockWidth(2, 390.dp))
    }

    @Test
    fun `three tabs take the spec table width`() {
        assertEquals(288.dp, tabDockWidth(3, 390.dp))
    }

    @Test
    fun `four tabs take the spec table width`() {
        assertEquals(320.dp, tabDockWidth(4, 390.dp))
    }

    @Test
    fun `screen cap keeps 32dp of total margin`() {
        // 8 tabs ⇒ natural width is the screen width − 32 = 328dp.
        assertEquals(328.dp, tabDockWidth(8, 360.dp))
    }

    @Test
    fun `absolute cap wins on wide screens`() {
        assertEquals(TabDockMaxWidth, tabDockWidth(8, 1200.dp))
    }

    @Test
    fun `slot geometry constants stay in the unified range`() {
        assertEquals(72.dp, TabDockSlotWidth)
        assertEquals(6.dp, TabDockInnerPadding)
        assertEquals(68.dp, TabDockHeight)
    }

    @Test
    fun `bottom gap follows the spec`() {
        assertEquals(16.dp, TabDockBottomGap)
    }
}
