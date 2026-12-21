/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * 统计口径（纯函数，无 IO）。
 *
 * 【为什么单独抽出来】三个地方要用同一套数字：聊天的工具调用、统计页、以后的分析报告。
 * 如果各写一份 SQL，迟早出现"聊天里说这周花 300、统计页说 280"这种自相矛盾。
 */
data class StatSummary(
    val days: Int,
    val currentStreak: Int,
    val avgMood: Double?,
    val avgSleep: Double?,
    val weekExpense: Double,
    val monthExpense: Double,
    val totalExpense: Double,
    val topExpenseDays: List<Pair<String, Double>>,
    val rangeFrom: String,
    val rangeTo: String
)

object Stats {

    fun summarize(records: List<DailyRecordEntity>, today: LocalDate = LocalDate.now()): StatSummary {
        if (records.isEmpty()) {
            return StatSummary(0, 0, null, null, 0.0, 0.0, 0.0, emptyList(), "", "")
        }
        val sorted = records.sortedBy { it.date }
        val moods = sorted.mapNotNull { it.mood }
        val sleeps = sorted.mapNotNull { it.sleepHours }

        val weekStart = today.minusDays(6)
        val monthStart = today.withDayOfMonth(1)

        fun sumExpense(from: LocalDate?, to: LocalDate?): Double =
            sorted.filter { r ->
                val d = runCatching { LocalDate.parse(r.date) }.getOrNull() ?: return@filter false
                (from == null || !d.isBefore(from)) && (to == null || !d.isAfter(to))
            }.sumOf { it.expense ?: 0.0 }

        val topDays = sorted
            .filter { (it.expense ?: 0.0) > 0 }
            .sortedByDescending { it.expense }
            .take(3)
            .map { it.date to (it.expense ?: 0.0) }

        return StatSummary(
            days = sorted.size,
            currentStreak = streak(sorted.map { it.date }, today),
            avgMood = moods.takeIf { it.isNotEmpty() }?.average()?.round1(),
            avgSleep = sleeps.takeIf { it.isNotEmpty() }?.average()?.round1(),
            weekExpense = sumExpense(weekStart, today).round2(),
            monthExpense = sumExpense(monthStart, today).round2(),
            totalExpense = sumExpense(null, null).round2(),
            topExpenseDays = topDays,
            rangeFrom = sorted.first().date,
            rangeTo = sorted.last().date
        )
    }

    /**
     * 连续天数：从今天（或昨天）往前数，断一天就停。
     *
     * 「昨天算不算」是刻意的：今天还没填时，昨天填过仍算在连续里，
     * 否则每天零点一过，用户的连续记录就"归零"了 —— 那是在惩罚还没写的人。
     */
    fun streak(dates: List<String>, today: LocalDate): Int {
        val set = dates.toHashSet()
        var cursor = today
        if (!set.contains(cursor.toString())) {
            cursor = cursor.minusDays(1)
            if (!set.contains(cursor.toString())) return 0
        }
        var n = 0
        while (set.contains(cursor.toString())) {
            n++
            cursor = cursor.minusDays(1)
        }
        return n
    }

    private fun Double.round1() = (this * 10).roundToInt() / 10.0
    private fun Double.round2() = (this * 100).roundToInt() / 100.0
}
