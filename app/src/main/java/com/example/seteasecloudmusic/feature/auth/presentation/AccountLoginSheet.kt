package com.example.seteasecloudmusic.feature.auth.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seteasecloudmusic.core.settings.AppThemeMode
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.settings.TrackClickBehavior
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveAlertDialog
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.DownloadDirectorySettingsDialog
import com.example.seteasecloudmusic.core.ui.components.ScanDirectoriesSettingsDialog
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Close
import top.yukonga.miuix.kmp.preference.ArrowPreference

private enum class AudioQualityDialogTarget(val dialogTitle: String) {
    WIFI("选择 Wi-Fi 在线播放音质"),
    CELLULAR("选择移动网络播放音质"),
    DOWNLOAD("选择下载音质")
}

/**
 * 账户与偏好设置半屏弹窗内容。
 * 承载登录方式选择、手机号验证码登录、二维码扫码登录，以及四大分类的应用偏好设置。
 */
@Composable
fun AccountLoginSheetContent(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") backdrop: Backdrop? = null,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val contentScrollState = rememberScrollState()
    var audioQualityDialogTarget by remember { mutableStateOf<AudioQualityDialogTarget?>(null) }
    var showTrackClickBehaviorDialog by remember { mutableStateOf(false) }
    var showDownloadDirDialog by remember { mutableStateOf(false) }
    var showScanDirsDialog by remember { mutableStateOf(false) }
    var showThemeModeDialog by remember { mutableStateOf(false) }
    var showTopAmbientColorDialog by remember { mutableStateOf(false) }
    var showFloatingLyricSettings by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val overlayController = viewModel.floatingLyricOverlayController
    var hasOverlayPermission by remember { mutableStateOf(overlayController.hasOverlayPermission()) }
    DisposableEffect(lifecycleOwner, overlayController) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = overlayController.hasOverlayPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    BackHandler(enabled = showFloatingLyricSettings) {
        showFloatingLyricSettings = false
    }

    val wifiAudioQuality by viewModel.playerSettingsManager.wifiAudioQuality.collectAsStateWithLifecycle()
    val cellularAudioQuality by viewModel.playerSettingsManager.cellularAudioQuality.collectAsStateWithLifecycle()
    val trackClickBehavior by viewModel.playerSettingsManager.trackClickBehavior.collectAsStateWithLifecycle()
    val downloadAudioQuality by viewModel.playerSettingsManager.downloadAudioQuality.collectAsStateWithLifecycle()
    val downloadDirectoryPath by viewModel.playerSettingsManager.downloadDirectoryPath.collectAsStateWithLifecycle()
    val scanDirectories by viewModel.playerSettingsManager.scanDirectories.collectAsStateWithLifecycle()
    val themeMode by viewModel.playerSettingsManager.themeMode.collectAsStateWithLifecycle()
    val topAmbientEnabled by viewModel.playerSettingsManager.topAmbientEnabled.collectAsStateWithLifecycle()
    val topAmbientColorArgb by viewModel.playerSettingsManager.topAmbientColorArgb.collectAsStateWithLifecycle()
    val playerFluidBackgroundEnabled by viewModel.playerSettingsManager.playerFluidBackgroundEnabled.collectAsStateWithLifecycle()
    val playerAudioReactiveBackgroundEnabled by viewModel.playerSettingsManager.playerAudioReactiveBackgroundEnabled.collectAsStateWithLifecycle()
    val liquidGlassOpacity by viewModel.playerSettingsManager.liquidGlassOpacity.collectAsStateWithLifecycle()
    val bluetoothLyricsEnabled by viewModel.playerSettingsManager.bluetoothLyricsEnabled.collectAsStateWithLifecycle()
    val superLyricApiEnabled by viewModel.playerSettingsManager.superLyricApiEnabled.collectAsStateWithLifecycle()
    val floatingLyricConfig by viewModel.playerSettingsManager.floatingLyricConfig.collectAsStateWithLifecycle()
    val predictiveBackEnabled by viewModel.playerSettingsManager.predictiveBackEnabled.collectAsStateWithLifecycle()
    val localDirectApiEnabled by viewModel.playerSettingsManager.localDirectApiEnabled.collectAsStateWithLifecycle()

    val floatingLyricStatusLabel = when {
        floatingLyricConfig.enabled && hasOverlayPermission -> "已开启"
        floatingLyricConfig.enabled && !hasOverlayPermission -> "未授权"
        else -> "已关闭"
    }

    LaunchedEffect(viewModel.snackbarMessage) {
        viewModel.snackbarMessage.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel.dismissSheet) {
        viewModel.dismissSheet.collectLatest {
            onDismiss()
        }
    }

    val colors = AppTheme.colors
    val red = colors.accent
    val secondary = colors.textSecondary

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(contentScrollState)
                .imePadding()
                .padding(horizontal = 16.dp) // 弹窗内容左右安全边距
                .padding(top = 12.dp, bottom = 76.dp) // 底部留白为 Snackbar 提示预留空间
        ) {
            if (showFloatingLyricSettings) {
                FloatingLyricSettingsPanel(
                    config = floatingLyricConfig,
                    overlayController = overlayController,
                    onBack = { showFloatingLyricSettings = false },
                    onEnabledChange = { viewModel.playerSettingsManager.setFloatingLyricEnabled(it) },
                    onXFractionChange = { value, persist ->
                        viewModel.playerSettingsManager.setFloatingLyricXFraction(value, persist = persist)
                    },
                    onYFractionChange = { value, persist ->
                        viewModel.playerSettingsManager.setFloatingLyricYFraction(value, persist = persist)
                    },
                    onWidthFractionChange = { value, persist ->
                        viewModel.playerSettingsManager.setFloatingLyricWidthFraction(value, persist = persist)
                    },
                    onColorChange = { viewModel.playerSettingsManager.setFloatingLyricColorArgb(it) },
                    onResetAppearance = { viewModel.playerSettingsManager.resetFloatingLyricAppearance() },
                    onShowMessage = { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            } else {
                Header(onDismiss = onDismiss)

                Spacer(modifier = Modifier.height(14.dp)) // 顶栏与主体内容间距

                // 已登录状态下强制展示账户主页，兜底避免再次打开时停留在登录子面板
                val effectivePanel = if (uiState.isLoggedIn) AuthPanel.METHODS else uiState.panel
                Crossfade(
                    targetState = effectivePanel,
                    animationSpec = tween(220), // 子面板切换淡入淡出时长（ms）
                    label = "accountPanelTransition",
                    modifier = Modifier.fillMaxWidth()
                ) { current ->
                    when (current) {
                        AuthPanel.METHODS -> {
                            MethodSelectionPanel(
                                red = red,
                                secondary = secondary,
                                isLoggedIn = uiState.isLoggedIn,
                                avatarUrl = uiState.authSession?.avatarUrl,
                                displayName = uiState.authSession?.nickname,
                                isProcessingLogout = uiState.isLoading,
                                onCaptchaClick = { viewModel.onCaptchaPanelOpened() },
                                onQrClick = { viewModel.onQrPanelOpened() },
                                wifiAudioQuality = wifiAudioQuality,
                                onWifiAudioQualityClick = { audioQualityDialogTarget = AudioQualityDialogTarget.WIFI },
                                cellularAudioQuality = cellularAudioQuality,
                                onCellularAudioQualityClick = { audioQualityDialogTarget = AudioQualityDialogTarget.CELLULAR },
                                trackClickBehavior = trackClickBehavior,
                                onTrackClickBehaviorClick = { showTrackClickBehaviorDialog = true },
                                downloadAudioQuality = downloadAudioQuality,
                                onDownloadAudioQualityClick = { audioQualityDialogTarget = AudioQualityDialogTarget.DOWNLOAD },
                                downloadDirectoryPath = downloadDirectoryPath,
                                onDownloadDirectoryClick = { showDownloadDirDialog = true },
                                scanDirectories = scanDirectories,
                                onScanDirectoriesClick = { showScanDirsDialog = true },
                                themeMode = themeMode,
                                onThemeModeClick = { showThemeModeDialog = true },
                                topAmbientEnabled = topAmbientEnabled,
                                onTopAmbientEnabledChange = { viewModel.playerSettingsManager.setTopAmbientEnabled(it) },
                                topAmbientColorArgb = topAmbientColorArgb,
                                onTopAmbientColorClick = { showTopAmbientColorDialog = true },
                                playerFluidBackgroundEnabled = playerFluidBackgroundEnabled,
                                onPlayerFluidBackgroundEnabledChange = {
                                    viewModel.playerSettingsManager.setPlayerFluidBackgroundEnabled(it)
                                },
                                playerAudioReactiveBackgroundEnabled = playerAudioReactiveBackgroundEnabled,
                                onPlayerAudioReactiveBackgroundEnabledChange = {
                                    viewModel.playerSettingsManager.setPlayerAudioReactiveBackgroundEnabled(it)
                                },
                                liquidGlassOpacity = liquidGlassOpacity,
                                onLiquidGlassOpacityChange = {
                                    viewModel.playerSettingsManager.setLiquidGlassOpacity(it, persist = false)
                                },
                                onLiquidGlassOpacityChangeFinished = {
                                    viewModel.playerSettingsManager.setLiquidGlassOpacity(it, persist = true)
                                },
                                bluetoothLyricsEnabled = bluetoothLyricsEnabled,
                                onBluetoothLyricsChange = { viewModel.playerSettingsManager.setBluetoothLyricsEnabled(it) },
                                superLyricApiEnabled = superLyricApiEnabled,
                                onSuperLyricApiChange = { viewModel.playerSettingsManager.setSuperLyricApiEnabled(it) },
                                floatingLyricStatusLabel = floatingLyricStatusLabel,
                                onFloatingLyricClick = { showFloatingLyricSettings = true },
                                predictiveBackEnabled = predictiveBackEnabled,
                                onPredictiveBackChange = { viewModel.playerSettingsManager.setPredictiveBackEnabled(it) },
                                localDirectApiEnabled = localDirectApiEnabled,
                                onLocalDirectApiChange = { viewModel.playerSettingsManager.setLocalDirectApiEnabled(it) },
                                onLogoutClick = { viewModel.onRequestLogout() }
                            )
                        }

                        AuthPanel.CAPTCHA -> {
                            CaptchaPanel(
                                red = red,
                                helperText = uiState.errorMessage,
                                isRiskControlError = uiState.isRiskControlError,
                                phone = uiState.phone,
                                captcha = uiState.captcha,
                                captchaCooldownSeconds = uiState.captchaCooldownSeconds,
                                isLoading = uiState.isLoading,
                                onPhoneChange = { viewModel.onPhoneChanged(it) },
                                onCaptchaChange = { viewModel.onCaptchaChanged(it) },
                                onBack = { viewModel.onBackToMethods() },
                                onSendCaptcha = { viewModel.onSendCaptcha() },
                                onLogin = { viewModel.onCaptchaLogin() },
                                onSwitchToQr = { viewModel.onQrPanelOpened() }
                            )
                        }

                        AuthPanel.QR -> {
                            QrPanel(
                                red = red,
                                secondary = secondary,
                                qrHint = uiState.qrHint,
                                qrImageBase64 = uiState.qrLoginStart?.qrImageBase64,
                                isLoading = uiState.isLoading,
                                onBack = { viewModel.onBackToMethods() },
                                onRefresh = { viewModel.onRefreshQr() }
                            )
                        }
                    }
                }
            }
        }

        if (uiState.showLogoutConfirmDialog) {
            AdaptiveAlertDialog(
                onDismissRequest = { viewModel.onDismissLogoutConfirm() },
                title = "退出登录",
                text = "确定要退出当前账号吗？退出后你仍可随时重新登录。",
                confirmText = "退出",
                confirmColor = red,
                onConfirm = { viewModel.onConfirmLogout() },
                dismissText = "取消",
                onDismiss = { viewModel.onDismissLogoutConfirm() }
            )
        }

        audioQualityDialogTarget?.let { target ->
            val currentQuality = when (target) {
                AudioQualityDialogTarget.WIFI -> wifiAudioQuality
                AudioQualityDialogTarget.CELLULAR -> cellularAudioQuality
                AudioQualityDialogTarget.DOWNLOAD -> downloadAudioQuality
            }
            AudioQualitySettingsDialog(
                title = target.dialogTitle,
                currentQuality = currentQuality,
                onSelect = { quality ->
                    when (target) {
                        AudioQualityDialogTarget.WIFI -> viewModel.playerSettingsManager.setWifiAudioQuality(quality)
                        AudioQualityDialogTarget.CELLULAR -> viewModel.playerSettingsManager.setCellularAudioQuality(quality)
                        AudioQualityDialogTarget.DOWNLOAD -> viewModel.playerSettingsManager.setDownloadAudioQuality(quality)
                    }
                    audioQualityDialogTarget = null
                },
                onDismiss = { audioQualityDialogTarget = null }
            )
        }

        if (showTrackClickBehaviorDialog) {
            TrackClickBehaviorSettingsDialog(
                currentBehavior = trackClickBehavior,
                onSelect = { behavior ->
                    viewModel.playerSettingsManager.setTrackClickBehavior(behavior)
                    showTrackClickBehaviorDialog = false
                },
                onDismiss = { showTrackClickBehaviorDialog = false }
            )
        }

        if (showDownloadDirDialog) {
            DownloadDirectorySettingsDialog(
                currentPath = downloadDirectoryPath,
                onDismiss = { showDownloadDirDialog = false },
                onConfirm = { newPath ->
                    viewModel.playerSettingsManager.setDownloadDirectoryPath(newPath)
                    showDownloadDirDialog = false
                }
            )
        }

        if (showScanDirsDialog) {
            ScanDirectoriesSettingsDialog(
                currentDirectories = scanDirectories,
                onDismiss = { showScanDirsDialog = false },
                onConfirm = { dirs ->
                    viewModel.updateScanDirectories(dirs)
                    showScanDirsDialog = false
                }
            )
        }

        if (showThemeModeDialog) {
            ThemeModeSettingsDialog(
                currentMode = themeMode,
                onSelect = { mode ->
                    viewModel.playerSettingsManager.setThemeMode(mode)
                    showThemeModeDialog = false
                },
                onDismiss = { showThemeModeDialog = false }
            )
        }

        if (showTopAmbientColorDialog) {
            TopAmbientColorPickerDialog(
                currentColorArgb = topAmbientColorArgb,
                isAmbientEnabled = topAmbientEnabled,
                onApply = { argb ->
                    viewModel.playerSettingsManager.setTopAmbientColorArgb(argb)
                    if (!topAmbientEnabled) {
                        viewModel.playerSettingsManager.setTopAmbientEnabled(true)
                    }
                    showTopAmbientColorDialog = false
                },
                onDismiss = { showTopAmbientColorDialog = false }
            )
        }

        SnackbarHost(
            state = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun Header(onDismiss: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "账户与设置",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(44.dp) // 遵循 44.dp 最小触控区域尺寸
                .background(colors.surfaceVariant, CircleShape)
        ) {
            Icon(
                imageVector = MiuixIcons.Basic.Close,
                contentDescription = "关闭",
                tint = colors.iconPrimary
            )
        }
    }
}

@Composable
private fun MethodSelectionPanel(
    red: Color,
    secondary: Color,
    isLoggedIn: Boolean,
    avatarUrl: String?,
    displayName: String?,
    isProcessingLogout: Boolean,
    onCaptchaClick: () -> Unit,
    onQrClick: () -> Unit,
    wifiAudioQuality: OnlineAudioQuality,
    onWifiAudioQualityClick: () -> Unit,
    cellularAudioQuality: OnlineAudioQuality,
    onCellularAudioQualityClick: () -> Unit,
    trackClickBehavior: TrackClickBehavior,
    onTrackClickBehaviorClick: () -> Unit,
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
    bluetoothLyricsEnabled: Boolean,
    onBluetoothLyricsChange: (Boolean) -> Unit,
    superLyricApiEnabled: Boolean,
    onSuperLyricApiChange: (Boolean) -> Unit,
    floatingLyricStatusLabel: String,
    onFloatingLyricClick: () -> Unit,
    predictiveBackEnabled: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    localDirectApiEnabled: Boolean,
    onLocalDirectApiChange: (Boolean) -> Unit,
    onLogoutClick: () -> Unit
) {
    val colors = AppTheme.colors

    Column(modifier = Modifier.fillMaxWidth()) {
        if (isLoggedIn) {
            ProfileCard(
                avatarUrl = avatarUrl,
                displayName = displayName
            )
        } else {
            Card(
                colors = CardDefaults.defaultColors(color = colors.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                ArrowPreference(
                    title = "手机验证码登录",
                    titleColor = BasicComponentDefaults.titleColor(color = red),
                    onClick = onCaptchaClick
                )
                ArrowPreference(
                    title = "二维码登录",
                    titleColor = BasicComponentDefaults.titleColor(color = red),
                    onClick = onQrClick
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "登录账户以同步你的歌单、收藏和听歌记录。",
                color = secondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        AppSettingsSections(
            secondary = secondary,
            wifiAudioQuality = wifiAudioQuality,
            onWifiAudioQualityClick = onWifiAudioQualityClick,
            cellularAudioQuality = cellularAudioQuality,
            onCellularAudioQualityClick = onCellularAudioQualityClick,
            trackClickBehavior = trackClickBehavior,
            onTrackClickBehaviorClick = onTrackClickBehaviorClick,
            bluetoothLyricsEnabled = bluetoothLyricsEnabled,
            onBluetoothLyricsChange = onBluetoothLyricsChange,
            superLyricApiEnabled = superLyricApiEnabled,
            onSuperLyricApiChange = onSuperLyricApiChange,
            floatingLyricStatusLabel = floatingLyricStatusLabel,
            onFloatingLyricClick = onFloatingLyricClick,
            downloadAudioQuality = downloadAudioQuality,
            onDownloadAudioQualityClick = onDownloadAudioQualityClick,
            downloadDirectoryPath = downloadDirectoryPath,
            onDownloadDirectoryClick = onDownloadDirectoryClick,
            scanDirectories = scanDirectories,
            onScanDirectoriesClick = onScanDirectoriesClick,
            themeMode = themeMode,
            onThemeModeClick = onThemeModeClick,
            topAmbientEnabled = topAmbientEnabled,
            onTopAmbientEnabledChange = onTopAmbientEnabledChange,
            topAmbientColorArgb = topAmbientColorArgb,
            onTopAmbientColorClick = onTopAmbientColorClick,
            playerFluidBackgroundEnabled = playerFluidBackgroundEnabled,
            onPlayerFluidBackgroundEnabledChange = onPlayerFluidBackgroundEnabledChange,
            playerAudioReactiveBackgroundEnabled = playerAudioReactiveBackgroundEnabled,
            onPlayerAudioReactiveBackgroundEnabledChange = onPlayerAudioReactiveBackgroundEnabledChange,
            liquidGlassOpacity = liquidGlassOpacity,
            onLiquidGlassOpacityChange = onLiquidGlassOpacityChange,
            onLiquidGlassOpacityChangeFinished = onLiquidGlassOpacityChangeFinished,
            predictiveBackEnabled = predictiveBackEnabled,
            onPredictiveBackChange = onPredictiveBackChange,
            localDirectApiEnabled = localDirectApiEnabled,
            onLocalDirectApiChange = onLocalDirectApiChange
        )

        if (isLoggedIn) {
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onLogoutClick,
                enabled = !isProcessingLogout,
                colors = ButtonDefaults.buttonColors(
                    color = colors.surface,
                    disabledColor = colors.surface,
                    contentColor = red,
                    disabledContentColor = red.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isProcessingLogout) {
                    AppLoadingIndicator(
                        color = red,
                        strokeWidth = 2.dp,
                        size = 20.dp
                    )
                } else {
                    Text(
                        text = "退出登录",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = red
                    )
                }
            }
        }
    }
}
