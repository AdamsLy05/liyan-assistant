/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.data.experience.DefaultExperience
import com.myai.afterimage.data.experience.ExperienceProfile
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 主题入口（05 §13.1：主题集中管理，页面不得各自定义全局主题参数）。
 *
 * 这一版做了三件 4.4.0 没做的事：
 *  1. **亮色主题真的有一套**：以前只给了 `darkColorScheme`，白天模式下 Material 组件（对话框、
 *     输入框、Snackbar、BottomSheet）全部按暗色配色渲染 —— 与页面自绘的暖纸色直接打架。
 *     现在按语义令牌分别构造 light/dark 两套 ColorScheme（05 §5.2：深色不是反色）。
 *  2. **语义颜色通过 CompositionLocal 提供**（`LocalLiyanColors`），业务页不必再 `if (isDark)`。
 *  3. **动效令牌随主题提供**（`LocalMotion`），并接入系统"移除动画"设置（07 §3.4 / 02 §4.4）。
 */
@Composable
fun AfterImageTheme(
    /** 测试/预览时可强制指定，正常运行传 null 由系统设置决定 */
    reduceMotionOverride: Boolean? = null,
    /** 测试与截图可注入固定体验配置 */
    experienceOverride: ExperienceProfile? = null,
    content: @Composable () -> Unit
) {
    val colors = Palette.colors
    val fallbackFlow = remember { MutableStateFlow(DefaultExperience) }
    val storeFlow = runCatching { AppGraph.experience.profile }.getOrNull() ?: fallbackFlow
    val storedExperience by storeFlow.collectAsState()
    val experience = experienceOverride ?: storedExperience
    val reduce = reduceMotionOverride ?: rememberReduceMotion()
    val motion = remember(reduce, experience.motionEnabled, experience.motionScale, experience.motionSpeed) {
        LiyanMotion(
            reduceMotion = reduce || !experience.motionEnabled,
            userScale = experience.motionScale,
            userSpeed = experience.motionSpeed
        )
    }
    val scheme = remember(colors) { colors.toColorScheme() }

    CompositionLocalProvider(
        LocalLiyanColors provides colors,
        LocalMotion provides motion,
        LocalExperience provides experience
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = LiyanType.material,
            shapes = LiyanShapes.material,
            content = content
        )
    }
}

/** 语义色板 → Material ColorScheme 的映射（只映射用得到的角色，不做无意义填充） */
private fun LiyanColors.toColorScheme() = if (isDark) {
    val blendedSecondary = lerp(brand, info, 0.34f)
    darkColorScheme(
        primary = brand,
        onPrimary = bg,
        primaryContainer = brandContainer,
        onPrimaryContainer = brand,
        secondary = blendedSecondary,
        onSecondary = bg,
        background = bg,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceRaised,
        onSurfaceVariant = textSecondary,
        surfaceContainer = surfaceRaised,
        surfaceContainerHigh = surfaceRaised,
        surfaceContainerLow = surfaceSunken,
        outline = outlineSubtle,
        outlineVariant = outlineStrong,
        error = danger,
        onError = bg,
        errorContainer = danger.copy(alpha = 0.16f),
        onErrorContainer = danger,
        tertiary = creative,
        onTertiary = bg,
        scrim = scrim,
        inverseSurface = textPrimary,
        inverseOnSurface = bg
    )
} else {
    val blendedSecondary = lerp(brand, info, 0.28f)
    lightColorScheme(
        primary = brand,
        onPrimary = Color.White,
        primaryContainer = brandContainer,
        onPrimaryContainer = brand,
        secondary = blendedSecondary,
        onSecondary = Color.White,
        background = bg,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceSunken,
        onSurfaceVariant = textSecondary,
        surfaceContainer = surfaceRaised,
        surfaceContainerHigh = surfaceRaised,
        surfaceContainerLow = surfaceSunken,
        outline = outlineSubtle,
        outlineVariant = outlineStrong,
        error = danger,
        onError = Color.White,
        errorContainer = danger.copy(alpha = 0.12f),
        onErrorContainer = danger,
        tertiary = creative,
        onTertiary = Color.White,
        scrim = scrim,
        inverseSurface = textPrimary,
        inverseOnSurface = bg
    )
}
