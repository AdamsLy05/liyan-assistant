/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity
import java.time.LocalDate

/** 图上的一天：有值就画，没值留空 */
data class DayPoint(val date: LocalDate, val value: Double?)

/** 一条曲线/柱子的整体信息 */
data class Series(
    val points: List<DayPoint>,
    val max: Double,
    val avg: Double?,
    val unit: String
) {
    val hasData: Boolean get() = points.any { it.value != null }
}

/**
 * 图表数据（从旧版 ChartPage 搬过来的计算部分）。
 *
 * 【为什么单独一层】旧版把取数、缩放、命中测试全写在页面里（946 行），
 * 换个图表就得重写一遍。这里只做"把记录按天摊平成序列"，
 * 画不画、怎么画交给界面 —— 也能直接单测。
 */
object ChartData {

    /** 近 [days] 天（含今天）的序列；[pick] 决定取哪个字段 */
    fun series(
        rows: List<DailyRecordEntity>,
        today: LocalDate = LocalDate.now(),
        days: Int = 30,
        unit: String = "",
        pick: (DailyRecordEntity) -> Double?
    ): Series {
        val byDate = rows.associateBy { it.date }
        val points = (days - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            DayPoint(d, byDate[d.toString()]?.let(pick))
        }
        val values = points.mapNotNull { it.value }
        return Series(
            points = points,
            max = values.maxOrNull() ?: 0.0,
            avg = values.takeIf { it.isNotEmpty() }?.average(),
            unit = unit
        )
    }

    fun expense(rows: List<DailyRecordEntity>, today: LocalDate = LocalDate.now(), days: Int = 30) =
        series(rows, today, days, "元") { it.expense }

    fun sleep(rows: List<DailyRecordEntity>, today: LocalDate = LocalDate.now(), days: Int = 30) =
        series(rows, today, days, "小时") { it.sleepHours }

    fun mood(rows: List<DailyRecordEntity>, today: LocalDate = LocalDate.now(), days: Int = 30) =
        series(rows, today, days, "/10") { it.mood?.toDouble() }

    fun phone(rows: List<DailyRecordEntity>, today: LocalDate = LocalDate.now(), days: Int = 30) =
        series(rows, today, days, "小时") { it.phoneHours }

    /** 命中测试：横坐标落在哪一天（点图看详情用） */
    fun dayAt(series: Series, x: Float, width: Float): DayPoint? {
        if (series.points.isEmpty() || width <= 0f) return null
        val slot = width / series.points.size
        val index = (x / slot).toInt().coerceIn(0, series.points.size - 1)
        return series.points.getOrNull(index)
    }
}
