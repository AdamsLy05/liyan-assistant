/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myai.afterimage.data.RecordRepository
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.domain.Insight
import com.myai.afterimage.domain.Insights
import com.myai.afterimage.domain.StatSummary
import com.myai.afterimage.domain.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** 「那年今日」的一行：N 年前的今天 + 那天的记录 */
data class PastYearRecord(val year: Int, val record: DailyRecordEntity)

/**
 * 空数据时 [Stats.summarize] 的返回值，直接拿来当 UiState 的默认值。
 *
 * 这样默认状态与"真的查了但一条都没有"完全等价，页面不必再区分 null 和零值
 * （06 §6.2：UI State 要有能用的默认值）。
 */
private val EMPTY_SUMMARY: StatSummary = Stats.summarize(emptyList())

/**
 * 统计页 / 年轮页共用的状态。
 *
 * 两页是同一个数据源（记录表）+ 同一套纯函数（[Stats] / [Insights]），所以合成一个
 * ViewModel；**页面各自持有一个实例**（`viewModel(key = "insights-stats" / "insights-ring")`），
 * 因为两页的取数窗口不同（400 / 2000 天），共用一个实例会互相把对方的列表覆盖掉。
 *
 * 所有派生数据（汇总、洞察、年轮的按日索引、那年今日）都在这里算完；
 * 页面只负责排版、翻月、画格子。
 */
data class InsightsUiState(
    /** 原始记录（统计页判空态、年轮页不需要重复聚合） */
    val records: List<DailyRecordEntity> = emptyList(),
    val summary: StatSummary = EMPTY_SUMMARY,
    /** 「这周你……」洞察卡（[Insights.weekly] 的结果） */
    val insights: List<Insight> = emptyList(),
    /** 近 14 天心情柱：改前的 `records.take(14).reversed()` */
    val moodWindow: List<DailyRecordEntity> = emptyList(),
    /** 年轮格子的按日索引 */
    val byDate: Map<String, DailyRecordEntity> = emptyMap(),
    /** 那年今日（只含有记录的那几年） */
    val pastYears: List<PastYearRecord> = emptyList()
) {
    /** 一条记录都没有（整页空态） */
    val isEmpty: Boolean get() = records.isEmpty()
}

/**
 * 统计 / 年轮的取数与计算。
 *
 * 改前两个页面各自 `LaunchedEffect(Unit) { AppGraph.records.recent(N) }`，
 * 然后在 `remember(records)` 里调 [Stats.summarize] / [Insights.weekly] /
 * `associateBy` / 那年今日。现在这些调用原样搬到这里（**函数没重写，只换了调用位置**），
 * 页面只收 `StateFlow`。
 */
class InsightsViewModel(
    private val records: RecordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(InsightsUiState())
    val uiState: StateFlow<InsightsUiState> = _uiState.asStateFlow()

    /**
     * 进页面时调用（统计页 400、年轮页 2000，与改前的窗口一致）。
     *
     * 用窗口做参数而不是写死在 ViewModel 里：同一份状态模型服务两个页面，
     * 谁进来就按谁的窗口重取一次 —— 和改前"进页面就查库"的时机完全一致。
     */
    fun refresh(limit: Int) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val list = withContext(Dispatchers.IO) { records.recent(limit) }
            _uiState.value = build(list, today)
        }
    }

    private fun build(list: List<DailyRecordEntity>, today: LocalDate): InsightsUiState =
        InsightsUiState(
            records = list,
            summary = Stats.summarize(list, today),
            insights = Insights.weekly(list, today),
            moodWindow = list.take(14).reversed(),
            byDate = list.associateBy { it.date },
            pastYears = (1..PAST_YEARS).mapNotNull { yearsAgo ->
                val date = today.minusYears(yearsAgo.toLong()).toString()
                list.firstOrNull { it.date == date }?.let { PastYearRecord(yearsAgo, it) }
            }
        )

    private companion object {
        /** 那年今日的回溯年数：与改前的 `(1..8)` 一致 */
        const val PAST_YEARS = 8
    }
}
