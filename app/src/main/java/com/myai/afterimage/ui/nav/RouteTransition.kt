/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.nav

import com.myai.afterimage.ui.theme.LiyanMotion

/**
 * 页面转场与主题过渡的参数（**唯一事实来源**）。
 *
 * 【为什么把参数从 MainActivity 里搬出来】
 * 审计 E1/E2 指出的两件事（全屏洗色遮罩、双滑+双淡的复合转场）都是"参数长在代码里"的后果：
 * 没有人能回答"这次改动把 300ms 改成了多少"，也没有任何测试能断言它。
 * 搬到这里之后：
 *  - 参数是纯数据，[RouteTransitionTest] 可以直接断言"减动效时全为 0"；
 *  - `MainActivity` 只负责把参数交给 `AnimatedContent`，不再自己拍数字。
 *
 * 【转场为什么改成"落墨"】
 * 原来：新页 `slideIn(1/5 屏) + fadeIn`，旧页 `slideOut(1/5 屏) + fadeOut` ——
 * 两页一起平移又一起变淡，方向感被淡出抵消，观感是"两页一起糊过去"（02 §2.1 要求方向一致）。
 * 现在：**新页从侧向上方"落"下来**（位移只有 1/12 屏 + 0.985 缩放 + 淡入），
 * 旧页**原地淡出**（不位移）。方向由新页给出，旧页只负责让位 —— 这正是纸页翻过去的关系。
 *
 * 【为什么位移要缩到 1/12】
 * 1/5 屏（约 82dp）在手机上是一次明显的横移，会让人以为"进入了一个平行世界"；
 * 1/12 屏（约 34dp）只够建立"从哪边来"，不打断阅读连贯性（02 §3.3 距离感知）。
 */
object RouteTransition {

    /** 前进方向：新页起始横向偏移占屏宽的比例 */
    const val FORWARD_FRACTION: Float = 1f / 12f

    /** 进入时的初始缩放（>0.98 才不会看出"变小"，但足以产生"落下"的错觉） */
    const val ENTER_SCALE: Float = 0.985f

    /** 主题过渡时长（ms）。原来是 560ms + 全屏不透明遮罩 + 1s 安全阀，现在是一层 220ms 的交叉淡 */
    private const val THEME_FADE_MS = 220

    /** 新页位移（px）：减动效时必须是 0，否则"关了动画还在动" */
    fun offsetPx(motion: LiyanMotion, widthPx: Int, strength: Float = 1f): Int =
        if (motion.reduceMotion) 0 else
            (widthPx * FORWARD_FRACTION * strength.coerceIn(0f, 1f)).toInt()

    /** 新页起始缩放：减动效时 1f（不缩放） */
    fun enterScale(motion: LiyanMotion, depth: Float = 1f): Float =
        if (motion.reduceMotion) 1f else
            1f - (1f - ENTER_SCALE) * depth.coerceIn(0f, 1f)

    /** 进入时长 */
    fun enterMs(motion: LiyanMotion): Int = motion.spatial

    /** 旧页淡出时长（比进入短：让位要快，落位要稳） */
    fun exitMs(motion: LiyanMotion): Int = motion.standard

    /** 主题交叉淡时长 */
    fun themeFadeMs(motion: LiyanMotion): Int = if (motion.reduceMotion) 0 else THEME_FADE_MS
}
