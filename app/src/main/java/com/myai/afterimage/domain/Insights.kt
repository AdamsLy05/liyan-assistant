/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 洞察卡：把"这周过得怎么样"翻译成人话。
 *
 * 【为什么是纯函数】旧版的洞察是一大坨揉在页面里的判断（1029 行），
 * 改一句话就得重新装机看。这里把"算什么"和"怎么画"分开：
 * 本文件只产出 [Insight]（标题 + 一句话 + 倾向），界面负责排版。
 * 这样规则能单测，也不会因为换皮肤而改变结论。
 *
 * 【为什么不编造】每条结论都必须由**有数据的字段**支撑；某个维度这周没数据，
 * 就不生成那张卡，而不是给一句"多记录一点吧"来凑数。
 */
enum class InsightTone { GOOD, WARN, PLAIN }

data class Insight(
    val key: String,
    val title: String,
    val body: String,
    val tone: InsightTone
)

object Insights {

    fun weekly(rows: List<DailyRecordEntity>, today: LocalDate = LocalDate.now()): List<Insight> {
        if (rows.isEmpty()) return emptyList()
        val byDate = rows.associateBy { it.date }

        val thisStart = today.minusDays(6)
        val lastStart = today.minusDays(13)
        val lastEnd = today.minusDays(7)

        val thisWeek = (0..6).mapNotNull { byDate[today.minusDays(it.toLong()).toString()] }
        val lastWeek = rows.filter {
            val d = runCatching { LocalDate.parse(it.date) }.getOrNull() ?: return@filter false
            !d.isBefore(lastStart) && !d.isAfter(lastEnd)
        }

        val out = mutableListOf<Insight>()

        // 1. 记录率
        out += Insight(
            key = "days",
            title = "这 7 天记了 ${thisWeek.size} 天",
            body = when {
                thisWeek.size >= 6 -> "几乎每天都在，这一年会很有东西可翻。"
                thisWeek.size >= 3 -> "断了两天，接着记就好。"
                thisWeek.isEmpty() -> "这一周还是空的。"
                else -> "记得有点稀，哪怕一句话也算。"
            },
            tone = if (thisWeek.size >= 5) InsightTone.GOOD else InsightTone.PLAIN
        )

        // 2. 支出对比
        val thisExpense = thisWeek.mapNotNull { it.expense }.sum()
        val lastExpense = lastWeek.mapNotNull { it.expense }.sum()
        if (thisWeek.any { it.expense != null }) {
            val delta = thisExpense - lastExpense
            val ratio = if (lastExpense > 0) (delta / lastExpense * 100).roundToInt() else null
            out += Insight(
                key = "expense",
                title = "本周花了 ${fmt(thisExpense)} 元",
                body = when {
                    lastExpense <= 0.0 -> "上周没有支出数据，先从这周开始比。"
                    abs(delta) < 1.0 -> "和上周几乎持平。"
                    delta > 0 -> "比上周多 ${fmt(delta)} 元" + (ratio?.let { "（+$it%）" } ?: "") + "。"
                    else -> "比上周省了 ${fmt(-delta)} 元" + (ratio?.let { "（$it%）" } ?: "") + "。"
                },
                tone = when {
                    lastExpense <= 0.0 -> InsightTone.PLAIN
                    delta > 0 -> InsightTone.WARN
                    else -> InsightTone.GOOD
                }
            )
        }

        // 3. 睡眠
        val thisSleep = thisWeek.mapNotNull { it.sleepHours }
        val lastSleep = lastWeek.mapNotNull { it.sleepHours }
        if (thisSleep.isNotEmpty()) {
            val avg = thisSleep.average()
            val lastAvg = lastSleep.takeIf { it.isNotEmpty() }?.average()
            val delta = lastAvg?.let { avg - it }
            out += Insight(
                key = "sleep",
                title = "平均睡 ${oneDecimal(avg)} 小时",
                body = when {
                    delta == null -> "上周没有睡眠数据。"
                    abs(delta) < 0.2 -> "和上周差不多。"
                    delta > 0 -> "比上周多睡 ${oneDecimal(delta)} 小时。"
                    else -> "比上周少睡 ${oneDecimal(-delta)} 小时。"
                } + when {
                    avg < 6.5 -> " 睡得太少了，别的都先放放。"
                    avg >= 7.5 -> " 这个时长是够的。"
                    else -> ""
                },
                tone = if (avg < 6.5) InsightTone.WARN else InsightTone.GOOD
            )
        }

        // 4. 心情
        val thisMood = thisWeek.mapNotNull { it.mood }
        if (thisMood.isNotEmpty()) {
            val avg = thisMood.average()
            val peak = thisWeek.maxByOrNull { it.mood ?: 0 }
            out += Insight(
                key = "mood",
                title = "心情平均 ${oneDecimal(avg)} / 10",
                body = buildString {
                    append(
                        when {
                            avg >= 7.5 -> "这周状态不错。"
                            avg >= 5.0 -> "起落不大，算稳。"
                            else -> "偏低了，找一天好好睡一觉。"
                        }
                    )
                    peak?.let { p ->
                        if ((p.mood ?: 0) >= 7) {
                            append(" 最高是 ")
                            append(monthDay(p.date))
                            append("（${p.mood}）。")
                        }
                    }
                },
                tone = when {
                    avg >= 7.5 -> InsightTone.GOOD
                    avg < 5.0 -> InsightTone.WARN
                    else -> InsightTone.PLAIN
                }
            )
        }

        // 5. 连续记录
        val streak = streakOf(byDate.keys, today)
        if (streak >= 2) {
            out += Insight(
                key = "streak",
                title = "连续记了 $streak 天",
                body = if (streak >= 7) "一周没断，这件事已经变成习惯了。" else "别在这一天断掉。",
                tone = InsightTone.GOOD
            )
        }

        // 6. 最花钱的一天
        val topDay = thisWeek.filter { it.expense != null }.maxByOrNull { it.expense ?: 0.0 }
        if (topDay != null && (topDay.expense ?: 0.0) > 0) {
            out += Insight(
                key = "top",
                title = "${monthDay(topDay.date)} 花得最多",
                body = "${fmt(topDay.expense ?: 0.0)} 元" +
                    (topDay.expenseDetail?.takeIf { it.isNotBlank() }?.let { "，$it" } ?: ""),
                tone = InsightTone.PLAIN
            )
        }

        // 7. 手机时长（有数据才算）
        val phone = thisWeek.mapNotNull { it.phoneHours }
        if (phone.isNotEmpty()) {
            val avg = phone.average()
            out += Insight(
                key = "phone",
                title = "每天看手机 ${oneDecimal(avg)} 小时",
                body = when {
                    avg >= 8 -> "有点多了，试着把睡前一小时留出来。"
                    avg <= 4 -> "很克制。"
                    else -> "正常范围。"
                },
                tone = if (avg >= 8) InsightTone.WARN else InsightTone.PLAIN
            )
        }

        // 8. 拖延（有记录才算）
        val delays = thisWeek.count { !it.delay.isNullOrBlank() }
        if (delays >= 3) {
            out += Insight(
                key = "delay",
                title = "有 $delays 天写了「在拖」",
                body = "拖的不是懒，通常是事情没说清楚 —— 挑一件拆成两步试试。",
                tone = InsightTone.PLAIN
            )
        }

        return out
    }

    /** 从今天往回数，连续有记录的天数（今天没记就从昨天算起） */
    fun streakOf(dates: Set<String>, today: LocalDate): Int {
        var cursor = today
        if (today.toString() !in dates) {
            cursor = today.minusDays(1)
            if (cursor.toString() !in dates) return 0
        }
        var n = 0
        while (cursor.toString() in dates) {
            n++
            cursor = cursor.minusDays(1)
        }
        return n
    }

    /** 两条记录相隔几天（界面显示"3 天前"用） */
    fun daysBetween(from: String, to: LocalDate): Long? =
        runCatching { ChronoUnit.DAYS.between(LocalDate.parse(from), to) }.getOrNull()

    private fun fmt(v: Double): String =
        if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

    private fun oneDecimal(v: Double): String = String.format(java.util.Locale.US, "%.1f", v)

    private fun monthDay(date: String): String =
        runCatching { LocalDate.parse(date) }.getOrNull()
            ?.let { "${it.monthValue} 月 ${it.dayOfMonth} 日" } ?: date
}
