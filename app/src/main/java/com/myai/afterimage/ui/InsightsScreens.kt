/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.domain.Insight
import com.myai.afterimage.domain.InsightTone
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.LiyanColors
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.columnsFor
import com.myai.afterimage.ui.theme.rememberWindowClass
import com.myai.afterimage.viewmodel.InsightsViewModel
import java.time.LocalDate
import java.time.YearMonth

/** 统计页的取数窗口：与改前 `recent(400)` 一致 */
private const val STATS_WINDOW = 400

/** 年轮页的取数窗口：与改前 `recent(2000)` 一致 */
private const val RING_WINDOW = 2000

/* ---------------------------------- 统计 ---------------------------------- */

/**
 * 统计页。
 *
 * 所有数字都来自 [com.myai.afterimage.domain.Stats]，与聊天里工具返回的口径完全同源 —— 不会出现
 * "旅聊说这周花 300、统计页说 280"的自相矛盾。
 *
 * 【这一版只换了数据来源】汇总与洞察由 [InsightsViewModel] 调同一对纯函数算好，
 * 页面只订阅 `uiState`；`AppGraph.records` 直连已删除，画面与文案一个字没动。
 */
@Composable
fun StatsScreen(onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current

    // 与年轮页同一个 ViewModel 类、不同的 key：两页取数窗口不同（400 / 2000），
    // 共用一个实例会互相把列表覆盖掉。
    val vm: InsightsViewModel = viewModel(
        key = "insights-stats",
        factory = viewModelFactory {
            initializer { InsightsViewModel(AppGraph.records) }
        }
    )
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    // 进页面取一次数（与改前的 LaunchedEffect 同一时机、同一窗口）
    LaunchedEffect(Unit) { vm.refresh(STATS_WINDOW) }

    PageScaffold(stringResource(R.string.drawer_stats), onBack) {
        if (uiState.isEmpty) {
            EmptyHint(
                stringResource(R.string.stats_empty_title),
                stringResource(R.string.stats_empty_hint)
            )
            return@PageScaffold
        }

        val summary = uiState.summary
        StatsHero(summary)
        Spacer(Modifier.height(18.dp))

        // 洞察卡（从旧版搬过来的「这周你……」）：先把人话结论放最上面，
        // 数字是给人核对的，不是给人读的。
        val insights = uiState.insights
        if (insights.isNotEmpty()) {
            val insightColumns = columnsFor(rememberWindowClass(), compact = 1, medium = 2, expanded = 2)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                insights.chunked(insightColumns).forEach { rowInsights ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowInsights.forEach { insight ->
                            InsightCard(insight, Modifier.weight(1f))
                        }
                        repeat(insightColumns - rowInsights.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // 指标区（统计页的"次级指标"）：原来是写死的 3 行 × 2 列。
        // 现在按**窗口档位**取列数（07 §6.1）：Compact 2 列 / Medium 3 列 / Expanded 4 列，
        // 与 `rememberWindowClass()` 同源，不再自己拿 BoxWithConstraints 把留白加回去换算。
        val metrics = listOf(
            stringResource(R.string.stats_metric_days) to "${summary.days}",
            stringResource(R.string.stats_metric_streak) to
                stringResource(R.string.stats_streak_value, summary.currentStreak),
            stringResource(R.string.stats_metric_avg_mood) to (summary.avgMood?.toString() ?: "—"),
            stringResource(R.string.stats_metric_avg_sleep) to
                (summary.avgSleep?.let { stringResource(R.string.stats_sleep_value, it) } ?: "—"),
            stringResource(R.string.stats_metric_week_expense) to "¥${trim2(summary.weekExpense)}",
            stringResource(R.string.stats_metric_month_expense) to "¥${trim2(summary.monthExpense)}"
        )
        val metricColumns = columnsFor(rememberWindowClass(), compact = 2, medium = 3, expanded = 4)
        Column(Modifier.fillMaxWidth()) {
            metrics.chunked(metricColumns).forEachIndexed { rowIndex, rowItems ->
                if (rowIndex > 0) Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { (label, value) ->
                        Metric(label, value, Modifier.weight(1f))
                    }
                    // 末排不满时补位：同一列的卡片宽度保持一致，不把最后一张卡拉满
                    repeat(metricColumns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel(stringResource(R.string.stats_section_mood14))
        // 取哪 14 条、怎么倒序也在 ViewModel 里算好（原来是 records.take(14).reversed()）
        MoodBars(uiState.moodWindow)

        if (summary.topExpenseDays.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(stringResource(R.string.stats_section_top_expense))
            summary.topExpenseDays.forEach { (date, amount) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(date, color = colors.textSecondary, fontSize = LiyanType.caption.fontSize, modifier = Modifier.width(96.dp))
                    Text("¥${trim2(amount)}", color = colors.brandDim, fontSize = LiyanType.caption.fontSize)
                }
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
internal fun StatsHero(summary: com.myai.afterimage.domain.StatSummary) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.panel))
            .background(colors.surface)
            .border(0.8.dp, colors.outlineSubtle.copy(alpha = 0.65f), RoundedCornerShape(Radius.panel))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(18.dp, 2.dp).background(colors.brand))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.stats_hero_kicker),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                letterSpacing = 1.sp
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.stats_hero_days, summary.days),
            color = colors.textPrimary,
            fontSize = LiyanType.headline.fontSize,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(
                R.string.stats_hero_note,
                summary.currentStreak,
                summary.avgMood?.toString() ?: "—",
                trim2(summary.weekExpense)
            ),
            color = colors.textSecondary,
            fontSize = LiyanType.label.fontSize,
            lineHeight = LiyanType.label.lineHeight
        )
    }
}

@Composable
private fun InsightCard(
    insight: com.myai.afterimage.domain.Insight,
    modifier: Modifier = Modifier
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val accent = when (insight.tone) {
        com.myai.afterimage.domain.InsightTone.GOOD -> colors.success
        com.myai.afterimage.domain.InsightTone.WARN -> colors.danger
        com.myai.afterimage.domain.InsightTone.PLAIN -> colors.brandDim
    }
    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surface)
            .border(0.6.dp, colors.outlineSubtle.copy(alpha = 0.8f), RoundedCornerShape(Radius.md))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(8.dp))
            Text(insight.title, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
        }
        Spacer(Modifier.height(5.dp))
        Text(insight.body, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 18.sp)
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surface)
            .padding(14.dp)
    ) {
        Text(label, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        Spacer(Modifier.height(4.dp))
        Text(value, color = colors.textPrimary, fontSize = LiyanType.number.fontSize, fontWeight = FontWeight.Medium)
    }
}

