/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 动效令牌（Motion Tokens）与"减少动态效果"支持。
 *
 * 规范依据：02《Motion Design》§3（节奏与缓动）、§4.2（参数集中管理）、§4.4（尊重减动效）、
 *          §5（Motion Tokens 语义命名）、§九（禁止统一模板动画 / 统一弹簧 / 忽略减动效）。
 *
 * 改造要点（相对 4.4.0）：
 *  1. 从"只有 4 个时长常量"升级为**按用途命名**的令牌：feedback / standard / spatial / emphasized / ambient；
 *  2. 补上**弹簧令牌**（gesture release 用 spring，而不是全用 cubic-bezier）；
 *  3. 补上 **stagger 编排令牌**（延迟只用于建立层级，且可被减动效关掉）；
 *  4. 全部动画经 [LiyanMotion] 取 spec —— 减动效开启（系统动画时长缩放 = 0）时统一退化为 [snap]，
 *     业务功能不依赖动画是否播放（02 §1.2 / §4.4）。
 *
 * 兼容：旧代码里的 `Motion.FAST` 等常量与 `Motion.Standard` 等曲线保留（标记 @Deprecated），
 * 逐处迁移到 `LocalMotion.current.xxx`，避免一次性改几十个调用点带来回归风险。
 */

/** 缓动令牌（用途命名） */
object Easings {
    /** 标准状态切换：进出都自然 */
    val standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** 进入画面：减速停稳 */
    val enter: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

    /** 离开画面：加速让位 */
    val exit: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    /** 强调（少量、重要的一次性动作） */
    val emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1.1f)
}

/**
 * 动效令牌实例。
 *
 * 通过 [LocalMotion] 取得，而不是直接读常量：这样"减动效"能影响所有动画，且便于将来做全局节奏微调。
 */
@Immutable
class LiyanMotion(
    /** 系统要求减少动态效果 */
    val reduceMotion: Boolean,
    /** 用户选择的总动效倍率 */
    val userScale: Float = 1f,
    /** 用户选择的节奏倍率，>1 更快 */
    val userSpeed: Float = 1f,
) {
    private fun duration(base: Int): Int =
        if (reduceMotion) 0 else (base * userScale / userSpeed).toInt().coerceIn(45, 900)

    // ---- 时长（毫秒）。定义区间依据 02 §3.1 的初始参考区间 ----

    /** 按压、选中等即时反馈：80–160ms */
    val feedback: Int = duration(120)

    /** 小型状态变化：120–220ms */
    val standard: Int = duration(190)

    /** 内容展开/收起：180–320ms */
    val expand: Int = duration(260)

    /** 页面级转场：220–400ms */
    val spatial: Int = duration(300)

    /** 大型面板/复杂形态变化：280–500ms */
    val emphasized: Int = duration(420)

    /** 环境动画周期（呼吸/波形）：按场景，低干扰 */
    val ambient: Int = if (reduceMotion) 0 else (2600 / userSpeed).toInt().coerceIn(900, 5200)

    // ---- 编排 ----

    /** 错峰延迟：只用于建立层级，且上限受控 */
    fun stagger(index: Int, step: Int = 42, max: Int = 180): Int =
        if (reduceMotion) 0 else ((index * step) / userSpeed).toInt().coerceAtMost(max)

    // ---- 常用 spec 工厂 ----

    /**
     * 平移动画（float / Dp / Offset 都走这个）。
     *
     * 【必须写全限定名】`LiyanMotion` 自己就有个 `tween`，直接写 `tween(...)` 会解析到**本成员**
     * 而不是 Compose 的顶层函数 —— 那就是无限递归，首帧组合直接 StackOverflowError。
     * 5.0.0 装机闪退就是这一行（栈：Motion.kt:93）。别再改回简写。
     */
    fun <T> tween(durationMillis: Int, easing: Easing = Easings.standard): FiniteAnimationSpec<T> =
        if (reduceMotion) snap()
        else androidx.compose.animation.core.tween(durationMillis = durationMillis, easing = easing)

    /** 进入 */
    fun <T> enterTween(durationMillis: Int = standard): FiniteAnimationSpec<T> =
        tween(durationMillis, Easings.enter)

    /** 离开 */
    fun <T> exitTween(durationMillis: Int = feedback): FiniteAnimationSpec<T> =
        tween(durationMillis, Easings.exit)

    /**
     * 手势释放 / 停靠用的弹簧。
     *
     * 02 §3.2：弹簧参数不能当全局万能值，这里给三档语义：
     *  - [Settle]：落位，几乎不过冲（拖拽结束、面板吸附）
     *  - [Snappy]：快速响应、轻微过冲（缩放回弹、开关）
     *  - [Bouncy]：明显回弹（仅用于低频、强调性动作）
     */
    fun <T> spring(token: SpringToken = SpringToken.Settle): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else token.spec()

    /** 距离感知：位移越大时长略长，避免"大位移闪烁"（02 §3.3） */
    fun distanceScaled(baseMillis: Int, from: Dp, fullScaleAt: Dp = 320.dp): Int {
        if (reduceMotion) return 0
        val ratio = (from.value / fullScaleAt.value).coerceIn(0f, 1f)
        return (baseMillis * (0.7f + 0.5f * ratio)).toInt()
    }
}

/** 弹簧语义令牌 */
enum class SpringToken(
    val damping: Float,
    val stiffness: Float,
) {
    /** 停稳：几乎不过冲 */
    Settle(0.92f, Spring.StiffnessMediumLow),

    /** 灵敏：轻微过冲 */
    Snappy(0.72f, Spring.StiffnessMedium),

    /** 回弹：明显过冲，仅低频强调 */
    Bouncy(0.55f, Spring.StiffnessLow);

    fun <T> spec(): SpringSpec<T> = androidx.compose.animation.core.spring(dampingRatio = damping, stiffness = stiffness)
}

/** 默认（不随主题变化）的动效令牌，供预览、测试和组合之外使用 */
val DefaultMotion = LiyanMotion(reduceMotion = false)

/** 减动效令牌，测试与降级使用 */
val ReducedMotion = LiyanMotion(reduceMotion = true)

val LocalMotion = staticCompositionLocalOf { DefaultMotion }

/** 便捷读取：`val motion = LocalMotion.current` */
@Composable
fun motion(): LiyanMotion = LocalMotion.current

/**
 * 兼容层：旧代码直接引用的常量与曲线。
 *
 * 新代码请用 `LocalMotion.current`；这些值保留是为了让 4.4.0 的几十处调用点不必一次性改动。
 */
@Deprecated("改用 LocalMotion.current（按用途命名的令牌，且自动支持减动效）", ReplaceWith("LocalMotion.current"))
object Motion {
    const val FAST = 140
    const val SNAP = 180
    const val NORMAL = 220
    const val SLOW = 320
    const val ENTER = 380
    const val STAGGER_STEP = 45
    const val STAGGER_MAX = 220
    const val BREATHE = 2600

    val Standard: Easing = Easings.standard
    val Decelerate: Easing = Easings.enter
    val Accelerate: Easing = Easings.exit
}
