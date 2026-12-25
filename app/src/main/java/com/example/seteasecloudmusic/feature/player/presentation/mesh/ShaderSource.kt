package com.example.seteasecloudmusic.feature.player.presentation.mesh

/** 流体背景 AGSL 着色器源码定义（Android 13+）。 */
internal object ShaderSource {
    /**
     * 网格流体背景片段着色器：
     * - `albumTexture`：专辑页 4 轮模糊 32x32 纹理
     * - `lyricsTexture`：歌词页 2 轮模糊 32x32 纹理（保留更多色彩空间层次）
     * - `lyricsMix`：专辑页（0）与歌词页（1）双贴图平滑插值系数
     * - `textureSize`：纹理像素尺寸
     * - `time`：累计流体相位（含音频低频速率微调），驱动 `time * 2.0` rad 旋转
     * - `audioResponse`：x=UV 缩放（音频鼓点微呼吸）、y=对比度、z=饱和度
     * - 末尾叠加高亮压制、蓝噪声抖动（抑制暗部 8-bit 色带）与径向暗角
     */
    const val MESH_SHADER = """
uniform shader albumTexture;
uniform shader lyricsTexture;
uniform float lyricsMix;
uniform float2 textureSize;
uniform float time;
uniform float3 audioResponse;

float gradientNoise(float2 position) {
    return fract(52.9829189 * fract(dot(position, float2(0.06711056, 0.00583715))));
}

float2 rotate(float2 value, float angle) {
    float s = sin(angle);
    float c = cos(angle);
    return float2(c * value.x - s * value.y, s * value.x + c * value.y);
}

half4 sampleSource(float2 texel) {
    half4 primary = albumTexture.eval(texel);
    if (lyricsMix <= 0.001) return primary;
    half4 lyrics = lyricsTexture.eval(texel);
    if (lyricsMix >= 0.999) return lyrics;
    return mix(primary, lyrics, half(lyricsMix));
}

half4 main(float2 uv) {
    float dither = gradientNoise(uv * 1440.0) / 255.0 - 0.5 / 255.0;
    float2 centered = uv - float2(0.2);
    float2 rotated = rotate(centered, time * 2.0);
    float2 finalUV = rotated / audioResponse.x + float2(0.5);
    half4 result = sampleSource(finalUV * textureSize);
    result.rgb = (result.rgb - half3(0.5)) * audioResponse.y + half3(0.5);
    float luminance = dot(result.rgb, half3(0.2126, 0.7152, 0.0722));
    result.rgb = mix(half3(luminance), result.rgb, audioResponse.z);
    // 柔和高亮滚降，防止音频律动增益时亮色峰值冲淡前景白色歌词
    half peak = max(result.r, max(result.g, result.b));
    result.rgb *= half(1.0) - half(0.13) * smoothstep(half(0.53), half(1.0), peak);
    result.rgb += half3(dither);
    float dist = distance(uv, float2(0.5));
    float vignette = 1.0 - smoothstep(0.3, 0.8, dist);
    result.rgb *= 0.6 + vignette * 0.4;
    result.rgb = clamp(result.rgb, half3(0.0), half3(1.0)) * result.a;
    return result;
}
"""
}