/** 心情柱的根数（近 14 天）：Canvas 与语义描述共用同一个数，免得两处各写一遍 14 */
private const val MOOD_BAR_DAYS = 14

/** 柱状：心情 1–10 映射成高度；没记录的日期留空柱 */
@Composable
private fun MoodBars(records: List<DailyRecordEntity>) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current
    val max = 10f

    // 07 §5.3：柱子只有高度与颜色，读屏一个信息都拿不到。整块合成一句话（记了几天 / 最高 / 最低 /
    // 近三天走向），mergeDescendants 让读屏只念这一句，而不是把 14 根柱子当成 14 个空节点。
    val seriesDesc = remember(records) { moodSeriesDescription(context, records) }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(96.dp)
            .semantics(mergeDescendants = true) { contentDescription = seriesDesc }
    ) {
        val n = MOOD_BAR_DAYS
        val gap = 4.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        val byDate = records.associateBy { it.date }
        val today = LocalDate.now()

        for (i in 0 until n) {
            val d = today.minusDays((n - 1 - i).toLong()).toString()
            val mood = byDate[d]?.mood
            val h = if (mood == null) 3.dp.toPx() else size.height * (mood / max).coerceIn(0.08f, 1f)
            val x = i * (w + gap)
            drawRoundRect(
                color = if (mood == null) colors.surfaceRaised else colors.brand.copy(alpha = 0.85f),
                topLeft = Offset(x, size.height - h),
                size = Size(w, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
            )
        }
    }
}

/**
 * 近 14 天心情的一句话描述（只给语义层用，不显示在界面上）。
 *
 * 取数口径与 [MoodBars] 完全一致：同一天按 `date` 找 mood，缺数据就是空柱。
 * "近三天走向"只在最近三天都有记录、且前一段也有记录时才给结论 —— 数据不够就说"算不出来"，
 * 不用"平稳"去冒充（那会让读屏用户得到一个假结论）。
 */
