/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * 流式输出节拍器（照 dsh-Go 的 `StreamPacer` 移植）。
 *
 * 【为什么需要它】模型的输出是一团一团来的：有时一个字，有时一次两百字。
 * 直接把收到的内容全推给界面，观感就是"卡一下 → 猛跳一大段 → 再卡一下"。
 *
 * 它做的是：**估计模型的到达速率，让显示以平滑的速度追上去**。
 *  - 落后不超过 [MAX_LAG] 秒：追得太慢会显得慢半拍，所以 backlog 越大速度越快；
 *  - 不低于 [MIN_RATE]：模型自己卡住时，最后几个字也不至于爬；
 *  - 速率估计用指数平滑（时间常数 [RATE_SECONDS]），避免被一次大块输出带飞。
 *
 * 结果是：不管模型吐得多不均匀，屏幕上的字是匀速滑出来的。
 */
class StreamPacer(shown: Int = 0) {

    var shown: Double = shown.toDouble()
        private set

    /** 已经到达的字符数（模型给的总量） */
    private var arrived: Int = shown

    /** 平滑后的到达速率（字符/秒） */
    private var rate: Double = MIN_RATE * 2

    /** 距离上次"有新字符到达"过了多久 */
    private var sinceArrival: Double = 0.0

    /**
     * 推进 [seconds] 秒，向 [target] 个字符靠近。
     *
     * 调用方按帧（~16ms）调用它，但**只在自己决定要刷新界面时**把 [shown] 取整去渲染。
     * 帧率高而刷新率低，是"平滑但不贵"的关键。
     */
    fun advance(seconds: Double, target: Int) {
        if (seconds <= 0.0) return
        sinceArrival += seconds

        if (target > arrived) {
            // 有新的字到了：估一下这段的速率，用指数平滑并进当前估计
            val observed = (target - arrived) / sinceArrival
            val blend = 1 - exp(-sinceArrival / RATE_SECONDS)
            rate += (observed - rate) * blend
            arrived = target
            sinceArrival = 0.0
        } else if (target < arrived) {
            // 文本被替换（例如重试）：跟着退回去
            arrived = target
        }

        val backlog = target - shown
        if (backlog <= 0.0) {
            shown = min(shown, target.toDouble())
            return
        }
        // 三个速度取最大：估计速率、保底速率、追上积压所需速率
        val speed = max(max(rate, MIN_RATE), backlog / MAX_LAG)
        shown = min(shown + speed * seconds, target.toDouble())
    }

    /** 文本被整体替换时重置 */
    fun reset(to: Int) {
        shown = to.toDouble()
        arrived = to
        sinceArrival = 0.0
    }

    companion object {
        /** 显示最多落后到达多少秒 */
        const val MAX_LAG = 0.35

        /** 只要有字在等，速度不低于这么多字符/秒 */
        const val MIN_RATE = 24.0

        /** 速率估计的平滑时间常数（秒） */
        const val RATE_SECONDS = 0.8
    }
}
