/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * 统计口径单测。
 *
 * 这几条是"说错话"的高发点：连续天数在零点前后会归零、均值把 null 当 0、
 * 支出按 7 天窗口算成 8 天。锁死它们，聊天里报的数字才不会和统计页打架。
 */
class StatsTest {

    private val today = LocalDate.of(2026, 12, 6)

    private fun rec(
        date: String,
        mood: Int? = null,
        sleep: Double? = null,
        expense: Double? = null
    ) = DailyRecordEntity(date = date, mood = mood, sleepHours = sleep, expense = expense)

    @Test
    fun `连续天数含今天`() {
        val dates = listOf("2026-12-04", "2026-12-05", "2026-12-06")
        assertEquals(3, Stats.streak(dates, today))
    }

    @Test
    fun `今天还没填但昨天填了仍算连续`() {
        val dates = listOf("2026-12-03", "2026-12-04", "2026-12-05")
        assertEquals(3, Stats.streak(dates, today))
    }

    @Test
    fun `断两天归零`() {
        val dates = listOf("2026-12-01", "2026-12-02")
        assertEquals(0, Stats.streak(dates, today))
    }

    @Test
    fun `均值忽略缺失字段而不是当零`() {
        val rows = listOf(
            rec("2026-12-05", mood = 8, sleep = 7.0),
            rec("2026-12-06", mood = 4, sleep = null)
        )
        val s = Stats.summarize(rows, today)
        assertEquals(6.0, s.avgMood!!, 0.001)
        assertEquals(7.0, s.avgSleep!!, 0.001)
    }

    @Test
    fun `周支出只算最近七天`() {
        val rows = listOf(
            rec("2026-11-29", expense = 100.0),
            rec("2026-11-30", expense = 50.0),
            rec("2026-12-05", expense = 20.0),
            rec("2026-12-06", expense = 30.0)
        )
        val s = Stats.summarize(rows, today)
        // 窗口是「今天往前 6 天」= 11-30 ~ 12-06，所以 11-30 的 50 元也算在内
        assertEquals(100.0, s.weekExpense, 0.001)
        assertEquals(200.0, s.totalExpense, 0.001)
    }

    @Test
    fun `本月支出从 1 号起算`() {
        val rows = listOf(
            rec("2026-11-30", expense = 88.0),
            rec("2026-12-01", expense = 12.0)
        )
        assertEquals(12.0, Stats.summarize(rows, today).monthExpense, 0.001)
    }

    @Test
    fun `空表返回零值且均值为 null`() {
        val s = Stats.summarize(emptyList(), today)
        assertEquals(0, s.days)
        assertEquals(0, s.currentStreak)
        assertNull(s.avgMood)
        assertEquals(0.0, s.totalExpense, 0.001)
    }

    @Test
    fun `支出最高的三天按金额降序`() {
        val rows = listOf(
            rec("2026-12-01", expense = 10.0),
            rec("2026-12-02", expense = 90.0),
            rec("2026-12-03", expense = 50.0)
        )
        val top = Stats.summarize(rows, today).topExpenseDays
        assertEquals(listOf("2026-12-02", "2026-12-03", "2026-12-01"), top.map { it.first })
    }
}
