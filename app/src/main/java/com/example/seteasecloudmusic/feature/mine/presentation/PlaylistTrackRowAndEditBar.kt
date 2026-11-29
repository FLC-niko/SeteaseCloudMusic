package com.example.seteasecloudmusic.feature.mine.presentation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.CheckboxDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.state.ToggleableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.R
import com.example.seteasecloudmusic.core.common.toCoverThumbnailUrl
import com.example.seteasecloudmusic.core.model.Track

/**
 * 歌单曲目单行（支持深浅双色，支持正常与多选排序编辑模式）
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlaylistDetailTrackRow(
    index: Int,
    track: Track,
    isDark: Boolean = false,
    isEditMode: Boolean = false,
    isSelected: Boolean = false,
    canReorder: Boolean = true,
    showTrackCover: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleSelect: (() -> Unit)? = null,
    onMoreClick: () -> Unit,
    dragHandleModifier: Modifier = Modifier
) {
    val leadingWidth by animateDpAsState(
        targetValue = if (isEditMode) 32.dp else 28.dp, // 编辑态左侧勾选框/序号列宽度过渡
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "trackRowLeadingWidth"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (isEditMode) {
                    Modifier.clickable(onClick = { onToggleSelect?.invoke() })
                } else {
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                }
            )
            .padding(start = 4.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. 左侧序号 / 编辑勾选框
        Box(
            modifier = Modifier.width(leadingWidth),
            contentAlignment = Alignment.CenterStart
        ) {
            if (isEditMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = { onToggleSelect?.invoke() }),
                    contentAlignment = Alignment.CenterStart
                ) {
                    SelectionCheckbox(
                        isSelected = isSelected,
                        isDark = isDark
                    )
                }
            } else {
                Text(
                    text = index.toString(),
                    style = MiuixTheme.textStyles.body2.copy(
                        color = if (isDark) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.48f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                )
            }
        }

        // 2. 封面缩略方块（专辑页所有歌曲共享同一张封面，隐藏每行前面的封面）
        if (showTrackCover) {
            val coverUrl = (track.coverUrl ?: track.album.coverUrl)?.takeIf { it.isNotBlank() }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("playlist_track_cover")
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDark) Color(0x14FFFFFF) else Color.Black.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                if (coverUrl != null) {
                    AsyncImage(
                        model = coverUrl.toCoverThumbnailUrl(180), // 曲目行封面缩略图采样尺寸（px）
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = MiuixIcons.Music,
                        contentDescription = null,
                        tint = if (isDark) Color.White.copy(alpha = 0.8f) else PlaylistDetailAccentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
        } else {
            Spacer(modifier = Modifier.width(6.dp))
        }

        // 3. 歌曲标题与歌手专辑
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                style = MiuixTheme.textStyles.body1.copy(
                    color = if (isDark) Color.White else PlaylistTextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val artistText = track.artists.joinToString(" / ") { it.name }.ifBlank { "未知歌手" }
            val albumText = track.album.title
            val subtitle = if (albumText.isNotBlank() && albumText != "本地音乐") {
                "$artistText · $albumText"
            } else {
                artistText
            }

            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.footnote1.copy(
                    color = if (isDark) Color(0x9EFFFFFF) else Color.Black.copy(alpha = 0.56f),
                    fontSize = 13.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 4. 右侧区域：正常模式下展示竖置三点，支持排序的歌单在编辑模式下展示三道横线拖拽排序把手
        if (isEditMode) {
            if (canReorder) {
                ReorderDragHandle(
                    isDark = isDark,
                    modifier = dragHandleModifier
                )
            }
        } else {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = "更多操作",
                    tint = if (isDark) Color(0x9EFFFFFF) else Color.Black.copy(alpha = 0.54f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * 多选模式勾选框（基于 Miuix [Checkbox]）。
 */
@Composable
internal fun SelectionCheckbox(
    isSelected: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Checkbox(
        state = if (isSelected) ToggleableState.On else ToggleableState.Off,
        onClick = null,
        modifier = modifier,
        colors = CheckboxDefaults.checkboxColors(
            checkedForegroundColor = Color.White,
            uncheckedForegroundColor = Color.Transparent,
            checkedBackgroundColor = PlaylistDetailAccentColor,
            uncheckedBackgroundColor = if (isDark) Color.White.copy(alpha = 0.24f) else Color(0xFFD6D6DC)
        )
    )
}

/**
 * 拖拽排序把手图标（三道横向圆角短线）。
 */
@Composable
internal fun ReorderDragHandle(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(40.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(3.5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(width = 16.dp, height = 2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.45f) else Color(0xFF9E9EA4))
                )
            }
        }
    }
}

/**
 * 多选底部悬浮操作栏（下一首播放、收藏到歌单、下载、删除）。
 */
@Composable
internal fun PlaylistEditBottomBar(
    selectedCount: Int,
    isDark: Boolean,
    backgroundColor: Color,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    canDelete: Boolean = true,
    modifier: Modifier = Modifier
) {
    val hasSelection = selectedCount > 0
    val activeAlpha = if (hasSelection) 1f else 0.38f // 底部操作按钮有选中项/无选中项透明度
    val iconTint = (if (isDark) Color.White else Color(0xFF222222)).copy(alpha = activeAlpha)
    val textTint = (if (isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF444444)).copy(alpha = activeAlpha)
    val deleteAlpha = if (!canDelete) 0.28f else if (hasSelection) 1f else 0.38f // 删除按钮禁用态透明度
    val deleteIconTint = (if (isDark) Color.White else Color(0xFF222222)).copy(alpha = deleteAlpha)
    val deleteTextTint = (if (isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF444444)).copy(alpha = deleteAlpha)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = backgroundColor,
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(
                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
                thickness = 0.5.dp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. 下一首播放
                EditBottomActionItem(
                    icon = R.drawable.ic_action_play_next,
                    label = "下一首播放",
                    iconTint = iconTint,
                    textTint = textTint,
                    onClick = onPlayNext,
                    modifier = Modifier.weight(1f)
                )

                // 2. 收藏到歌单
                EditBottomActionItem(
                    icon = R.drawable.ic_action_add_to_playlist,
                    label = "收藏到歌单",
                    iconTint = iconTint,
                    textTint = textTint,
                    onClick = onAddToPlaylist,
                    modifier = Modifier.weight(1f)
                )

                // 3. 下载
                EditBottomActionItem(
                    icon = R.drawable.ic_action_download,
                    label = "下载",
                    iconTint = iconTint,
                    textTint = textTint,
                    onClick = onDownload,
                    modifier = Modifier.weight(1f)
                )

                // 4. 删除
                EditBottomActionItem(
                    icon = R.drawable.ic_delete_history,
                    label = "删除",
                    iconTint = deleteIconTint,
                    textTint = deleteTextTint,
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EditBottomActionItem(
    icon: Int,
    label: String,
    iconTint: Color,
    textTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = textTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
