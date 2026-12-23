package com.example.seteasecloudmusic.core.ui.adaptive

import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

class AdaptiveWindowPolicyTest {
    @Test fun navigationRailActivatesOnlyForTallLandscapeWindows() {
        // 普通手机竖屏、大/中折叠外屏竖屏与平板/展开态竖屏统一保留底部悬浮 Dock
        assertFalse(AdaptiveWindowInfo(393.dp, 850.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(443.dp, 970.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(460.dp, 760.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(560.dp, 760.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(851.dp, 883.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(800.dp, 1280.dp).useNavigationRail)

        // 横屏且高度 >= 400.dp 启用侧边栏；矮小横屏窗口保持底栏可达
        assertTrue(AdaptiveWindowInfo(850.dp, 420.dp).useNavigationRail)
        assertTrue(AdaptiveWindowInfo(760.dp, 560.dp).useNavigationRail)
        assertTrue(AdaptiveWindowInfo(883.dp, 852.dp).useNavigationRail)
        assertTrue(AdaptiveWindowInfo(1280.dp, 800.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(850.dp, 393.dp).useNavigationRail)
        assertFalse(AdaptiveWindowInfo(850.dp, 280.dp).useNavigationRail)
    }

    @Test fun expandedPlayerMatchesWideLandscapeWindows() {
        assertFalse(AdaptiveWindowInfo(393.dp, 850.dp).useExpandedPlayer)
        assertFalse(AdaptiveWindowInfo(443.dp, 970.dp).useExpandedPlayer)
        assertFalse(AdaptiveWindowInfo(851.dp, 883.dp).useExpandedPlayer)
        assertTrue(AdaptiveWindowInfo(850.dp, 393.dp).useExpandedPlayer)
        assertTrue(AdaptiveWindowInfo(883.dp, 852.dp).useExpandedPlayer)
    }

    @Test fun detailsUseTwoPanesOnlyForTabletAndUnfoldedContentSizes() {
        val window = AdaptiveWindowInfo(851.dp, 883.dp)
        assertFalse(window.showDetailAlongside(false, 851.dp, 883.dp))
        assertTrue(window.showDetailAlongside(true, 851.dp, 883.dp))
        // 中折叠展开横屏扣完侧栏（约 676x560.dp）支持双栏
        assertTrue(window.showDetailAlongside(true, 676.dp, 560.dp))
        // 窄屏或矮手机横屏保持单栏不挤压
        assertFalse(window.showDetailAlongside(true, 640.dp, 883.dp))
        assertFalse(window.showDetailAlongside(true, 850.dp, 420.dp))
        assertFalse(window.showDetailAlongside(true, 851.dp, 280.dp))
    }

    @Test fun amllTabletPlayerActivatesForTabletsAndUnfoldedMidOrLargeFoldables() {
        // 手机竖屏 / 手机横屏 / 折叠外屏（短边 < 540.dp）保持手机布局
        assertFalse(AdaptiveWindowInfo(393.dp, 850.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(850.dp, 393.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(915.dp, 412.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(443.dp, 970.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(970.dp, 443.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(460.dp, 760.dp).useAmllTabletPlayer)
        assertFalse(AdaptiveWindowInfo(850.dp, 280.dp).useAmllTabletPlayer)

        // 中折叠展开横竖屏（短边 >= 540.dp 且长边 >= 600.dp）走平板 AMLL 布局
        assertTrue(AdaptiveWindowInfo(560.dp, 760.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(760.dp, 560.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(620.dp, 780.dp).useAmllTabletPlayer)

        // 常规大折叠展开态与平板横竖屏统一启用 AMLL 布局
        assertTrue(AdaptiveWindowInfo(851.dp, 883.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(883.dp, 852.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(1280.dp, 800.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(800.dp, 1280.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(1024.dp, 768.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(768.dp, 1024.dp).useAmllTabletPlayer)
        assertTrue(AdaptiveWindowInfo(1024.dp, 600.dp).useAmllTabletPlayer)
    }
}