private fun moodSeriesDescription(
    context: android.content.Context,
    records: List<DailyRecordEntity>
): String {
    val byDate = records.associateBy { it.date }
    val today = LocalDate.now()
    val values: List<Int?> = (0 until MOOD_BAR_DAYS).map { i ->
        byDate[today.minusDays((MOOD_BAR_DAYS - 1 - i).toLong()).toString()]?.mood
    }
    val present = values.filterNotNull()
    if (present.isEmpty()) return context.getString(R.string.stats_mood_series_empty)

    val last3 = values.takeLast(3).filterNotNull()
    val before3 = values.dropLast(3).takeLast(3).filterNotNull()
    val trend = when {
        last3.size < 3 || before3.isEmpty() -> R.string.stats_mood_trend_unknown
        else -> {
            val delta = last3.average() - before3.average()
            when {
                delta >= 0.5 -> R.string.stats_mood_trend_up
                delta <= -0.5 -> R.string.stats_mood_trend_down
                else -> R.string.stats_mood_trend_flat
            }
        }
    }
    return context.getString(
        R.string.stats_mood_series_desc,
        present.size,
        present.maxOrNull() ?: 0,
        present.minOrNull() ?: 0,
        context.getString(trend)
    )
}

/* ---------------------------------- 年轮 ---------------------------------- */

/**
 * 年轮页（P3 简化版）：一个月一格，颜色深浅 = 当天是否有记录 / 心情高低。
 *
 * 旧版年轮是"日历 + 趋势 + 那年今日 + 倒数日"的大杂烩；这里先只保留核心的
 * 「一眼看出这阵子过得怎么样」，其余模块没有对应数据源，不摆空壳。
 *
 * 【这一版只换了数据来源】按日索引与「那年今日」由 [InsightsViewModel] 算好，
 * 页面仍只负责翻月与画格子；`AppGraph.records` 直连已删除。
 */
@Composable
fun RingScreen(onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current

    // 与统计页同一个 ViewModel 类、不同的 key（窗口 2000 天，见 RING_WINDOW）
    val vm: InsightsViewModel = viewModel(
        key = "insights-ring",
        factory = viewModelFactory {
            initializer { InsightsViewModel(AppGraph.records) }
        }
    )
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    // 进页面取一次数（与改前的 LaunchedEffect 同一时机、同一窗口）
    LaunchedEffect(Unit) { vm.refresh(RING_WINDOW) }

    // 翻到哪个月是纯界面状态，留在页面
    var month by remember { mutableStateOf(YearMonth.now()) }

    PageScaffold(stringResource(R.string.drawer_ring), onBack) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundNav("‹", stringResource(R.string.ring_prev_month)) { month = month.minusMonths(1) }
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.ring_month_label, month.year, month.monthValue),
                color = colors.textPrimary, fontSize = LiyanType.body.fontSize
            )
            Spacer(Modifier.weight(1f))
            RoundNav("›", stringResource(R.string.ring_next_month)) { month = month.plusMonths(1) }
        }
        Spacer(Modifier.height(14.dp))

        // 按日索引由 ViewModel 建好（原来在这里 remember(records) { associateBy }）
        val byDate = uiState.byDate
        val first = month.atDay(1)
        val lead = (first.dayOfWeek.value + 6) % 7   // 周一为 0
        val days = month.lengthOfMonth()

        Column {
            var index = 0
            repeat(6) { row ->
                if (index < lead + days) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        repeat(7) { col ->
                            val cell = row * 7 + col - lead + 1
                            // 只在本月范围内的格子才有日期，越界格子是占位
                            val rec = if (cell in 1..days) byDate[month.atDay(cell).toString()] else null
                            // semantics 的 lambda 不是 @Composable，整句描述先取好
                            val cellDesc = if (cell in 1..days) {
                                stringResource(
                                    R.string.ring_cell_desc,
                                    month.monthValue,
                                    cell,
                                    if (rec == null) stringResource(R.string.ring_cell_no_record)
                                    else stringResource(R.string.ring_cell_has_record),
                                    rec?.mood?.toString() ?: stringResource(R.string.ring_mood_unset)
                                )
                            } else ""
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(Radius.xs))
                                    // 07 §2.2：有记录不只靠 alpha 深浅，再给 1dp 描边（形状通道）
                                    .then(
                                        if (rec != null) Modifier.border(1.dp, colors.brandDim, RoundedCornerShape(Radius.xs))
                                        else Modifier
                                    )
                                    .background(cellColor(rec, cell in 1..days, colors))
                                    // 07 §5.3：颜色深浅不能是唯一信息通道 —— 每格给一句可读描述
                                    .semantics {
                                        if (cell in 1..days) {
                                            contentDescription = cellDesc
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (cell in 1..days) {
                                    Text(
                                        "$cell",
                                        color = if (rec != null) colors.bg else colors.textTertiary,
                                        fontSize = LiyanType.caption.fontSize
                                    )
                                }
                            }
                        }
                    }
                    index += 7
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        // 07 §5.2：图例是纯装饰（5 个色块 + "浅/深"），整块合成一句说明，别让读屏逐个念色块
        val legendDesc = stringResource(R.string.ring_legend_desc)
        Row(
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = legendDesc
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.ring_legend_light), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
            Spacer(Modifier.width(6.dp))
            listOf(0.15f, 0.35f, 0.55f, 0.75f, 0.95f).forEach { a ->
                Box(
                    Modifier.size(14.dp).padding(2.dp).clip(RoundedCornerShape(3.dp))
                        .background(colors.brand.copy(alpha = a))
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.ring_legend_dark), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        }

        // 【那年今日】从旧版搬过来的：翻到同一天的前几年，看看当时在做什么。
        // 只有真记过那天的才显示，不为凑数写"暂无记录"。
        // 回溯 1..8 年、取哪一条，都在 ViewModel 里算好（原 remember(records) 那段）
        val past = uiState.pastYears
        if (past.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.ring_past_today), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(8.dp))
            past.forEach { pastYear ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(Radius.md))
                        .background(colors.surface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.ring_years_ago, pastYear.year),
                            color = colors.brandDim, fontSize = LiyanType.caption.fontSize
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            summaryOfRecord(context, pastYear.record),
                            color = colors.textSecondary, fontSize = LiyanType.label.fontSize, lineHeight = 19.sp
                        )
                    }
                }
            }
        }
    }
}

