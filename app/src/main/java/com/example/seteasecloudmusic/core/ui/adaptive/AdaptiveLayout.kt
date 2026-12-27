package com.example.seteasecloudmusic.core.ui.adaptive

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.WindowMetricsCalculator
import kotlin.math.roundToInt

/** 主浏览页通用的四档自适应窗口形态，由真实可用宽高的二维断点唯一确定。 */
enum class ScreenLayoutMode {
    /** 手机竖屏与折叠外屏竖屏（`width < 600.dp && width <= height`）。 */
    COMPACT_PORTRAIT,
    /** 平板竖屏与大折叠展开竖屏（`width >= 600.dp && height > width`）。 */
    TABLET_PORTRAIT,
    /** 平板横屏、方屏及中/大折叠展开横屏（`width >= 760.dp && height >= 540.dp && width >= height`）。 */
    TABLET_LANDSCAPE,
    /** 手机横屏及矮分屏（`width > height && width >= 540.dp`，且不满足平板横屏高度）。 */
    PHONE_LANDSCAPE
}

/** 宽屏与竖屏通用内容阅读宽度标尺。 */
object AdaptiveLayoutDefaults {
    /** 宽屏双栏与画廊流最大内容宽度（dp）。 */
    val WideContentMaxWidth: Dp = 1280.dp
    /** 平板竖屏居中阅读单栏最大宽度（dp）。 */
    val PortraitReadingMaxWidth: Dp = 760.dp
}

/** 按可用区域真实宽高判定四档页面形态，供首页、电台、我的、搜索等页面共享唯一事实源。 */
fun classifyScreenLayoutMode(contentWidth: Dp, contentHeight: Dp): ScreenLayoutMode {
    val safeW = contentWidth.coerceAtLeast(1.dp)
    val safeH = contentHeight.coerceAtLeast(1.dp)
    return when {
        safeW >= 760.dp && safeH >= 540.dp && safeW >= safeH -> ScreenLayoutMode.TABLET_LANDSCAPE
        safeW >= 600.dp && safeH > safeW -> ScreenLayoutMode.TABLET_PORTRAIT
        safeW > safeH && safeW >= 540.dp -> ScreenLayoutMode.PHONE_LANDSCAPE
        else -> ScreenLayoutMode.COMPACT_PORTRAIT
    }
}

/** 全屏播放页布局模式，由窗口真实宽高唯一确定。 */
enum class PlayerLayoutMode {
    /** 竖屏（手机竖屏、折叠外屏、中/大折叠展开竖屏、平板竖屏），内部按屏宽自适应缩放与居中限宽。 */
    PORTRAIT,
    /** 大屏横屏（平板横屏、中/大折叠展开横屏），左封面控制 + 右居中对齐歌词。 */
    TABLET_LANDSCAPE,
    /** 紧凑横屏（手机横屏 / 矮分屏），对称刘海避让双栏。 */
    PHONE_LANDSCAPE
}

/** 当前窗口尺寸与自适应断点信息（独立于子面板约束，例如宽屏下的窄歌词面板）。 */
@Immutable
data class AdaptiveWindowInfo(
    val width: Dp = 0.dp,
    val height: Dp = 0.dp,
    val sideControlsAtStart: Boolean = false
) {
    /** 宽度断点：>= 600.dp 为宽屏窗口（平板、展开态大屏或手机横屏），小于此值视为紧凑手机竖屏布局。 */
    val isRegularWidth get() = width >= 600.dp

    /**
     * 是否使用横排单行底部悬浮控制栏：
     * 宽屏窗口（平板、展开态大屏，`width >= 600.dp`）及所有横屏窗口（含手机横屏，`width > height`）
     * 将导航胶囊、迷你播放条与搜索按钮排布在底部同一悬浮行内；
     * 紧凑竖屏（`< 600.dp`）维持上下双层底部悬浮 Dock。
     */
    val useInlineBottomBar get() = isRegularWidth || width > height

    /**
     * 侧边导航栏已统一替换为底部悬浮控制栏，保留该只读属性为 false 以兼容既有自适应调用点。
     */
    val useNavigationRail get() = false

    /**
     * 全屏播放页布局模式：
     * - 大屏/平板及中、大折叠展开横屏（width >= height 且短边 >= 540.dp、长边 >= 600.dp）→ [PlayerLayoutMode.TABLET_LANDSCAPE]
     * - 手机横屏 / 矮分屏（横屏且宽 >= 600.dp，短边 < 540.dp）→ [PlayerLayoutMode.PHONE_LANDSCAPE]
     * - 所有竖屏（手机、折叠外屏、中/大折叠展开竖屏、平板竖屏）→ [PlayerLayoutMode.PORTRAIT]
     */
    val playerLayoutMode: PlayerLayoutMode get() = when {
        width >= height && minOf(width, height) >= 540.dp && maxOf(width, height) >= 600.dp ->
            PlayerLayoutMode.TABLET_LANDSCAPE
        width > height && isRegularWidth ->
            PlayerLayoutMode.PHONE_LANDSCAPE
        else ->
            PlayerLayoutMode.PORTRAIT
    }

    /** 侧边导航栏宽度：宽屏（>= 600.dp）为 84.dp，紧凑横屏为 72.dp。 */
    val sideControlWidth get() = if (isRegularWidth) 84.dp else 72.dp

    /** 详情页双栏展示条件：横屏或方屏大尺寸内容区（width >= height 且 >= 660.dp x 480.dp）；平板竖屏改走居中限宽单栏。 */
    fun showDetailAlongside(hasSelection: Boolean, contentWidth: Dp, contentHeight: Dp): Boolean =
        hasSelection && contentWidth >= 660.dp && contentHeight >= 480.dp && contentWidth >= contentHeight
}

