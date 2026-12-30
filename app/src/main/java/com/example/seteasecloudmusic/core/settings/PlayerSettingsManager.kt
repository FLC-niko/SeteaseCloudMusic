package com.example.seteasecloudmusic.core.settings

import android.content.Context
import com.example.seteasecloudmusic.core.lyric.FloatingLyricConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 应用主题外观模式。 */
enum class AppThemeMode(
    val title: String,
    val desc: String
) {
    SYSTEM("跟随系统", "自动匹配系统深浅色外观"),
    LIGHT("浅色模式", "始终使用浅色外观"),
    DARK("深色模式", "始终使用深色外观")
}

/** 在线播放与下载可选音质等级及其服务端 `levelKey` 与展示文案映射。 */
enum class OnlineAudioQuality(
    val title: String,
    val levelKey: String,
    val desc: String,
    val badgeText: String,
    val playerBadgeText: String = badgeText,
    val playerMenuLabel: String = title
) {
    STANDARD("标准", "standard", "标准码率 · 128 kbps", "标准音质", "标准", "标准 MP3"),
    HIGH("极高", "exhigh", "高清码率 · 320 kbps", "极高音质", "极高", "极高 HQ"),
    LOSSLESS("无损", "lossless", "无损压缩 · FLAC", "无损音质", "无损", "无损 SQ"),
    HIRES("Hi-Res", "hires", "高解析母带 · 24bit/96kHz", "Hi-Res", "Hi-Res", "高解析度无损 Hi-Res");

    companion object {
        // 播放器音质菜单可选项顺序
        val PlayerSelectableQualities: List<OnlineAudioQuality> = listOf(
            STANDARD,
            HIGH,
            LOSSLESS,
            HIRES
        )
    }
}

/** 点击单曲时的播放列表处理方式。 */
enum class TrackClickBehavior(
    val title: String,
    val desc: String
) {
    REPLACE_QUEUE(
        title = "切换整个歌单",
        desc = "用当前歌单或列表替换播放列表，并从所选歌曲开始播放"
    ),
    INSERT_SINGLE(
        title = "仅插入当前歌曲",
        desc = "保留现有播放列表，仅将所选歌曲插入当前位置并播放"
    )
}

/**
 * 播放器与全局偏好设置管理器，基于 SharedPreferences 持久化并通过 StateFlow 对外广播变更。
 * 设置项按四大领域组织：播放与歌词、下载与本地、外观与显示、通用与高级。
 */
