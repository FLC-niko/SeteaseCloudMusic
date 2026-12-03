package com.example.seteasecloudmusic.feature.auth.presentation

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seteasecloudmusic.R
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.UserAvatar
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ProfileCard(
    avatarUrl: String?,
    displayName: String?
) {
    val colors = AppTheme.colors
    Card(
        colors = CardDefaults.defaultColors(color = colors.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                avatarUrl = avatarUrl,
                displayName = displayName,
                size = 52.dp, // 账户主页头像展示尺寸
                showBorder = false
            )
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName ?: "Setease 用户",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "账户",
                    fontSize = 14.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
internal fun CaptchaPanel(
    red: Color,
    helperText: String?,
    isRiskControlError: Boolean,
    phone: String,
    captcha: String,
    captchaCooldownSeconds: Int,
    isLoading: Boolean,
    onPhoneChange: (String) -> Unit,
    onCaptchaChange: (String) -> Unit,
    onBack: () -> Unit,
    onSendCaptcha: () -> Unit,
    onLogin: () -> Unit,
    onSwitchToQr: () -> Unit
) {
    val colors = AppTheme.colors
    val canSendCaptcha = !isLoading && captchaCooldownSeconds <= 0
    Column(modifier = Modifier.fillMaxWidth()) {
        PanelTitle(
            title = "手机验证码登录",
            onBack = onBack
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            cornerRadius = 24.dp,
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            val fieldColors = TextFieldDefaults.textFieldColors(
                backgroundColor = Color.Transparent,
                labelColor = colors.textSecondary,
                borderColor = Color.Transparent
            )
            @Suppress("DEPRECATION")
            TextField(
                value = phone,
                onValueChange = onPhoneChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                label = "请输入手机号",
                useLabelAsPlaceholder = true,
                textStyle = MiuixTheme.textStyles.body1.copy(color = colors.textPrimary),
                colors = fieldColors,
                cursorBrush = SolidColor(red),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = colors.divider,
                thickness = 1.dp
            )

            @Suppress("DEPRECATION")
            TextField(
                value = captcha,
                onValueChange = onCaptchaChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = "请输入验证码",
                useLabelAsPlaceholder = true,
                textStyle = MiuixTheme.textStyles.body1.copy(color = colors.textPrimary),
                colors = fieldColors,
                cursorBrush = SolidColor(red),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSendCaptcha,
                    cornerRadius = 16.dp,
                    colors = ButtonDefaults.buttonColors(
                        color = Color.Transparent,
                        disabledColor = Color.Transparent,
                        contentColor = red,
                        disabledContentColor = colors.textTertiary
                    ),
                    enabled = canSendCaptcha,
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
                ) {
                    if (isLoading) {
                        AppLoadingIndicator(color = red, strokeWidth = 2.dp, size = 18.dp)
                    } else if (captchaCooldownSeconds > 0) {
                        Text("${captchaCooldownSeconds}s 后重试")
                    } else {
                        Text("发送验证码")
                    }
                }

                Button(
                    onClick = onLogin,
                    cornerRadius = 16.dp,
                    colors = ButtonDefaults.buttonColorsPrimary(color = red, contentColor = Color.White),
                    enabled = !isLoading,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isLoading) {
                        AppLoadingIndicator(color = Color.White, strokeWidth = 2.dp, size = 18.dp)
                    } else {
                        Text("登录")
                    }
                }
            }
        }

        if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                color = red,
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )

            if (isRiskControlError) {
                Card(
                    cornerRadius = 20.dp,
                    colors = CardDefaults.defaultColors(color = colors.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "网易云对手机号验证码登录风控较严，建议直接改用更稳定的二维码扫码登录。",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        Button(
                            onClick = onSwitchToQr,
                            cornerRadius = 14.dp,
                            colors = ButtonDefaults.buttonColors(
                                color = Color.Transparent,
                                disabledColor = Color.Transparent,
                                contentColor = red,
                                disabledContentColor = colors.textTertiary
                            ),
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                        ) {
                            Text(
                                text = "改用二维码登录",
                                color = red,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QrPanel(
    red: Color,
    secondary: Color,
    qrHint: String,
    qrImageBase64: String?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val imageBitmap = remember(qrImageBase64) {
        qrImageBase64?.let { raw ->
            val base64 = raw.substringAfter(",", raw)
            runCatching {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    val isErrorState = imageBitmap == null && !isLoading
    val colors = AppTheme.colors

    Column(modifier = Modifier.fillMaxWidth()) {
        PanelTitle(
            title = "二维码登录",
            onBack = onBack
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            cornerRadius = 24.dp,
            colors = CardDefaults.defaultColors(color = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(190.dp) // 二维码卡片外框尺寸
                        .then(
                            if (isErrorState) {
                                Modifier.bouncyClickable(
                                    pressedScale = BouncyClickableDefaults.LargeCardPressedScale
                                ) { onRefresh() }
                            } else {
                                Modifier
                            }
                        )
                        .background(
                            if (imageBitmap != null) Color.White else colors.surfaceVariant,
                            RoundedCornerShape(20.dp)
                        )
                        .border(
                            1.dp,
                            colors.divider,
                            RoundedCornerShape(20.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading && imageBitmap == null -> {
                            AppLoadingIndicator(
                                color = red,
                                strokeWidth = 3.dp,
                                size = 36.dp
                            )
                        }
                        imageBitmap != null -> {
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = "登录二维码",
                                modifier = Modifier.size(170.dp) // 二维码实际绘制尺寸（四周保留 10.dp 静区）
                            )
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_cloud_off),
                                    contentDescription = "加载失败",
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "点击重新加载",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isErrorState) {
                    Card(
                        cornerRadius = 14.dp,
                        colors = CardDefaults.defaultColors(color = colors.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_error_outline),
                                contentDescription = null,
                                tint = colors.errorIcon,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = qrHint,
                                color = colors.errorContent,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "提示：请确认手机已联网，或服务器正常运行",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    Text(
                        text = qrHint,
                        color = secondary,
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onRefresh,
                    cornerRadius = 16.dp,
                    colors = ButtonDefaults.buttonColors(
                        color = Color.Transparent,
                        disabledColor = Color.Transparent,
                        contentColor = red,
                        disabledContentColor = colors.textTertiary
                    ),
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
                ) {
                    if (isLoading) {
                        AppLoadingIndicator(color = red, strokeWidth = 2.dp, size = 18.dp)
                    } else {
                        Text(if (isErrorState) "重新获取二维码" else "刷新二维码")
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelTitle(
    title: String,
    onBack: () -> Unit
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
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
            text = title,
            color = colors.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
