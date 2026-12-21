/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import java.time.LocalDate

/**
 * 开屏引言（从旧版 v2.4.3 搬过来）。
 *
 * 规则照旧：中英成对、按日期稳定选一句（同一天进来看到的是同一句，
 * 不会每次开屏都换 —— 换来换去会显得轻浮）。
 */
object OpeningQuote {

    data class Quote(val zh: String, val en: String)

    val all: List<Quote> = listOf(
        Quote("记录不是为了回顾，是为了知道自己走过。", "We write things down to know we were here."),
        Quote("今天不必很好，只要是真的。", "Today does not have to be good. It has to be true."),
        Quote("把日子过成数据，再把数据读成日子。", "Turn days into data, then read the data back as days."),
        Quote("你不必解释自己，写下来就够了。", "You don't have to explain yourself. Writing it down is enough."),
        Quote("慢慢来，比较快。", "Slow is smooth, smooth is fast."),
        Quote("情绪是天气，不是气候。", "Moods are weather, not climate."),
        Quote("记下来的一天才算数。", "A day only counts once it's written."),
        Quote("先做完，再做好。", "Finish it first, then make it good."),
        Quote("今天少吃一点苦，明天少欠一点债。", "A little less suffering today, a little less debt tomorrow."),
        Quote("你不需要每天都赢，只需要不消失。", "You don't need to win every day. Just don't disappear."),
        Quote("时间会把细节磨平，所以现在写。", "Time sands down details. Write now."),
        Quote("所有值得的东西都是慢慢长出来的。", "Everything worth having grows slowly.")
    )

    /** 按日期稳定选一句（同一天恒定） */
    fun of(date: LocalDate = LocalDate.now()): Quote {
        val idx = (date.toEpochDay().mod(all.size.toLong())).toInt()
        return all[idx.coerceIn(0, all.lastIndex)]
    }
}
