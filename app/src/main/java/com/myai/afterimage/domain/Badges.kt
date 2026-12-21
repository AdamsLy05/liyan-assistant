/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity
import java.time.LocalDate

/**
 * 一枚徽章。
 *
 * [earned] 由数据现算，不落库 —— 落了库就要在"删记录/导入备份"之后同步，
 * 早晚会出现"明明断了 3 天，徽章还亮着"这种自相矛盾。
 */
data class Badge(
    val id: String,
    val title: String,
    val note: String,
    val earned: Boolean,
    /** 进度 0..1，用来画环 */
    val progress: Float
)

/**
 * 成就墙（从旧版「徽章墙」搬过来）。
 *
 * 规则只认**事实**：连续天数、累计天数、记账笔数、速记条数。
 * 不做"连续打卡 999 天"这种永远点不亮的徽章来充数 —— 每一枚都必须有人在正常使用下拿得到。
 */
object Badges {

    fun compute(rows: List<DailyRecordEntity>, today: LocalDate = LocalDate.now()): List<Badge> {
        val withContent = rows.filter { it.hasContent() }
        val dates = withContent.map { it.date }.toSet()
        val streak = Insights.streakOf(dates, today)
        val total = withContent.size
        val expenseCount = rows.count { it.expense != null }
        val noteCount = rows.count { !it.note.isNullOrBlank() || !it.quickNote.isNullOrBlank() }

        fun streakBadge(days: Int, title: String) = Badge(
            id = "streak_$days",
            title = title,
            note = "连续记录 $days 天",
            earned = streak >= days,
            progress = (streak.toFloat() / days).coerceIn(0f, 1f)
        )

        fun totalBadge(days: Int, title: String) = Badge(
            id = "total_$days",
            title = title,
            note = "累计记录 $days 天",
            earned = total >= days,
            progress = (total.toFloat() / days).coerceIn(0f, 1f)
        )

        return listOf(
            Badge(
                "first", "开了个头", "记下第一天",
                earned = total >= 1,
                progress = if (total >= 1) 1f else 0f
            ),
            streakBadge(3, "连着三天"),
            streakBadge(7, "一周没断"),
            streakBadge(14, "半个月"),
            streakBadge(30, "整整一个月"),
            streakBadge(100, "百日"),
            totalBadge(30, "三十天"),
            totalBadge(100, "一百天"),
            totalBadge(365, "一年"),
            Badge(
                "expense50", "记账五十笔", "记下 50 笔支出",
                earned = expenseCount >= 50,
                progress = (expenseCount.toFloat() / 50).coerceIn(0f, 1f)
            ),
            Badge(
                "note30", "写了三十句", "30 条速记",
                earned = noteCount >= 30,
                progress = (noteCount.toFloat() / 30).coerceIn(0f, 1f)
            )
        )
    }
}