/** 全局自适应窗口信息 CompositionLocal。 */
val LocalAdaptiveWindow = staticCompositionLocalOf { AdaptiveWindowInfo() }

/** 页面底部默认留白高度（dp，用于避让底栏与迷你播放栏）。 */
val LocalContentBottomPadding = staticCompositionLocalOf { 120.dp }

/** 标识当前子树是否已处于双栏拆分容器内，避免嵌套拆分。 */
val LocalPaneAlreadySplit = staticCompositionLocalOf { false }

/**
 * 水平方向系统栏与挖孔/摄像头安全区避让：
 * 页面背景满屏延伸至摄像头区域，前景内容与操作控件通过此修饰符避开挖孔及横屏导航栏。
 */
fun Modifier.horizontalCutoutSafePadding(): Modifier = composed {
    windowInsetsPadding(
        WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    )
}

/** 顶部状态栏与摄像头挖孔的并集安全高度，确保顶栏与列表内容在横竖屏下均不与摄像头重叠。 */
@Composable
fun safeTopBarPadding(): Dp =
    WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()

@Composable
fun ProvideAdaptiveWindow(activity: Activity, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val controlsAtStart = runCatching {
            val metrics = WindowMetricsCalculator.getOrCreate()
            val currentBounds = metrics.computeCurrentWindowMetrics(activity).bounds
            val maximumBounds = metrics.computeMaximumWindowMetrics(activity).bounds
            activity.isInMultiWindowMode && currentBounds.centerX() < maximumBounds.centerX()
        }.getOrDefault(false)
        val info = AdaptiveWindowInfo(
            width = maxWidth,
            height = maxHeight,
            sideControlsAtStart = controlsAtStart
        )
        CompositionLocalProvider(LocalAdaptiveWindow provides info, content = content)
    }
}

/**
 * 居中限制内容最大阅读宽度，防止超宽屏下列表与表单横向过度拉伸。
 * 传入 [Dp.Unspecified] 时不做宽度上限约束，直接全宽渲染。
 *
 * @param maxWidth 内容区最大宽度上限（默认 [AdaptiveLayoutDefaults.WideContentMaxWidth]）
 */
@Composable
fun AdaptiveContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp = AdaptiveLayoutDefaults.WideContentMaxWidth,
    content: @Composable BoxScope.() -> Unit
) {
    if (maxWidth == Dp.Unspecified) {
        Box(modifier.fillMaxSize(), content = content)
    } else {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = maxWidth).fillMaxSize(), content = content)
        }
    }
}

/**
 * 宽屏左右双栏自适应容器，按比例分配主/副面板宽度并保留固定间距。
 *
 * @param primaryFraction 主面板宽度占比（0f..1f，默认 0.4f）
 * @param gap 两面板之间的隔离间距（默认 24.dp）
 */
@Composable
fun AdaptiveTwoPane(
    modifier: Modifier = Modifier,
    primaryFraction: Float = 0.4f,
    gap: Dp = 24.dp,
    primary: @Composable () -> Unit,
    secondary: @Composable () -> Unit
) {
    val density = LocalDensity.current
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.fillMaxSize().testTag("adaptive_primary")) {
                CompositionLocalProvider(LocalPaneAlreadySplit provides true) { primary() }
            }
            Box(Modifier.fillMaxSize().testTag("adaptive_secondary")) {
                CompositionLocalProvider(LocalPaneAlreadySplit provides true) { secondary() }
            }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val gapPx = with(density) { gap.roundToPx() }.coerceAtMost(width / 4)
        val firstSize = ((width - gapPx) * primaryFraction).roundToInt().coerceIn(0, width)
        val secondStart = (firstSize + gapPx).coerceIn(firstSize, width)
        val secondSize = width - secondStart
        val first = measurables[0].measure(Constraints.fixed(firstSize, height))
        val second = measurables[1].measure(Constraints.fixed(secondSize, height))
        layout(width, height) {
            first.placeRelative(0, 0)
            second.placeRelative(secondStart, 0)
        }
    }
}
