package com.example.seteasecloudmusic.feature.auth.presentation

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.seteasecloudmusic.core.lyric.FloatingLyricColorPresets
import com.example.seteasecloudmusic.core.lyric.FloatingLyricConfig
import com.example.seteasecloudmusic.core.lyric.FloatingLyricOverlayController
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveAlertDialog
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HsvHueSlider
import top.yukonga.miuix.kmp.basic.HsvSaturationSlider
import top.yukonga.miuix.kmp.basic.HsvValueSlider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * 悬浮窗歌词设置子面板：
 * 提供总开关（含悬浮窗权限引导）、左右/上下位置与宽度实时调节滑块、2×7 精选及自定义取色器，
 * 并在进入此面板时激活悬浮窗实时预览轮廓。
 */
@Composable
internal fun FloatingLyricSettingsPanel(
    config: FloatingLyricConfig,
    overlayController: FloatingLyricOverlayController,
    onBack: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onXFractionChange: (Float, Boolean) -> Unit,
    onYFractionChange: (Float, Boolean) -> Unit,
    onWidthFractionChange: (Float, Boolean) -> Unit,
    onColorChange: (Int) -> Unit,
    onResetAppearance: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = AppTheme.colors

    var hasOverlayPermission by remember { mutableStateOf(overlayController.hasOverlayPermission()) }
    var pendingEnableAfterPermission by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showCustomColorDialog by remember { mutableStateOf(false) }

    // 停留在设置页期间激活预览，退出页面时立即关闭预览轮廓
    DisposableEffect(overlayController) {
        overlayController.setPreviewActive(true)
        onDispose {
            overlayController.setPreviewActive(false)
        }
    }

    // 从系统授权页返回时刷新悬浮窗权限状态并自动完成待开启操作
    DisposableEffect(lifecycleOwner, overlayController) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = overlayController.hasOverlayPermission()
                hasOverlayPermission = granted
                overlayController.refreshOverlayState()
                if (pendingEnableAfterPermission && granted) {
                    pendingEnableAfterPermission = false
                    onEnabledChange(true)
                    onShowMessage("已开启悬浮窗歌词")
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val openPermissionSettings: () -> Unit = {
        pendingEnableAfterPermission = true
        val launched = runCatching {
            context.startActivity(overlayController.createOverlayPermissionIntent())
        }.isSuccess
        if (!launched) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }.onFailure {
                pendingEnableAfterPermission = false
                onShowMessage("无法打开悬浮窗权限设置，请在系统设置中手动开启")
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // 顶部返回标题栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = "返回",
                        tint = colors.textPrimary
                    )
                }
                Text(
                    text = "悬浮窗歌词",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!config.isDefaultAppearance()) {
                Text(
                    text = "恢复默认",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onResetAppearance() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 1. 总开关与权限提示卡片
        Card(
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            SwitchPreference(
                title = "使用悬浮窗歌词",
                summary = "在桌面与状态栏上方悬浮展示实时歌词",
                checked = config.enabled && hasOverlayPermission,
                onCheckedChange = { targetEnabled ->
                    if (!targetEnabled) {
                        pendingEnableAfterPermission = false
                        onEnabledChange(false)
                    } else if (overlayController.hasOverlayPermission()) {
                        hasOverlayPermission = true
                        onEnabledChange(true)
                    } else {
                        hasOverlayPermission = false
                        showPermissionDialog = true
                    }
                }
            )

            if (config.enabled && !hasOverlayPermission) {
                Text(
                    text = "未授予悬浮窗权限，点击前往系统设置开启",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openPermissionSettings() }
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. 位置与宽度
        SmallTitle(
            text = "位置与宽度",
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        )
        Card(
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FloatingLyricSliderRow(
                    label = "左右调节",
                    value = config.xFraction,
                    onValueChange = { onXFractionChange(it, false) },
                    onValueChangeFinished = { onXFractionChange(it, true) }
                )
                FloatingLyricSliderRow(
                    label = "上下调节",
                    value = config.yFraction,
                    onValueChange = { onYFractionChange(it, false) },
                    onValueChangeFinished = { onYFractionChange(it, true) }
                )
                FloatingLyricSliderRow(
                    label = "宽度调节",
                    value = config.widthFraction,
                    onValueChange = { onWidthFractionChange(it, false) },
                    onValueChangeFinished = { onWidthFractionChange(it, true) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. 歌词颜色
        SmallTitle(
            text = "歌词颜色",
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        )
        Card(
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            FloatingLyricColorPaletteGrid(
                selectedColorArgb = config.colorArgb,
                isPresetColor = config.isPresetColor(),
                onSelectPresetColor = onColorChange,
                onOpenCustomColor = { showCustomColorDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "悬浮窗歌词仅在歌曲播放时展示",
            fontSize = 12.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showPermissionDialog) {
        AdaptiveAlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = "需要悬浮窗权限",
            text = "开启悬浮窗歌词需要在系统设置中允许“显示在其他应用上层”。授权后返回即可自动开启。",
            confirmText = "去授权",
            confirmColor = colors.accent,
            dismissText = "取消",
            onConfirm = {
                showPermissionDialog = false
                openPermissionSettings()
            },
            onDismiss = { showPermissionDialog = false }
        )
    }

    if (showCustomColorDialog) {
        FloatingLyricCustomColorDialog(
            initialColorArgb = config.colorArgb,
            onConfirm = { pickedArgb ->
                onColorChange(pickedArgb)
                showCustomColorDialog = false
            },
            onDismiss = { showCustomColorDialog = false }
        )
    }
}

@Composable
private fun FloatingLyricSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit
) {
    val colors = AppTheme.colors
    val clamped = if (value.isNaN()) 0f else value.coerceIn(0f, 1f)
    var latestValue by remember { mutableFloatStateOf(clamped) }
    LaunchedEffect(clamped) {
        latestValue = clamped
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(68.dp)
        )

        Slider(
            value = clamped,
            onValueChange = { next ->
                val safe = next.coerceIn(0f, 1f)
                latestValue = safe
                onValueChange(safe)
            },
            onValueChangeFinished = {
                onValueChangeFinished(latestValue)
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.sliderColors(),
            hapticEffect = SliderDefaults.SliderHapticEffect.Edge,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = "${(clamped * 100f).roundToInt()}%",
            style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
            color = colors.textSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(42.dp)
        )
    }
}

@Composable
private fun FloatingLyricColorPaletteGrid(
    selectedColorArgb: Int,
    isPresetColor: Boolean,
    onSelectPresetColor: (Int) -> Unit,
    onOpenCustomColor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val opaqueSelected = selectedColorArgb or 0xFF000000.toInt()
    val row1 = FloatingLyricColorPresets.take(7)
    val row2 = FloatingLyricColorPresets.drop(7)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            row1.forEach { preset ->
                ColorSwatchCircle(
                    color = Color(preset.colorArgb),
                    isSelected = opaqueSelected == preset.colorArgb,
                    needsLightSurfaceBorder = preset.colorArgb == 0xFFFFFFFF.toInt(),
                    ringColor = Color(preset.colorArgb),
                    onClick = { onSelectPresetColor(preset.colorArgb) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            row2.forEach { preset ->
                val isWhite = preset.colorArgb == 0xFFFFFFFF.toInt()
                ColorSwatchCircle(
                    color = Color(preset.colorArgb),
                    isSelected = opaqueSelected == preset.colorArgb,
                    needsLightSurfaceBorder = isWhite,
                    ringColor = if (isWhite) colors.accent else Color(preset.colorArgb),
                    onClick = { onSelectPresetColor(preset.colorArgb) }
                )
            }

            // 第 14 颗：自定义彩色渐变球
            val customSelected = !isPresetColor
            val customRingColor = if (customSelected) Color(opaqueSelected) else colors.accent
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenCustomColor)
                    .then(
                        if (customSelected) {
                            Modifier
                                .border(2.dp, customRingColor, CircleShape)
                                .padding(3.dp)
                        } else {
                            Modifier.padding(2.dp)
                        }
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFEA4C89),
                                Color(0xFFA678D3),
                                Color(0xFF8C7CE6)
                            )
                        )
                    )
                    .border(
                        width = if (customSelected) 1.dp else 0.75.dp,
                        color = if (customSelected) Color.White.copy(alpha = 0.7f) else colors.coverBorder,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun ColorSwatchCircle(
    color: Color,
    isSelected: Boolean,
    needsLightSurfaceBorder: Boolean,
    ringColor: Color,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .then(
                if (isSelected) {
                    Modifier
                        .border(2.dp, ringColor, CircleShape)
                        .padding(3.dp)
                } else {
                    Modifier.padding(2.dp)
                }
            )
            .clip(CircleShape)
            .background(color)
            .then(
                if (needsLightSurfaceBorder) {
                    Modifier.border(1.dp, colors.divider, CircleShape)
                } else {
                    Modifier
                }
            )
    )
}

@Composable
private fun FloatingLyricCustomColorDialog(
    initialColorArgb: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val opaqueInitial = initialColorArgb or 0xFF000000.toInt()
    val initialHsv = remember(opaqueInitial) {
        FloatArray(3).also { AndroidColor.colorToHSV(opaqueInitial, it) }
    }
    var hue by remember(opaqueInitial) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(opaqueInitial) { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember(opaqueInitial) { mutableFloatStateOf(initialHsv[2]) }
    var exactOverrideArgb by remember(opaqueInitial) { mutableStateOf<Int?>(opaqueInitial) }

    val hsvColorArgb = remember(hue, saturation, brightness) {
        AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness)) or 0xFF000000.toInt()
    }
    val selectedColorArgb = exactOverrideArgb ?: hsvColorArgb
    val selectedColor = Color(selectedColorArgb)
    val selectedLabel = FloatingLyricConfig.formatColorLabel(selectedColorArgb)
    val colors = AppTheme.colors

    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        title = "自定义歌词颜色",
        confirmText = "应用",
        confirmColor = colors.accent,
        dismissText = "取消",
        onConfirm = { onConfirm(selectedColorArgb) },
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 浅色/深色双背景对比预览条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, colors.coverBorder, RoundedCornerShape(16.dp))
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .background(Color(0xFF141418))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "浅夜歌词效果",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = selectedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .background(Color(0xFFF3F4F8))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "浅昼歌词效果",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = selectedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "当前色值",
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(selectedColor)
                            .border(1.dp, colors.coverBorder, CircleShape)
                    )
                    Text(
                        text = selectedLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "色相",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                HsvHueSlider(
                    currentHue = hue.coerceIn(0f, 360f),
                    onHueChanged = { normalizedHue ->
                        hue = (normalizedHue * 360f).coerceIn(0f, 360f)
                        exactOverrideArgb = null
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "饱和度",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                HsvSaturationSlider(
                    currentHue = hue.coerceIn(0f, 360f),
                    currentSaturation = saturation.coerceIn(0f, 1f),
                    onSaturationChanged = { newSaturation ->
                        saturation = newSaturation.coerceIn(0f, 1f)
                        exactOverrideArgb = null
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "明度",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                HsvValueSlider(
                    currentHue = hue.coerceIn(0f, 360f),
                    currentSaturation = saturation.coerceIn(0f, 1f),
                    currentValue = brightness.coerceIn(0f, 1f),
                    onValueChanged = { newBrightness ->
                        brightness = newBrightness.coerceIn(0f, 1f)
                        exactOverrideArgb = null
                    }
                )
            }
        }
    }
}
