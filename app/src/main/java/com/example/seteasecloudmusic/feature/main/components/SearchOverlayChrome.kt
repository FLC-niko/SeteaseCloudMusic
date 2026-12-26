package com.example.seteasecloudmusic.feature.main.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.UserAvatarButton
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.feature.search.presentation.SearchViewModel
import com.kyant.backdrop.Backdrop
import androidx.compose.ui.res.painterResource
import com.example.seteasecloudmusic.R

/**
 * 搜索页大标题顶栏，位于搜索页内部随页面一起横向滑动，并处于二级页面（如艺人详情）下层。
 */
@Composable
internal fun SearchPageTopHeader(
    avatarUrl: String?,
    displayName: String?,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeTopInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
    Box(modifier = modifier.fillMaxWidth().horizontalCutoutSafePadding()) {
        LargePageTitle(
            title = "搜索",
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(safeTopInsets)
                .padding(start = 20.dp, top = 14.dp)
        )

        UserAvatarButton(
            avatarUrl = avatarUrl,
            displayName = displayName,
            onClick = onAvatarClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(safeTopInsets)
                .padding(end = 20.dp, top = 14.dp)
        )
    }
}

@Composable
private fun LargePageTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        fontSize = 34.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.8).sp,
        fontWeight = FontWeight.Bold,
        color = AppTheme.colors.textPrimary,
        modifier = modifier
    )
}

/**
 * 顶部/底部搜索输入框内容。
 *
 * 搜索状态在这里**独立订阅**，而不是在 [AppNavigation] 里读取：
 * `SearchViewModel.uiState` 每输入一个字符就会变化，若在外壳作用域读取，
 * 整个导航外壳（玻璃 Backdrop、导航项、各覆盖层）都会随每次按键一起重组。
 */
@Composable
internal fun SearchQueryInputContent(
    viewModel: SearchViewModel,
    enabled: Boolean,
    autoFocusOnExpand: Boolean = false,
    onAutoFocusConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val colors = AppTheme.colors

    LaunchedEffect(autoFocusOnExpand, enabled) {
        if (autoFocusOnExpand && enabled) {
            // 等待一帧确保输入框完成挂载与布局后再请求焦点并拉起软键盘
            withFrameNanos { }
            focusRequester.requestFocus()
            keyboardController?.show()
            onAutoFocusConsumed()
        }
    }

    val searchTextStyle = MiuixTheme.textStyles.body1.copy(
        color = colors.textPrimary,
        fontSize = 15.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.Both
        )
    )

    val performSearch = {
        keyboardController?.hide()
        focusManager.clearFocus()
        viewModel.onSearchSubmit()
    }

    BasicTextField(
        value = uiState.query,
        onValueChange = { viewModel.onQueryChanged(it) },
        enabled = enabled,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { performSearch() }),
        cursorBrush = SolidColor(colors.accent),
        modifier = modifier
            .focusRequester(focusRequester)
            .fillMaxWidth()
            .fillMaxHeight()
            .onKeyEvent { keyEvent ->
                if (keyEvent.key == Key.Enter) {
                    performSearch()
                    true
                } else {
                    false
                }
            },
        singleLine = true,
        textStyle = searchTextStyle,
        decorationBox = { innerTextField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (uiState.query.isEmpty()) {
                        Text(
                            text = "搜你想听的",
                            color = colors.textSecondary,
                            style = searchTextStyle.copy(color = colors.textSecondary),
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
                if (uiState.query.isNotEmpty()) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_nav_close),
                        contentDescription = "清空搜索",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .bouncyClickable(pressedScale = BouncyClickableDefaults.CompactPressedScale) {
                                viewModel.onClearQuery()
                            }
                    )
                }
            }
        }
    )
}
