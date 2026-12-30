package com.example.seteasecloudmusic.feature.auth.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seteasecloudmusic.core.settings.AppThemeMode
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.settings.PlayerSettingsManager
import com.example.seteasecloudmusic.core.settings.TrackClickBehavior
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveAlertDialog
import com.example.seteasecloudmusic.core.ui.components.formatTopAmbientColorLabel
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/**
 * 设置主体四大分组：播放与歌词、下载与本地、外观与显示、通用与高级。
 */
@Composable
internal fun AppSettingsSections(
    secondary: Color,
    wifiAudioQuality: OnlineAudioQuality,
    onWifiAudioQualityClick: () -> Unit,
    cellularAudioQuality: OnlineAudioQuality,
    onCellularAudioQualityClick: () -> Unit,
    trackClickBehavior: TrackClickBehavior,
    onTrackClickBehaviorClick: () -> Unit,
    bluetoothLyricsEnabled: Boolean,
    onBluetoothLyricsChange: (Boolean) -> Unit,
    superLyricApiEnabled: Boolean,
    onSuperLyricApiChange: (Boolean) -> Unit,
    floatingLyricStatusLabel: String,
    onFloatingLyricClick: () -> Unit,
    downloadAudioQuality: OnlineAudioQuality,
    onDownloadAudioQualityClick: () -> Unit,
    downloadDirectoryPath: String,
    onDownloadDirectoryClick: () -> Unit,
    scanDirectories: List<String>,
    onScanDirectoriesClick: () -> Unit,
    themeMode: AppThemeMode,
    onThemeModeClick: () -> Unit,
    topAmbientEnabled: Boolean,
    onTopAmbientEnabledChange: (Boolean) -> Unit,
    topAmbientColorArgb: Int,
    onTopAmbientColorClick: () -> Unit,
    playerFluidBackgroundEnabled: Boolean,
    onPlayerFluidBackgroundEnabledChange: (Boolean) -> Unit,
    playerAudioReactiveBackgroundEnabled: Boolean,
    onPlayerAudioReactiveBackgroundEnabledChange: (Boolean) -> Unit,
    liquidGlassOpacity: Float,
    onLiquidGlassOpacityChange: (Float) -> Unit,
    onLiquidGlassOpacityChangeFinished: (Float) -> Unit,
    predictiveBackEnabled: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    localDirectApiEnabled: Boolean,
    onLocalDirectApiChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        // 1. 播放与歌词
        SmallTitle(
            text = "播放与歌词",
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        )
        Card(
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            ArrowPreference(
                title = "Wi-Fi 在线播放音质",
                endActions = {
                    Text(
                        text = wifiAudioQuality.playerMenuLabel,
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                },
                onClick = onWifiAudioQualityClick
            )
            ArrowPreference(
                title = "移动网络播放音质",
                endActions = {
                    Text(
                        text = cellularAudioQuality.playerMenuLabel,
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                },
                onClick = onCellularAudioQualityClick
            )
            ArrowPreference(
                title = "点击歌曲播放行为",
                summary = "选择点击歌曲时替换整个播放列表，或仅插入当前歌曲播放",
                endActions = {
                    Text(
                        text = trackClickBehavior.title,
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                },
                onClick = onTrackClickBehaviorClick
            )
            SwitchPreference(
                title = "车载蓝牙歌词",
                summary = "通过蓝牙向车机与外设同步当前歌词",
                checked = bluetoothLyricsEnabled,
                onCheckedChange = onBluetoothLyricsChange
            )
            SwitchPreference(
                title = "超级岛与背屏歌词（SuperLyric）",
                summary = "适配状态栏、灵动岛与背屏歌词协议",
                checked = superLyricApiEnabled,
                onCheckedChange = onSuperLyricApiChange
            )
            ArrowPreference(
                title = "悬浮窗歌词",
                summary = "在桌面与状态栏悬浮展示实时歌词，可调位置、宽度与颜色",
                endActions = {
                    Text(
                        text = floatingLyricStatusLabel,
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                },
                onClick = onFloatingLyricClick
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. 下载与本地
        SmallTitle(
            text = "下载与本地",
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        )
        Card(
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            ArrowPreference(
                title = "下载音质",
                endActions = {
                    Text(
                        text = downloadAudioQuality.playerMenuLabel,
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                },
                onClick = onDownloadAudioQualityClick
            )
            ArrowPreference(
                title = "下载目录",
                endActions = {
                    Text(
                        text = PlayerSettingsManager.formatDirectoryShortLabel(downloadDirectoryPath),
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                },
                onClick = onDownloadDirectoryClick
            )
            ArrowPreference(
                title = "本地扫描目录",
                endActions = {
                    Text(
                        text = "${scanDirectories.size} 个目录",
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                },
                onClick = onScanDirectoriesClick
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. 外观与显示
        SmallTitle(
            text = "外观与显示",
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        )
        Card(
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            ArrowPreference(
                title = "外观模式",
                endActions = {
                    Text(
                        text = themeMode.title,
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                },
                onClick = onThemeModeClick
            )
            SwitchPreference(
                title = "顶部氛围颜色",
                summary = "在首页、电台、我的与搜索页顶部渲染氛围渐变",
                checked = topAmbientEnabled,
                onCheckedChange = onTopAmbientEnabledChange
            )
            AnimatedVisibility(
                visible = topAmbientEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                ArrowPreference(
                    title = "氛围调色盘",
                    endActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp) // 调色预览圆点直径
                                    .clip(CircleShape)
                                    .background(Color(topAmbientColorArgb))
                                    .border(1.dp, colors.coverBorder, CircleShape)
                            )
                            Text(
                                text = formatTopAmbientColorLabel(topAmbientColorArgb),
                                fontSize = 14.sp,
                                color = colors.textSecondary
                            )
                        }
                    },
                    onClick = onTopAmbientColorClick
                )
            }
            SwitchPreference(
                title = "播放页流体背景",
                summary = "播放时呈现动态流体渐变，关闭后保持静态封面渐变以节省功耗",
                checked = playerFluidBackgroundEnabled,
                onCheckedChange = onPlayerFluidBackgroundEnabledChange
            )
            AnimatedVisibility(visible = playerFluidBackgroundEnabled) {
                SwitchPreference(
                    title = "流体背景频谱律动",
                    summary = "随音乐低频鼓点与高频能量微调背景缩放、色彩与流速",
                    checked = playerAudioReactiveBackgroundEnabled,
                    onCheckedChange = onPlayerAudioReactiveBackgroundEnabledChange
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LiquidGlassSettingsCard(
            opacityLevel = liquidGlassOpacity,
            onOpacityChange = onLiquidGlassOpacityChange,
            onOpacityChangeFinished = onLiquidGlassOpacityChangeFinished
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "液态玻璃效果实时应用于导航栏、播放条与浮层",
                color = secondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.weight(1f)
            )
            if (abs(liquidGlassOpacity) > 0.01f) {
                Text(
                    text = "恢复默认",
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            onLiquidGlassOpacityChange(0f)
                            onLiquidGlassOpacityChangeFinished(0f)
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4. 通用与高级
        SmallTitle(
            text = "通用与高级",
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        )
        Card(
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            SwitchPreference(
                title = "预测性返回手势",
                summary = "在歌单与艺人详情页启用侧滑跟手预览返回",
                checked = predictiveBackEnabled,
                onCheckedChange = onPredictiveBackChange
            )
            SwitchPreference(
                title = "本地直连接口（免服务器）",
                summary = "未出现问题不建议关闭，否则易触发账号风控",
                checked = localDirectApiEnabled,
                onCheckedChange = onLocalDirectApiChange
            )
        }
    }
}

@Composable
internal fun AudioQualitySettingsDialog(
    title: String,
    currentQuality: OnlineAudioQuality,
    onSelect: (OnlineAudioQuality) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsOptionDialog(
        title = title,
        options = OnlineAudioQuality.entries,
        selectedOption = currentQuality,
        optionTitle = { it.playerMenuLabel },
        optionSubtitle = { it.desc },
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

@Composable
internal fun TrackClickBehaviorSettingsDialog(
    currentBehavior: TrackClickBehavior,
    onSelect: (TrackClickBehavior) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsOptionDialog(
        title = "点击歌曲播放行为",
        options = TrackClickBehavior.entries,
        selectedOption = currentBehavior,
        optionTitle = { it.title },
        optionSubtitle = { it.desc },
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

@Composable
internal fun ThemeModeSettingsDialog(
    currentMode: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsOptionDialog(
        title = "选择外观模式",
        options = AppThemeMode.entries,
        selectedOption = currentMode,
        optionTitle = { it.title },
        optionSubtitle = { it.desc },
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

@Composable
private fun <T> SettingsOptionDialog(
    title: String,
    options: List<T>,
    selectedOption: T,
    optionTitle: (T) -> String,
    optionSubtitle: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    val isDark = AppTheme.isDark
    val containerColor = if (isDark) Color(0xFF1C1C1E) else colors.surfaceVariant // 深色模式下选项卡片底色

    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmText = "完成",
        confirmColor = colors.accent,
        dismissText = null,
        onConfirm = onDismiss
    ) {
        Card(
            colors = CardDefaults.defaultColors(color = containerColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            options.forEach { option ->
                val isSelected = selectedOption == option
                RadioButtonPreference(
                    title = optionTitle(option),
                    summary = optionSubtitle(option),
                    selected = isSelected,
                    radioButtonLocation = RadioButtonLocation.End,
                    onClick = { onSelect(option) }
                )
            }
        }
    }
}
