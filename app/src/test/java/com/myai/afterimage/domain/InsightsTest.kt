/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 洞察卡的规则测试。
 *
 * 这些文案会直接影响用户对自己这一周的感受，写错数字比不写更糟：
 * 说"比上周省了 200"结果其实是多花 200，那就是在骗人。
 */
class InsightsTest {

    private val today = LocalDate.of(2026, 12, 6)

    private fun rec(
        daysAgo: Int,
        mood: Int? = null,
        sleep: Double? = null,
        expense: Double? = null,
        phone: Double? = null,
        delay: String? = null,
        note: String? = null
    ): DailyRecordEntity = DailyRecordEntity(
        date = today.minusDays(daysAgo.toLong()).toString(),
        mood = mood,
        sleepHours = sleep,
        expense = expense,
        phoneHours = phone,
        delay = delay,
        note = note
    )

    @Test
    fun `没有记录时不生成任何卡`() {
        assertTrue(Insights.weekly(emptyList(), today).isEmpty())
    }

    @Test
    fun `支出变多说多花，变少说省了`() {
        // 上周 100，本周 160
        val rows = listOf(rec(8, expense = 100.0), rec(1, expense = 160.0))
        val card = Insights.weekly(rows, today).first { it.key == "expense" }
        assertEquals(InsightTone.WARN, card.tone)
        assertTrue("应说多花：${card.body}", card.body.contains("多") && card.body.contains("60"))

        // 本周比上周少
        val rows2 = listOf(rec(8, expense = 200.0), rec(2, expense = 60.0))
        val card2 = Insights.weekly(rows2, today).first { it.key == "expense" }
        assertEquals(InsightTone.GOOD, card2.tone)
        assertTrue("应说省了：${card2.body}", card2.body.contains("省"))
    }

    @Test
    fun `睡眠不足会提醒`() {
        val rows = (0..3).map { rec(it, sleep = 5.5) }
        val card = Insights.weekly(rows, today).first { it.key == "sleep" }
        assertEquals(InsightTone.WARN, card.tone)
        assertTrue(card.body.contains("太少"))
    }

    @Test
    fun `心情低会标成警告`() {
        val rows = (0..2).map { rec(it, mood = 3) }
        val card = Insights.weekly(rows, today).first { it.key == "mood" }
        assertEquals(InsightTone.WARN, card.tone)
    }

    @Test
    fun `连续天数从今天往回数`() {
        val dates = setOf(
            today.toString(),
            today.minusDays(1).toString(),
            today.minusDays(2).toString()
        )
        assertEquals(3, Insights.streakOf(dates, today))
        // 今天没记，从昨天算
        assertEquals(2, Insights.streakOf(dates - today.toString(), today))
        // 断在两天前
        assertEquals(0, Insights.streakOf(setOf(today.minusDays(3).toString()), today))
    }

    @Test
    fun `没有数据的维度不出卡`() {
        val rows = listOf(rec(0, mood = 8))
        val keys = Insights.weekly(rows, today).map { it.key }
        assertTrue(keys.contains("mood"))
        assertTrue("没有支出数据就不该有支出卡", !keys.contains("expense"))
        assertTrue("没有睡眠数据就不该有睡眠卡", !keys.contains("sleep"))
    }

    @Test
    fun `最花钱的一天带上说明`() {
        val rows = listOf(
            rec(1, expense = 30.0).copy(expenseDetail = "咖啡"),
            rec(2, expense = 120.0).copy(expenseDetail = "买书")
        )
        val card = Insights.weekly(rows, today).first { it.key == "top" }
        assertTrue("应是买书那天：${card.body}", card.body.contains("买书"))
    }
}
