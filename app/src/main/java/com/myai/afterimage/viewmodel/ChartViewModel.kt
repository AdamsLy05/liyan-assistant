/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myai.afterimage.data.RecordRepository
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.domain.ChartData
import com.myai.afterimage.domain.DayPoint
import com.myai.afterimage.domain.Series
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * 趋势页的完整状态。
 *
 * 四条序列（支出 / 睡眠 / 心情 / 手机时长）都是 [ChartData] 的纯函数结果，
 * 改前是 `remember(rows, days) { … }`，现在随「记录 / 天数 / 基准日」在 ViewModel 里重算。
 *
 * 默认值的四条序列用空记录算出来，单位（元 / 小时 / /10）与真实渲染一致，
 * 所以 Preview 和单测拿默认状态也不会画出错单位。
 */
data class ChartUiState(
    /**
     * 原始记录。
     *
     * 页面不直接读它，但翻天数 / 点选时要靠它重算序列与"点中那天的记录"，
     * 所以它是状态的输入而不是缓存（[pickedRow] 就是从这里推出来的）。
     */
    val rows: List<DailyRecordEntity> = emptyList(),
    /** 7 或 30：顶部的"7 天 / 30 天" */
    val days: Int = DEFAULT_DAYS,
    val expense: Series = ChartData.expense(emptyList(), days = DEFAULT_DAYS),
    val sleep: Series = ChartData.sleep(emptyList(), days = DEFAULT_DAYS),
    val mood: Series = ChartData.mood(emptyList(), days = DEFAULT_DAYS),
    val phone: Series = ChartData.phone(emptyList(), days = DEFAULT_DAYS),
    /** 点中的那一天（点在空白处为 null，卡片收起） */
    val pickedDate: LocalDate? = null,
    /** 点中那天的记录（点中的日期在窗口里没有记录时为 null，卡片不显示） */
    val pickedRow: DailyRecordEntity? = null
) {
    companion object {
        /** 默认窗口：与改前 `var days by remember { mutableStateOf(30) }` 一致 */
        const val DEFAULT_DAYS = 30
    }
}

/**
 * 趋势页状态机。
 *
 * 改前页面里四件事混在一起：`LaunchedEffect` 查库、四个 `remember` 算序列、
 * `days` 的 tab 切换、`picked` 的命中回填。现在：
 * - 查库 → [refresh]（IO 上跑）；
 * - 算序列 → [recompute]（纯函数，不涉及 IO，不占主线程的数据库时间）；
 * - tab 与点选 → [onDaysChange] / [onPick]（只是状态更新）。
 *
 * 【命中测试为什么留在页面】`ChartData.dayAt` 需要画布实际像素宽度，
 * 那是布局事实，页面算完把"哪一天"交回来即可。
 */
class ChartViewModel(
    private val records: RecordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChartUiState())
    val uiState: StateFlow<ChartUiState> = _uiState.asStateFlow()

    /**
     * 计算基准日。
     *
     * 只在 [refresh] 时取一次"今天"：改前是 `val today = remember { LocalDate.now() }`，
     * 翻"7 天 / 30 天"时用的仍是同一天 —— 否则零点前后切一下 tab，序列会有两天位移。
     */
    private var today: LocalDate = LocalDate.now()

    /**
     * 进页面时调用：窗口与改前的 `recent(400)` 一致。
     *
     * 【为什么先把 days / 选中日复位】改前 `days` 与 `picked` 都是 `remember`，
     * 每次进页面都从初值（30 天、没选中）开始。ViewModel 活得比页面久，
     * 不复位就会"记住上次" —— 先同步复位再取数，返回时头一帧就不会还挂着上次的 tab。
     *
     * 记录本身不清空：改前那一帧闪的是"还没有可画的数据"，返回时再闪一次只会更糟。
     */
    fun refresh(limit: Int = PAGE_SIZE) {
        _uiState.value = recompute(
            rows = _uiState.value.rows,
            today = today,
            days = ChartUiState.DEFAULT_DAYS,
            pickedDate = null
        )
        viewModelScope.launch {
            today = LocalDate.now()
            val fresh = withContext(Dispatchers.IO) { records.recent(limit) }
            _uiState.value = recompute(fresh, today, ChartUiState.DEFAULT_DAYS, null)
        }
    }

    /** 切"7 天 / 30 天"：只重算序列，不重新查库（改前也不查） */
    fun onDaysChange(days: Int) {
        val current = _uiState.value
        if (current.days == days) return
        _uiState.value = recompute(current.rows, today, days, current.pickedDate)
    }

    /** 点图上某一天；[point] 为 null 表示点在空白处（命中测试由页面提供） */
    fun onPick(point: DayPoint?) {
        val current = _uiState.value
        _uiState.value = recompute(current.rows, today, current.days, point?.date)
    }

    /**
     * 唯一的派生计算入口。
     *
     * 序列用 [ChartData] 现成的纯函数，不改算法；点中那天的记录取法与改前一致
     * （`rows.firstOrNull { it.date == 选中日 }`）。
     */
    private fun recompute(
        rows: List<DailyRecordEntity>,
        today: LocalDate,
        days: Int,
        pickedDate: LocalDate?
    ): ChartUiState = ChartUiState(
        rows = rows,
        days = days,
        expense = ChartData.expense(rows, today, days),
        sleep = ChartData.sleep(rows, today, days),
        mood = ChartData.mood(rows, today, days),
        phone = ChartData.phone(rows, today, days),
        pickedDate = pickedDate,
        pickedRow = pickedDate?.let { date -> rows.firstOrNull { it.date == date.toString() } }
    )

    private companion object {
        /** 取数窗口：与改前的 `recent(400)` 一致 */
        const val PAGE_SIZE = 400
    }
}