/** 一条记录的一行摘要：有心情说心情、有钱说钱，最后补一句速记 */
private fun summaryOfRecord(context: android.content.Context, r: DailyRecordEntity): String = buildList {
    r.mood?.let { add(context.getString(R.string.ring_summary_mood, it.toString())) }
    r.sleepHours?.let { add(context.getString(R.string.ring_summary_sleep, it.toString())) }
    r.expense?.takeIf { it > 0 }?.let { add(context.getString(R.string.ring_summary_expense, it.toInt())) }
    (r.note ?: r.quickNote)?.takeIf { it.isNotBlank() }?.let {
        add(context.getString(R.string.ring_summary_note, it.take(24)))
    }
    r.done?.takeIf { it.isNotBlank() }?.let {
        add(context.getString(R.string.ring_summary_done, it.take(20)))
    }
}.joinToString(" · ").ifBlank { context.getString(R.string.ring_summary_empty) }

private fun cellColor(record: DailyRecordEntity?, inMonth: Boolean, colors: LiyanColors): Color = when {
    !inMonth -> Color.Transparent
    record == null -> colors.surface
    else -> {
        val mood = record.mood
        if (mood == null) colors.brand.copy(alpha = 0.35f)
        else colors.brand.copy(alpha = (0.25f + mood / 10f * 0.7f).coerceIn(0.25f, 0.95f))
    }
}

/* ---------------------------------- 通用 ---------------------------------- */

/**
 * 页面内容左右留白。
 *
 * 原来这里是散在 [PageScaffold] 里的字面量 `16.dp`，提成常量是为了让"顶栏留白"与"内容留白"
 * 共用一个值。**值未变（16dp），视觉不变。** 指标列数已改为按 `rememberWindowClass()` 的窗口档位取，
 * 不再需要把这段留白加回去换算断点。
 */
private val PagePad: Dp = 16.dp

@Composable
private fun PageScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏收口到 AppTopBarSolid：行内 16×10 留白、按钮后 12dp 与原手写 Row 完全一致；
            // 只有返回按钮从 A 族（无底图标）换成 B 族（42dp 实心圆），这是本轮统一的目标外观
            AppTopBarSolid(title = title, onBack = onBack)
            // 大屏正文限宽 720dp 并居中（07 §6.1）；手机（<600dp）走原样透传，布局不变
            Column(
                Modifier.fillMaxSize().contentMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(horizontal = PagePad)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Text(text, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, letterSpacing = 1.sp)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun EmptyHint(title: String, note: String) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize)
        Spacer(Modifier.height(6.dp))
        Text(note, color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
    }
}

@Composable
private fun RoundNav(text: String, description: String, onClick: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    // 07 §4.1/§3.3：34dp 的圆钮换成语义按钮，视觉 40dp + 48dp 触控，读屏能念出"上个月/下个月"
    AppIconButton(
        contentDescription = description,
        onClick = onClick,
        visualSize = 40.dp,
        background = colors.surface
    ) { Text(text, color = colors.textSecondary, fontSize = LiyanType.title.fontSize) }
}

private fun trim2(v: Double): String =
    if (v % 1.0 == 0.0) v.toInt().toString()
    else String.format(java.util.Locale.getDefault(java.util.Locale.Category.FORMAT), "%.2f", v)
