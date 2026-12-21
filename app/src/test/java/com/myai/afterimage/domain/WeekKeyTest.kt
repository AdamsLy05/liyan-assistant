/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 周键测试。
 *
 * 【为什么这些用例值钱】周键是"快照归到哪一周"的唯一依据，且 `insight_snapshot` 的
 * 排序（recent）与清理（deleteBefore）都靠**字符串比较**。键算错一位，
 * 用户的第 9 周会被排到第 10 周后面，历史页从此乱序 —— 这类错不会崩，只会悄悄错。
 *
 * 这些期望值不是从实现里抄的，是按 ISO-8601 的定义（周一为一周之始、第 1 周含 1 月 4 日）
 * 手算并交叉核对过的日历事实。
 */
class WeekKeyTest {

    // ------------------------------------------------------------- 基本形状

    @Test
    fun `ISO 周的键是 四位年-大写W-两位周`() {
        // 任务里给的那个例子就是 2026 年第 49 周
        assertEquals("2026-W49", WeekKey.of(LocalDate.of(2026, 11, 30)))
        // 两位周必须零填充：第 1 周写成 W01，不是 W1，否则排序会乱
        assertEquals("2026-W01", WeekKey.of(LocalDate.of(2026, 1, 1)))
        assertTrue(WeekKey.isValid("2026-W49"))
        assertTrue(WeekKey.isValid("2024-W09"))
    }

    // ------------------------------------------------------------- 周一 / 周日边界

    @Test
    fun `同一周的周一到周日落在同一个键上`() {
        // 2026-11-30 是周一，2026-12-06 是周日 —— 这两天必须同键
        val monday = LocalDate.of(2026, 11, 30)
        val sunday = LocalDate.of(2026, 12, 6)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, sunday.dayOfWeek)
        assertEquals(WeekKey.of(monday), WeekKey.of(sunday))
        // 中间五天也全在里面（不是"只有两端对吧"）
        (1..5).forEach { assertEquals(WeekKey.of(monday), WeekKey.of(monday.plusDays(it.toLong()))) }
    }

    @Test
    fun `周日到周一必须换周 而不是并进同一周`() {
        // 最容易写错的一处：按"周日为一周之始"实现会把 12-06 和 12-07 算成同一周
        assertEquals("2026-W49", WeekKey.of(LocalDate.of(2026, 12, 6)))
        assertEquals("2026-W50", WeekKey.of(LocalDate.of(2026, 12, 7)))
        assertFalse(WeekKey.of(LocalDate.of(2026, 12, 6)) == WeekKey.of(LocalDate.of(2026, 12, 7)))
    }

    // ------------------------------------------------------------- 跨年周

    @Test
    fun `跨年周 上一年末尾的周一会归到下一年的第 1 周`() {
        // 2026 年第 1 周 = 2025-12-29（周一）～ 2026-01-04（周日），含 1 月 4 日
        assertEquals("2026-W01", WeekKey.of(LocalDate.of(2025, 12, 29)))
        assertEquals("2026-W01", WeekKey.of(LocalDate.of(2026, 1, 4)))
        // 前一天还属于上一年的最后一周
        assertEquals("2025-W52", WeekKey.of(LocalDate.of(2025, 12, 28)))
    }

    @Test
    fun `跨年周 年末几天可能归到下一年 也可能停在本年的第 53 周`() {
        // 2027-01-01（周五）属于 2026 年的第 53 周（2026 从周四开始，所以有 53 周）
        assertEquals("2026-W53", WeekKey.of(LocalDate.of(2027, 1, 1)))
        assertEquals("2026-W53", WeekKey.of(LocalDate.of(2026, 12, 31)))
        // 2027-01-04 是周一，到这里才真正进入 2027 年第 1 周
        assertEquals("2027-W01", WeekKey.of(LocalDate.of(2027, 1, 4)))
    }

    @Test
    fun `跨年周 自然年与周所属年不是一回事`() {
        // 同一天：getYear() 说 2024，周键说 2025 —— 用自然年拼键就会拼错
        val date = LocalDate.of(2024, 12, 30)
        assertEquals(2024, date.year)
        assertEquals("2025-W01", WeekKey.of(date))
    }

    // ------------------------------------------------------------- 闰年

    @Test
    fun `闰日 2024-02-29 落在第 9 周 且周号零填充`() {
        // 2024-01-01 是周一，第 1 周 = 1/1～1/7，于是 2/29（年内第 60 天）是第 9 周
        assertEquals(DayOfWeek.THURSDAY, LocalDate.of(2024, 2, 29).dayOfWeek)
        assertEquals("2024-W09", WeekKey.of(LocalDate.of(2024, 2, 29)))
        // 闰年 2 月多出的一天不能把后面整年的周号推错
        assertEquals("2024-W10", WeekKey.of(LocalDate.of(2024, 3, 4)))
    }

    // ------------------------------------------------------------- 结构性质（排序不变式）

    @Test
    fun `任意一天与它所在周的周一 键必须相同`() {
        var d = LocalDate.of(2023, 1, 1)
        val end = LocalDate.of(2027, 12, 31)
        while (!d.isAfter(end)) {
            val monday = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            assertEquals("$d 应与其所在周的周一 $monday 同键", WeekKey.of(monday), WeekKey.of(d))
            assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
            d = d.plusDays(1)
        }
    }

    @Test
    fun `连续日期生成的键 格式合法且字符串序等于时间序`() {
        // 这是 recent / deleteBefore "按字符串比较"的全部前提。跨三个年份扫一遍，
        // 中间必然穿过 2024-W52 → 2025-W01 和 2026-W53 → 2027-W01 两处跨年。
        var d = LocalDate.of(2024, 6, 1)
        val end = LocalDate.of(2027, 6, 1)
        var prev: String? = null
        var crossedYear = false
        while (!d.isAfter(end)) {
            val key = WeekKey.of(d)
            assertTrue("键格式必须合法，实际为 $key（日期 $d）", WeekKey.isValid(key))
            prev?.let {
                assertTrue(
                    "字符串序必须等于时间序：$it 不能排在 $key 后面（日期 $d）",
                    it <= key
                )
                // 年号真正变了（不是字母序变了）
                if (it.substring(0, 4) != key.substring(0, 4)) crossedYear = true
            }
            prev = key
            d = d.plusDays(1)
        }
        assertTrue("这段区间里必须真的发生过跨年，否则这条断言没验证到跨年排序", crossedYear)
    }

    // ------------------------------------------------------------- 拒绝脏键

    @Test
    fun `不规范的周键必须判定为非法`() {
        assertFalse(WeekKey.isValid("2026-W9"))
        assertFalse(WeekKey.isValid("2026W49"))
        assertFalse(WeekKey.isValid("2026-w49"))
        assertFalse(WeekKey.isValid("26-W49"))
        assertFalse(WeekKey.isValid("2026-W49 "))
        assertFalse(WeekKey.isValid(""))
    }
}