@Singleton
class PlayerSettingsManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    init {
        INSTANCE = this
    }

    private val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // region 1. 播放与歌词

    private val _wifiAudioQuality = MutableStateFlow(
        loadSavedQuality(KEY_WIFI_AUDIO_QUALITY, DEFAULT_WIFI_AUDIO_QUALITY)
    )
    val wifiAudioQuality: StateFlow<OnlineAudioQuality> = _wifiAudioQuality.asStateFlow()

    private val _cellularAudioQuality = MutableStateFlow(
        loadSavedQuality(KEY_CELLULAR_AUDIO_QUALITY, DEFAULT_CELLULAR_AUDIO_QUALITY)
    )
    val cellularAudioQuality: StateFlow<OnlineAudioQuality> = _cellularAudioQuality.asStateFlow()

    private val _trackClickBehavior = MutableStateFlow(loadSavedTrackClickBehavior())
    val trackClickBehavior: StateFlow<TrackClickBehavior> = _trackClickBehavior.asStateFlow()

    private val _bluetoothLyricsEnabled = MutableStateFlow(loadSavedBluetoothLyrics())
    val bluetoothLyricsEnabled: StateFlow<Boolean> = _bluetoothLyricsEnabled.asStateFlow()

    private val _superLyricApiEnabled = MutableStateFlow(loadSavedSuperLyricApi())
    val superLyricApiEnabled: StateFlow<Boolean> = _superLyricApiEnabled.asStateFlow()

    private val _floatingLyricConfig = MutableStateFlow(loadSavedFloatingLyricConfig())
    val floatingLyricConfig: StateFlow<FloatingLyricConfig> = _floatingLyricConfig.asStateFlow()

    // endregion

    // region 2. 下载与本地

    private val _downloadAudioQuality = MutableStateFlow(
        loadSavedQuality(KEY_DOWNLOAD_AUDIO_QUALITY, DEFAULT_DOWNLOAD_AUDIO_QUALITY)
    )
    val downloadAudioQuality: StateFlow<OnlineAudioQuality> = _downloadAudioQuality.asStateFlow()

    private val _downloadDirectoryPath = MutableStateFlow(loadSavedDownloadDirectory())
    val downloadDirectoryPath: StateFlow<String> = _downloadDirectoryPath.asStateFlow()

    private val _scanDirectories = MutableStateFlow(loadSavedScanDirectories())
    val scanDirectories: StateFlow<List<String>> = _scanDirectories.asStateFlow()

    // endregion

    // region 3. 外观与显示

    private val _themeMode = MutableStateFlow(loadSavedThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _topAmbientEnabled = MutableStateFlow(loadSavedTopAmbientEnabled())
    val topAmbientEnabled: StateFlow<Boolean> = _topAmbientEnabled.asStateFlow()

    private val _topAmbientColorArgb = MutableStateFlow(loadSavedTopAmbientColorArgb())
    val topAmbientColorArgb: StateFlow<Int> = _topAmbientColorArgb.asStateFlow()

    private val _liquidGlassOpacity = MutableStateFlow(loadSavedLiquidGlassOpacity())
    val liquidGlassOpacity: StateFlow<Float> = _liquidGlassOpacity.asStateFlow()

    private val _playerFluidBackgroundEnabled = MutableStateFlow(loadSavedPlayerFluidBackgroundEnabled())
    val playerFluidBackgroundEnabled: StateFlow<Boolean> = _playerFluidBackgroundEnabled.asStateFlow()

    private val _playerAudioReactiveBackgroundEnabled =
        MutableStateFlow(loadSavedPlayerAudioReactiveBackgroundEnabled())
    val playerAudioReactiveBackgroundEnabled: StateFlow<Boolean> =
        _playerAudioReactiveBackgroundEnabled.asStateFlow()

    private val _playlistDetailStyle = MutableStateFlow(loadSavedPlaylistDetailStyle())
    val playlistDetailStyle: StateFlow<String> = _playlistDetailStyle.asStateFlow()

    // endregion

    // region 4. 通用与高级

    private val _predictiveBackEnabled = MutableStateFlow(loadSavedPredictiveBack())
    val predictiveBackEnabled: StateFlow<Boolean> = _predictiveBackEnabled.asStateFlow()

    private val _localDirectApiEnabled = MutableStateFlow(loadSavedLocalDirectApi())
    val localDirectApiEnabled: StateFlow<Boolean> = _localDirectApiEnabled.asStateFlow()

    // endregion

    // region Setters — 播放与歌词

    fun setWifiAudioQuality(quality: OnlineAudioQuality) {
        _wifiAudioQuality.value = quality
        prefs.edit().putString(KEY_WIFI_AUDIO_QUALITY, quality.name).apply()
    }

    fun setCellularAudioQuality(quality: OnlineAudioQuality) {
        _cellularAudioQuality.value = quality
        prefs.edit().putString(KEY_CELLULAR_AUDIO_QUALITY, quality.name).apply()
    }

    fun resolvePlaybackAudioQuality(isCellular: Boolean): OnlineAudioQuality {
        return if (isCellular) _cellularAudioQuality.value else _wifiAudioQuality.value
    }

    fun setPlaybackAudioQualityForNetwork(isCellular: Boolean, quality: OnlineAudioQuality) {
        if (isCellular) {
            setCellularAudioQuality(quality)
        } else {
            setWifiAudioQuality(quality)
        }
    }

    fun setTrackClickBehavior(behavior: TrackClickBehavior) {
        _trackClickBehavior.value = behavior
        prefs.edit().putString(KEY_TRACK_CLICK_BEHAVIOR, behavior.name).apply()
    }

    fun setBluetoothLyricsEnabled(enabled: Boolean) {
        _bluetoothLyricsEnabled.value = enabled
        prefs.edit().putBoolean(KEY_BLUETOOTH_LYRICS, enabled).apply()
    }

    fun setSuperLyricApiEnabled(enabled: Boolean) {
        _superLyricApiEnabled.value = enabled
        prefs.edit().putBoolean(KEY_SUPER_LYRIC_API, enabled).apply()
    }

    fun setFloatingLyricEnabled(enabled: Boolean) {
        val updated = _floatingLyricConfig.value.copy(enabled = enabled).sanitized()
        _floatingLyricConfig.value = updated
        prefs.edit().putBoolean(KEY_FLOATING_LYRIC_ENABLED, updated.enabled).apply()
    }

    fun setFloatingLyricXFraction(fraction: Float, persist: Boolean = true) {
        val updated = _floatingLyricConfig.value.copy(xFraction = fraction).sanitized()
        _floatingLyricConfig.value = updated
        if (persist) {
            prefs.edit().putFloat(KEY_FLOATING_LYRIC_X, updated.xFraction).apply()
        }
    }

    fun setFloatingLyricYFraction(fraction: Float, persist: Boolean = true) {
        val updated = _floatingLyricConfig.value.copy(yFraction = fraction).sanitized()
        _floatingLyricConfig.value = updated
        if (persist) {
            prefs.edit().putFloat(KEY_FLOATING_LYRIC_Y, updated.yFraction).apply()
        }
    }

    fun setFloatingLyricWidthFraction(fraction: Float, persist: Boolean = true) {
        val updated = _floatingLyricConfig.value.copy(widthFraction = fraction).sanitized()
        _floatingLyricConfig.value = updated
        if (persist) {
            prefs.edit().putFloat(KEY_FLOATING_LYRIC_WIDTH, updated.widthFraction).apply()
        }
    }

    fun setFloatingLyricColorArgb(argb: Int) {
        val updated = _floatingLyricConfig.value.copy(colorArgb = argb).sanitized()
        _floatingLyricConfig.value = updated
        prefs.edit().putInt(KEY_FLOATING_LYRIC_COLOR, updated.colorArgb).apply()
    }

    fun resetFloatingLyricAppearance() {
        val updated = FloatingLyricConfig(enabled = _floatingLyricConfig.value.enabled).sanitized()
        _floatingLyricConfig.value = updated
        prefs.edit()
            .putFloat(KEY_FLOATING_LYRIC_X, updated.xFraction)
            .putFloat(KEY_FLOATING_LYRIC_Y, updated.yFraction)
            .putFloat(KEY_FLOATING_LYRIC_WIDTH, updated.widthFraction)
            .putInt(KEY_FLOATING_LYRIC_COLOR, updated.colorArgb)
            .apply()
    }

    // endregion

    // region Setters — 下载与本地

    fun setDownloadAudioQuality(quality: OnlineAudioQuality) {
        _downloadAudioQuality.value = quality
        prefs.edit().putString(KEY_DOWNLOAD_AUDIO_QUALITY, quality.name).apply()
    }

    fun setDownloadDirectoryPath(path: String) {
        val normalized = normalizeDirectoryPath(path).ifBlank { DEFAULT_DOWNLOAD_DIRECTORY }
        _downloadDirectoryPath.value = normalized
        prefs.edit().putString(KEY_DOWNLOAD_DIRECTORY, normalized).apply()
    }

    fun setScanDirectories(directories: List<String>) {
        val normalized = directories
            .map { normalizeDirectoryPath(it) }
            .filter { it.isNotBlank() }
            .distinct()
            .ifEmpty { DEFAULT_SCAN_DIRECTORIES }
        _scanDirectories.value = normalized
        prefs.edit().putString(KEY_SCAN_DIRECTORIES, normalized.joinToString("\n")).apply()
    }

    fun resetScanDirectoriesToDefault() {
        setScanDirectories(DEFAULT_SCAN_DIRECTORIES)
    }

    // endregion

    // region Setters — 外观与显示

    fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun setTopAmbientEnabled(enabled: Boolean) {
        _topAmbientEnabled.value = enabled
        prefs.edit().putBoolean(KEY_TOP_AMBIENT_ENABLED, enabled).apply()
    }

    fun setTopAmbientColorArgb(argb: Int) {
        _topAmbientColorArgb.value = argb
        prefs.edit().putInt(KEY_TOP_AMBIENT_COLOR_ARGB, argb).apply()
    }

    fun setLiquidGlassOpacity(level: Float, persist: Boolean = true) {
        val clamped = if (level.isNaN()) {
            DEFAULT_LIQUID_GLASS_OPACITY
        } else {
            level.coerceIn(MIN_LIQUID_GLASS_OPACITY, MAX_LIQUID_GLASS_OPACITY)
        }
        _liquidGlassOpacity.value = clamped
        if (persist) {
            prefs.edit().putFloat(KEY_LIQUID_GLASS_OPACITY, clamped).apply()
        }
    }

    fun setPlayerFluidBackgroundEnabled(enabled: Boolean) {
        _playerFluidBackgroundEnabled.value = enabled
        prefs.edit().putBoolean(KEY_PLAYER_FLUID_BACKGROUND_ENABLED, enabled).apply()
    }

    fun setPlayerAudioReactiveBackgroundEnabled(enabled: Boolean) {
        _playerAudioReactiveBackgroundEnabled.value = enabled
        prefs.edit().putBoolean(KEY_PLAYER_AUDIO_REACTIVE_BACKGROUND_ENABLED, enabled).apply()
    }

    fun setPlaylistDetailStyle(styleId: String) {
        _playlistDetailStyle.value = styleId
        prefs.edit().putString(KEY_PLAYLIST_STYLE, styleId).apply()
    }

    // endregion

    // region Setters — 通用与高级

    fun setPredictiveBackEnabled(enabled: Boolean) {
        _predictiveBackEnabled.value = enabled
        prefs.edit().putBoolean(KEY_PREDICTIVE_BACK, enabled).apply()
    }

    fun setLocalDirectApiEnabled(enabled: Boolean) {
        _localDirectApiEnabled.value = enabled
        prefs.edit().putBoolean(KEY_LOCAL_DIRECT_API, enabled).apply()
    }

    // endregion

    // region Loaders

    private fun loadSavedQuality(
        key: String,
        defaultQuality: OnlineAudioQuality
    ): OnlineAudioQuality {
        val savedSpecific = prefs.getString(key, null)
        val legacyQuality = prefs.getString(KEY_AUDIO_QUALITY, null)
        return resolveInitialQuality(
            savedSpecificName = savedSpecific,
            legacyQualityName = legacyQuality,
            defaultQuality = defaultQuality
        )
    }

    private fun loadSavedTrackClickBehavior(): TrackClickBehavior {
        return resolveTrackClickBehavior(prefs.getString(KEY_TRACK_CLICK_BEHAVIOR, null))
    }

    private fun loadSavedBluetoothLyrics(): Boolean {
        return prefs.getBoolean(KEY_BLUETOOTH_LYRICS, false)
    }

    private fun loadSavedSuperLyricApi(): Boolean {
        return prefs.getBoolean(KEY_SUPER_LYRIC_API, true)
    }

    private fun loadSavedFloatingLyricConfig(): FloatingLyricConfig {
        return FloatingLyricConfig(
            enabled = prefs.getBoolean(KEY_FLOATING_LYRIC_ENABLED, false),
            xFraction = prefs.getFloat(KEY_FLOATING_LYRIC_X, FloatingLyricConfig.DEFAULT_X_FRACTION),
            yFraction = prefs.getFloat(KEY_FLOATING_LYRIC_Y, FloatingLyricConfig.DEFAULT_Y_FRACTION),
            widthFraction = prefs.getFloat(KEY_FLOATING_LYRIC_WIDTH, FloatingLyricConfig.DEFAULT_WIDTH_FRACTION),
            colorArgb = prefs.getInt(KEY_FLOATING_LYRIC_COLOR, FloatingLyricConfig.DEFAULT_COLOR_ARGB)
        ).sanitized()
    }

    private fun loadSavedDownloadDirectory(): String {
        val saved = prefs.getString(KEY_DOWNLOAD_DIRECTORY, null)
        return saved?.let(::normalizeDirectoryPath)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_DOWNLOAD_DIRECTORY
    }

    private fun loadSavedScanDirectories(): List<String> {
        if (!prefs.contains(KEY_SCAN_DIRECTORIES)) {
            return DEFAULT_SCAN_DIRECTORIES
        }
        val raw = prefs.getString(KEY_SCAN_DIRECTORIES, null).orEmpty()
        return raw.lineSequence()
            .map(::normalizeDirectoryPath)
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
            .ifEmpty { DEFAULT_SCAN_DIRECTORIES }
    }

    private fun loadSavedThemeMode(): AppThemeMode {
        val name = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
        return try {
            AppThemeMode.valueOf(name ?: AppThemeMode.SYSTEM.name)
        } catch (_: Exception) {
            AppThemeMode.SYSTEM
        }
    }

    private fun loadSavedTopAmbientEnabled(): Boolean {
        return prefs.getBoolean(KEY_TOP_AMBIENT_ENABLED, true)
    }

    private fun loadSavedTopAmbientColorArgb(): Int {
        return prefs.getInt(KEY_TOP_AMBIENT_COLOR_ARGB, DEFAULT_TOP_AMBIENT_COLOR_ARGB)
    }

    private fun loadSavedLiquidGlassOpacity(): Float {
        val raw = prefs.getFloat(KEY_LIQUID_GLASS_OPACITY, DEFAULT_LIQUID_GLASS_OPACITY)
        return if (raw.isNaN()) {
            DEFAULT_LIQUID_GLASS_OPACITY
        } else {
            raw.coerceIn(MIN_LIQUID_GLASS_OPACITY, MAX_LIQUID_GLASS_OPACITY)
        }
    }

    private fun loadSavedPlayerFluidBackgroundEnabled(): Boolean {
        return prefs.getBoolean(
            KEY_PLAYER_FLUID_BACKGROUND_ENABLED,
            DEFAULT_PLAYER_FLUID_BACKGROUND_ENABLED
        )
    }

    private fun loadSavedPlayerAudioReactiveBackgroundEnabled(): Boolean {
        return prefs.getBoolean(
            KEY_PLAYER_AUDIO_REACTIVE_BACKGROUND_ENABLED,
            DEFAULT_PLAYER_AUDIO_REACTIVE_BACKGROUND_ENABLED
        )
    }

    private fun loadSavedPlaylistDetailStyle(): String {
        return prefs.getString(KEY_PLAYLIST_STYLE, "apple_music") ?: "apple_music"
    }

    private fun loadSavedPredictiveBack(): Boolean {
        return prefs.getBoolean(KEY_PREDICTIVE_BACK, true)
    }

    private fun loadSavedLocalDirectApi(): Boolean {
        return prefs.getBoolean(KEY_LOCAL_DIRECT_API, true)
    }

    // endregion

    companion object {
        private const val PREF_NAME = "app_settings_prefs" // 全局设置 SharedPreferences 文件名

        // 1. 播放与歌词 Keys（保留 KEY_AUDIO_QUALITY 作为老版本单音质设置无损迁移 Key）
        private const val KEY_AUDIO_QUALITY = "player_audio_quality"
        private const val KEY_WIFI_AUDIO_QUALITY = "player_audio_quality_wifi"
        private const val KEY_CELLULAR_AUDIO_QUALITY = "player_audio_quality_cellular"
        private const val KEY_TRACK_CLICK_BEHAVIOR = "player_track_click_behavior" // 点击单曲播放行为 Key（默认切换整个歌单）
        private const val KEY_BLUETOOTH_LYRICS = "player_bluetooth_lyrics"     // 蓝牙歌词推送开关 Key（默认 false）
        private const val KEY_SUPER_LYRIC_API = "player_super_lyric_api"       // 超级歌词/状态栏歌词开关 Key（默认 true）
        private const val KEY_FLOATING_LYRIC_ENABLED = "player_floating_lyric_enabled"
        private const val KEY_FLOATING_LYRIC_X = "player_floating_lyric_x_fraction"
        private const val KEY_FLOATING_LYRIC_Y = "player_floating_lyric_y_fraction"
        private const val KEY_FLOATING_LYRIC_WIDTH = "player_floating_lyric_width_fraction"
        private const val KEY_FLOATING_LYRIC_COLOR = "player_floating_lyric_color_argb"

        // 2. 下载与本地 Keys
        private const val KEY_DOWNLOAD_AUDIO_QUALITY = "download_audio_quality"
        private const val KEY_DOWNLOAD_DIRECTORY = "download_directory_path"    // 歌曲下载保存目录 Key
        private const val KEY_SCAN_DIRECTORIES = "local_scan_directories"       // 本地音乐扫描目录列表 Key（换行分隔）

        // 3. 外观与显示 Keys
        private const val KEY_THEME_MODE = "app_theme_mode"                     // 应用深浅主题模式 Key（默认 AppThemeMode.SYSTEM）
        private const val KEY_TOP_AMBIENT_ENABLED = "top_ambient_enabled"       // 顶部氛围背景开关 Key（默认 true）
        private const val KEY_TOP_AMBIENT_COLOR_ARGB = "top_ambient_color_argb" // 顶部氛围背景色 ARGB 整数值 Key
        private const val KEY_LIQUID_GLASS_OPACITY = "liquid_glass_opacity_level" // 液态玻璃通透度/磨砂调节值 Key（[-1f, 1f]，默认 0f）
        private const val KEY_PLAYER_FLUID_BACKGROUND_ENABLED = "player_fluid_background_enabled" // 播放页流体背景开关 Key（默认 true）
        private const val KEY_PLAYER_AUDIO_REACTIVE_BACKGROUND_ENABLED = "player_audio_reactive_background_enabled" // 流体背景音频频谱律动开关 Key（默认 true）
        private const val KEY_PLAYLIST_STYLE = "playlist_detail_style"          // 歌单详情页样式标识 Key（默认 "apple_music"）

        // 4. 通用与高级 Keys
        private const val KEY_PREDICTIVE_BACK = "predictive_back_enabled"       // 预测性返回手势开关 Key（默认 true）
        private const val KEY_LOCAL_DIRECT_API = "local_direct_api_enabled"     // 本地直连接口开关 Key（默认 true）

        /** 全新安装下三项音质的默认档位。 */
        val DEFAULT_WIFI_AUDIO_QUALITY: OnlineAudioQuality = OnlineAudioQuality.HIGH
        val DEFAULT_CELLULAR_AUDIO_QUALITY: OnlineAudioQuality = OnlineAudioQuality.STANDARD
        val DEFAULT_DOWNLOAD_AUDIO_QUALITY: OnlineAudioQuality = OnlineAudioQuality.LOSSLESS

        /**
         * 解析音质初始值：优先读取新分项 Key，缺失时无损继承老版本单音质 Key，均缺失或非法时回落默认值。
         */
        internal fun resolveInitialQuality(
            savedSpecificName: String?,
            legacyQualityName: String?,
            defaultQuality: OnlineAudioQuality
        ): OnlineAudioQuality {
            val candidate = savedSpecificName ?: legacyQualityName ?: return defaultQuality
            return try {
                OnlineAudioQuality.valueOf(candidate)
            } catch (_: Exception) {
                defaultQuality
            }
        }

        /** 全新安装下点击歌曲的默认播放行为（保持与历史版本一致，默认切换整个歌单）。 */
        val DEFAULT_TRACK_CLICK_BEHAVIOR: TrackClickBehavior = TrackClickBehavior.REPLACE_QUEUE

        /** 解析点击歌曲播放行为配置；未配置或非法值时回落默认模式。 */
        internal fun resolveTrackClickBehavior(savedName: String?): TrackClickBehavior {
            if (savedName.isNullOrBlank()) return DEFAULT_TRACK_CLICK_BEHAVIOR
            return try {
                TrackClickBehavior.valueOf(savedName)
            } catch (_: Exception) {
                DEFAULT_TRACK_CLICK_BEHAVIOR
            }
        }

        /** 默认下载保存目录与默认扫描目录之一。 */
        const val DEFAULT_DOWNLOAD_DIRECTORY = "/storage/emulated/0/Music/"

        /** 网易云音乐客户端下载目录快捷路径，同时作为默认扫描目录之一。 */
        const val NETEASE_DOWNLOAD_DIRECTORY = "/storage/emulated/0/Download/netease/cloudmusic/Music/"

        /** 下载目录可选快捷路径列表。 */
        val QUICK_DOWNLOAD_DIRECTORIES: List<String> = listOf(
            DEFAULT_DOWNLOAD_DIRECTORY,
            NETEASE_DOWNLOAD_DIRECTORY
        )

        /** 默认本地扫描目录列表（默认全扫两个常用目录）。 */
        val DEFAULT_SCAN_DIRECTORIES: List<String> = listOf(
            DEFAULT_DOWNLOAD_DIRECTORY,
            NETEASE_DOWNLOAD_DIRECTORY
        )

        private val MULTIPLE_SLASHES_REGEX = Regex("/+")

        /** 统一规范目录格式（处理 `/sdcard` 前缀、重复斜杠并保留末尾 `/`）。 */
        fun normalizeDirectoryPath(raw: String): String {
            val trimmed = raw.trim().replace('\\', '/')
            if (trimmed.isBlank()) return ""
            var collapsed = trimmed.replace(MULTIPLE_SLASHES_REGEX, "/")
            if (collapsed == "/sdcard" || collapsed.startsWith("/sdcard/")) {
                collapsed = "/storage/emulated/0" + collapsed.removePrefix("/sdcard")
            }
            if (!collapsed.startsWith("/")) {
                collapsed = "/$collapsed"
            }
            return if (collapsed.endsWith("/")) collapsed else "$collapsed/"
        }

        /** 提取简短目录展示标签，供设置列表右侧摘要展示。 */
        fun formatDirectoryShortLabel(path: String): String {
            val normalized = normalizeDirectoryPath(path)
            return when (normalized) {
                DEFAULT_DOWNLOAD_DIRECTORY -> "Music"
                NETEASE_DOWNLOAD_DIRECTORY -> "网易云目录"
                else -> normalized.trimEnd('/').substringAfterLast('/').ifBlank { normalized }
            }
        }

        /** 顶部氛围背景默认颜色（ARGB）。 */
        const val DEFAULT_TOP_AMBIENT_COLOR_ARGB: Int = 0xFFFFE8ED.toInt()

        /** 液态玻璃最通透档位下限（Clear）。 */
        const val MIN_LIQUID_GLASS_OPACITY: Float = -1f

        /** 液态玻璃默认档位（0f，保持原有默认光学参数）。 */
        const val DEFAULT_LIQUID_GLASS_OPACITY: Float = 0f

        /** 液态玻璃最磨砂档位上限（Tinted）。 */
        const val MAX_LIQUID_GLASS_OPACITY: Float = 1f

        /** 播放页流体背景默认开关状态（默认开启）。 */
        const val DEFAULT_PLAYER_FLUID_BACKGROUND_ENABLED: Boolean = true

        /** 播放页流体背景音频频谱律动默认开关状态（默认开启）。 */
        const val DEFAULT_PLAYER_AUDIO_REACTIVE_BACKGROUND_ENABLED: Boolean = true

        @Volatile
        private var INSTANCE: PlayerSettingsManager? = null

        fun getInstance(context: Context): PlayerSettingsManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PlayerSettingsManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
