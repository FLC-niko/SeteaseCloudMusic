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

    @Test fun playerLayoutModeMapsEveryDeviceFormFactorUniquely() {
        // 所有竖屏（手机、大/中折叠外屏、中/大折叠展开竖屏、平板竖屏）统一走自适应竖屏布局
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(393.dp, 850.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(443.dp, 970.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(460.dp, 760.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(560.dp, 760.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(851.dp, 883.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(800.dp, 1280.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(768.dp, 1024.dp).playerLayoutMode)

        // 手机横屏 / 折叠外屏横屏 / 矮分屏走紧凑双栏横屏布局
        assertEquals(PlayerLayoutMode.PHONE_LANDSCAPE, AdaptiveWindowInfo(850.dp, 393.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PHONE_LANDSCAPE, AdaptiveWindowInfo(915.dp, 412.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PHONE_LANDSCAPE, AdaptiveWindowInfo(970.dp, 443.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PHONE_LANDSCAPE, AdaptiveWindowInfo(850.dp, 280.dp).playerLayoutMode)

        // 中/大折叠展开横屏、方屏平板与平板横屏走大屏横屏布局
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(760.dp, 560.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(883.dp, 852.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(800.dp, 800.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(1024.dp, 600.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(1024.dp, 768.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(1280.dp, 800.dp).playerLayoutMode)
    }
}
