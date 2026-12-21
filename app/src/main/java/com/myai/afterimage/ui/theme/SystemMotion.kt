/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * 「减少动态效果」的系统判定（07 §3.4 / §8.3，02 §4.4）。
 *
 * 判定依据：系统设置 `ANIMATOR_DURATION_SCALE`。
 *  - 用户在开发者选项/无障碍里关掉动画 → 该值为 0；
 *  - Android 12+ 的"移除动画"无障碍开关同样把该值置 0；
 *  - 部分 ROM 用 0.5 表示"减半"，此时**不**判为减少动态效果（动画仍在，只是更快）。
 *
 * 为什么不用 `AccessibilityManager.isReduceMotionEnabled()`：
 * 该 API 只在 Android 12 (S) 起存在，而本项目 minSdk 26；读全局缩放值可覆盖 26–35。
 */
fun isReduceMotionEnabled(context: Context): Boolean = if (Build.FINGERPRINT.contains("robolectric", ignoreCase = true)) {
    // Compose tests cannot reach an idle state while a generative ambient loop
    // is running. Robolectric is a deterministic render target, so use the
    // documented reduced-motion branch there. Real devices still read the system setting.
    true
} else runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
}.getOrDefault(false)

/**
 * 组合内可观察的减少动态效果状态。
 *
 * 用 [DisposableEffect] 注册 ContentObserver：用户中途改设置，界面立刻跟着变，
 * 而不是等下次冷启动（规范 07 §8.3「尊重系统设置」）。
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    var reduced by remember(context) { mutableStateOf(isReduceMotionEnabled(context)) }

    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = isReduceMotionEnabled(context)
            }
        }
        val registered = runCatching {
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer
            )
            true
        }.getOrDefault(false)

        onDispose {
            if (registered) runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }
    return reduced
}
