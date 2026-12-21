/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import com.myai.afterimage.ui.theme.Easings
import com.myai.afterimage.ui.theme.LiyanMotion
import com.myai.afterimage.ui.theme.LocalMotion

/**
 * 展开的**语义档位**（02 §2.2 / §1.3：不同性质的信息不能共用一条时序）。
 *
 * 之前一个 [Reveal] 同时服务五件事：错误条、撤销条、工具卡、思考全文、模型卡展开。
 * 结果是"需要你注意"的错误条和"工具输出"用完全一样的软展开 —— 主次不分。
 * 现在分两档：
 *  - [Inline]：内容自己长出来（工具输出、思考全文、模型卡）。30% 后再淡入，先让空间。
 *  - [Attention]：需要被看见的一句话（错误、可撤销提示）。**当帧就开始淡入**、总时长更短、
 *    收起也更快 —— 它不该"铺开"，只该"按一下你的视线"。
 */
enum class RevealNature { Inline, Attention }

/**
 * 展开 / 收起（照 dsh-Go 的 `expand_reveal.dart`）。
 *
 * 【它和直接写 AnimatedVisibility 的区别】不只是"淡入 + 长高"，而是**排了先后**：
 *
 * ```
 * 展开：  0%────────30%────────100%
 *         高度开始长   ↘ 内容才开始淡入（先让出空间，避免文字在挤压中变形）
 * 收起：  0%────70%────100%
 *         内容已淡完   ↘ 高度才开始收（先藏内容，避免露出半截字再缩）
 * ```
 *
 * dsh-Go 的原话是"收起的整个过程里内容一直在，高度平滑收回去，
 * 而不是内容啪地消失后留一块空白再缩"。这里用 enter/exit 的 delay 复刻同一时序。
 *
 * 【为什么要统一】之前每个地方各写一套 AnimatedVisibility，时长和曲线都不一样
 * （有的 140ms 有的 220ms，有的同时淡入有的不分先后），看起来就是"哪里都不太对"。
 * 所有可展开的块都走这里。
 *
 * 【5.0.7 · 接减动效】（02 §4.4）
 * 以前这里把 220ms 之类的时长直接写死在四段 spec 里，"系统关闭动画"对它完全无效。
 * 现在按 [LocalMotion] 取 spec：`reduceMotion` 为真时返回 [snap] —— 内容当帧就位，
 * 不播动画、不排编排延迟；核心功能（内容能不能看到）与动画是否播放彻底解耦。
 *
 * 【6.0 · 两档语义】见 [RevealNature]；默认 [RevealNature.Inline]，错误/撤销请显式传 Attention。
 *
 * @param durationMs 传 ≤0 表示"用动效令牌的 expand 档"（默认，避免页面自己拍数字）
 */
@Composable
fun Reveal(
    open: Boolean,
    modifier: Modifier = Modifier,
    durationMs: Int = -1,
    /** 从哪边张开：列表里的块用 Top；贴着输入栏、要"向上长"的用 Bottom */
    expandFrom: Alignment.Vertical = Alignment.Top,
    nature: RevealNature = RevealNature.Inline,
    content: @Composable () -> Unit
) {
    val motion = LocalMotion.current
    // 默认档位从"已弃用的 Motion.NORMAL 常量"改成动效令牌：页面不再需要知道具体毫秒数
    val base = if (durationMs > 0) durationMs else motion.expand
    val total = when (nature) {
        RevealNature.Inline -> base
        // Attention 更短：它要"打断一下"，不是"铺开给你看"
        RevealNature.Attention -> if (motion.reduceMotion) 0 else (base * 0.72f).toInt()
    }

    // 编排延迟只在正常动效下才有意义；减动效时 revealSpec 直接给 snap()，
    // 这里顺手把延迟归零，避免"等 66ms 再瞬间出现"这种半减动效。
    // Attention 档的淡入**不延迟**：先让人看到那句话，再谈展开。
    val fadeDelay = when {
        motion.reduceMotion -> 0
        nature == RevealNature.Attention -> 0
        else -> (total * 0.3f).toInt()
    }
    val shrinkDelay = if (motion.reduceMotion) 0 else (total * 0.3f).toInt()

    AnimatedVisibility(
        visible = open,
        enter = fadeIn(
            animationSpec = revealSpec<Float>(motion, total, fadeDelay, LinearEasing)
        ) + expandVertically(
            animationSpec = revealSpec<IntSize>(motion, total, easing = Easings.standard),
            expandFrom = expandFrom
        ),
        exit = fadeOut(
            // 收起时前 70% 就淡完
            animationSpec = revealSpec<Float>(motion, (total * 0.7f).toInt(), easing = LinearEasing)
        ) + shrinkVertically(
            animationSpec = revealSpec<IntSize>(motion, total, shrinkDelay, Easings.standard),
            shrinkTowards = expandFrom
        ),
        modifier = modifier
    ) {
        content()
    }
}

/**
 * [Reveal] 用的 animationSpec：把"减动效"与"编排延迟"两件事收在一处。
 *
 * 为什么不直接写 `motion.tween(...)`：`LiyanMotion.tween` 没有 `delayMillis` 参数，
 * 而 [Reveal] 的时序（先让出空间再淡入 / 先淡完再收高度）靠的正是 enter/exit 的 delay。
 * 所以这里在保留 delay 的前提下自己判减动效：
 *  - `motion.reduceMotion` 为真 → [snap]：直接显示 / 直接收起，不播动画（02 §4.4）；
 *  - 没有 delay → 直接交给 [LiyanMotion.tween]（时长曲线与全站同一套令牌）；
 *  - 有 delay → 额外的只有 delay，时长曲线仍与 `motion.tween` 一致。
 *
 * 【必须写全限定名】`androidx.compose.animation.core.tween`：`LiyanMotion` 有同名成员函数，
 * 简写在这里会解析到成员、造成无限递归（同 Motion.kt 里那条注释踩过的坑）。
 */
private fun <T> revealSpec(
    motion: LiyanMotion,
    durationMillis: Int,
    delayMillis: Int = 0,
    easing: Easing = Easings.standard
): FiniteAnimationSpec<T> = when {
    motion.reduceMotion -> snap<T>()
    delayMillis == 0 -> motion.tween<T>(durationMillis, easing)
    else -> androidx.compose.animation.core.tween<T>(
        durationMillis = durationMillis,
        delayMillis = delayMillis,
        easing = easing
    )
}
