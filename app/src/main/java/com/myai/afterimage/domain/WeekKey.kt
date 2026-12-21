/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * 周键：把一天归到"哪一周"，产出数据库 `insight_snapshot.weekKey` 用的字符串。
 *
 * 形如 `"2026-W49"`：四位年 + `-W` + 两位零填充周号。
 *
 * ## 为什么用 ISO-8601 周，而不是"周一到周日的自然周"
 *
 * 项目的记录是按天存（`daily_record.date`），洞察是"最近 7 天"。归档到"周"这一步
 * 必须有一个**跨机器一致、可比较、不随 Locale 变**的定义，否则同一台手机上算出来的键
 * 和导出的备份里对不上。ISO-8601 就是这个定义：
 *  - 周一是一周的第一天；
 *  - **第 1 周是含 1 月 4 日的那一周**（等价说法：含当年第一个周四的那一周）；
 *  - 于是一年的头几天可能属于**上一年**的最后一周，年末几天也可能属于**下一年**的第 1 周，
 *    且一年有 52 或 53 周。
 *
 * 例：2026-01-01（周四）属 2026 年第 1 周；2025-12-29（周一）属 **2026**-W01；
 * 2027-01-01（周五）属 **2026**-W53。这类"跨年周"用 `Month`/`DayOfYear` 手工算必然算错，
 * 所以这里一律交给 `java.time.temporal.WeekFields.ISO`，不自己推公式。
 *
 * ## 为什么坚持"四位年 + 两位周"的零填充
 *
 * `insight_snapshot` 的 `recent` 排序与 `deleteBefore` 比大小都是对 weekKey 做
 * **字符串比较**（走唯一索引，比解析日期快，也不用多存一列排序键）。
 * 只有在"年四位、周两位"时，字符串序才等于时间序：
 * `"2029-W52" < "2030-W01"` 成立，`"2026-W09" < "2026-W10"` 也成立；
 * 一旦写成 `"2026-W9"`，排序就会把第 9 周排到第 10 周后面。所以格式化用 `%02d`，
 * 并且**只允许**从这里生成周键（不要手拼字符串）。
 *
 * ## 边界与不可逆
 *
 * 周键是**多对一**的：一周里 7 天映射到同一个键，无法从键还原出具体是哪天。
 * 这是有意的 —— 快照的粒度就是"周"，不需要日。
 *
 * 纯函数、无副作用、不读系统时区：入参是 [LocalDate] 本身，调用方决定用哪一天。
 */
object WeekKey {

    /** 周键的合法形状：四位年 - W - 两位周。用于校验外部来源（备份、旧数据）的键 */
    val PATTERN = Regex("""^\d{4}-W\d{2}$""")

    /**
     * 取 [date] 所属 ISO-8601 周的键，如 `"2026-W49"`。
     *
     * 注意年取自 **week-based year**（`WeekFields.weekBasedYear`），不是 [LocalDate.getYear]：
     * 12 月 31 日有时属于下一年的第 1 周，1 月 1 日有时属于上一年最后一周，
     * 用自然年拼出来的键会让"跨年那两周"在排序里跳位。
     */
    fun of(date: LocalDate): String {
        val year = date.get(WeekFields.ISO.weekBasedYear())
        val week = date.get(WeekFields.ISO.weekOfWeekBasedYear())
        // Locale.US：某些区域设置下 %d 会输出非 ASCII 数字，键就再也比不了大小
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    /** [key] 是否是本文件产出的那种键（历史上手工写的、格式不整的键会让排序失效） */
    fun isValid(key: String): Boolean = PATTERN.matches(key)
}
