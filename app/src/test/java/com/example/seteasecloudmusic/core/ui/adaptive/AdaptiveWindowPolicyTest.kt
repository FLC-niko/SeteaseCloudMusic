package com.example.seteasecloudmusic.core.ui.adaptive

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

class AdaptiveWindowPolicyTest {
    @Test fun duoKeepsHorizontalBarsOnlyForInnerPortraitAndTabletop() {
        assertTrue(AdaptiveWindowInfo(443.dp, 970.dp, isFoldable = true).useNavigationRail)
        assertTrue(AdaptiveWindowInfo(883.dp, 852.dp, isFoldable = true).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(851.dp, 883.dp, isFoldable = true).useNavigationRail)
        val tabletop = AdaptiveWindowInfo(883.dp, 852.dp, Rect(0f, 400f, 883f, 420f), true, true)
        assertFalse(tabletop.useNavigationRail)
        assertTrue(tabletop.useExpandedPlayer)
    }

    @Test fun ordinaryPhonesAndFreelyResizedWindowsKeepReachableLayouts() {
        assertFalse(AdaptiveWindowInfo(393.dp, 850.dp).useNavigationRail)
        assertTrue(AdaptiveWindowInfo(850.dp, 420.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(850.dp, 280.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(851.dp, 883.dp, isFoldable = true).useExpandedPlayer)
        assertTrue(AdaptiveWindowInfo(883.dp, 852.dp, isFoldable = true).useExpandedPlayer)
    }

    @Test fun detailsOnlyUseTwoPanesAfterSelectionAndWithinAvailableContent() {
        val inner = AdaptiveWindowInfo(851.dp, 883.dp, isFoldable = true)
        assertFalse(inner.showDetailAlongside(false, 851.dp, 883.dp))
        assertTrue(inner.showDetailAlongside(true, 851.dp, 883.dp))
        assertFalse(inner.showDetailAlongside(true, 640.dp, 883.dp))
        assertFalse(inner.showDetailAlongside(true, 851.dp, 280.dp))
        val tabletop = AdaptiveWindowInfo(883.dp, 852.dp, Rect(0f, 400f, 883f, 420f), true, true)
        assertFalse(tabletop.showDetailAlongside(false, 883.dp, 852.dp))
        assertTrue(tabletop.showDetailAlongside(true, 883.dp, 852.dp))
    }

    @Test fun amllTabletPlayerOnlyActivatesForNonFoldedTabletWindows() {
        // 手机竖屏 / 手机横屏保持原有布局不变
        assertFalse(AdaptiveWindowInfo(393.dp, 850.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(850.dp, 393.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(915.dp, 412.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(443.dp, 970.dp, isFoldable = true).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(970.dp, 443.dp, isFoldable = true).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(850.dp, 280.dp).useAmllTabletPlayer)

        // 折叠半折叠姿态（Book / Tabletop）保持折痕避让布局
        val book = AdaptiveWindowInfo(883.dp, 852.dp, Rect(430f, 0f, 453f, 852f), false, true)
        val tabletop = AdaptiveWindowInfo(883.dp, 852.dp, Rect(0f, 400f, 883f, 420f), true, true)
        assertFalse(book.useAmllTabletPlayer)
        assertFalse(tabletop.useAmllTabletPlayer)

        // 平板横竖屏（及展开态大屏无分离折痕）均启用 AMLL 自适应布局
        assertTrue(AdaptiveWindowInfo(1280.dp, 800.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(800.dp, 1280.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(1024.dp, 768.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(768.dp, 1024.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(1024.dp, 600.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(851.dp, 883.dp, isFoldable = true).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(883.dp, 852.dp, isFoldable = true).useAmllTabletPlayer)
    }
}
