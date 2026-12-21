/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myai.afterimage.data.RecordRepository
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.domain.BillCsv
import com.myai.afterimage.domain.BillDay
import com.myai.afterimage.domain.ImportResult
import com.myai.afterimage.domain.LegacyImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

/* ------------------------------ UI State ------------------------------ */

/**
 * 列表里的一行分组：按月（`yyyy-MM`）聚合。
 *
 * 【为什么要分组而不是让界面自己 groupBy】分组和"这天一共花了多少"都是**算**，
 * 不是画。以前它们写在 `remember { … }` 里跟着重组重算，现在统一在 ViewModel 算一次，
 * 算法与改前逐字一致（月键仍是 `date.take(7)`，顺序仍是记录本身的时间倒序）。
 */
data class RecordMonthGroup(
    /** 月键：`yyyy-MM`（界面负责翻译成"2026 年 1 月"） */
    val month: String,
    val records: List<DailyRecordEntity>,
    /** 本月可见记录的支出合计（界面负责取整：`trim`） */
    val expenseTotal: Double
)

/**
 * 账单 CSV 的预览数据（对应页面上那张"先看清再入库"的确认弹窗）。
 *
 * 笔数 / 合计以前是在弹窗里用两个 `sumOf` 现算的，现在随预览一次算好放进状态 ——
 * 弹窗只负责显示，不再夹带统计。
 */
data class BillImportPreview(
    val days: List<BillDay>,
    val count: Int,
    val total: Double
) {
    companion object {
        fun of(days: List<BillDay>): BillImportPreview = BillImportPreview(
            days = days,
            count = days.sumOf { it.count },
            total = days.sumOf { it.total }
        )
    }
}

/**
 * 记录页的完整状态。
 *
 * 【为什么 query 也放进来】过滤和分组是同一件事的两步，query 留在页面就会出现
 * "页面一份输入、ViewModel 一份过滤结果"的双份状态（06 §6.5）。
 * 输入框每敲一个字只是一次状态更新，不查库。
 */
data class RecordListUiState(
    val records: List<DailyRecordEntity> = emptyList(),
    val query: String = "",
    val groups: List<RecordMonthGroup> = emptyList(),
    /** 导入进行中（右上角文案从"导入"变成"导入中…"） */
    val importing: Boolean = false,
    /** 一次性反馈（导入结果）：由 ViewModel 写，页面只显示 */
    val notice: String? = null,
    /** 非空时弹出账单预览 */
    val billPreview: BillImportPreview? = null
) {
    /** 库里还没有任何记录（整页空态） */
    val isEmpty: Boolean get() = records.isEmpty()

    /** 有记录但搜索没命中（列表内空态） */
    val hasNoMatches: Boolean get() = groups.isEmpty()
}

/* ------------------------------ 页面事件用的小类型 ------------------------------ */

/**
 * 页面用 SAF 打开后的东西：文件名 + 输入流。
 *
 * 【为什么不让 ViewModel 拿 Context】ViewModel 里一旦出现 `ContentResolver`，
 * 解析逻辑就离不开 Android 运行时，也没法在 JVM 里测。选文件归页面（那是界面动作），
 * 解析与入库归 ViewModel；输入流由 ViewModel 负责 `use` 关闭。
 */
class LegacyBackupSource(val name: String, val input: InputStream)

/** 账单认不出来时的提示（改前原文） */
private const val BILL_FORMAT_HINT =
    "没认出账单格式：需要支付宝/微信导出的 CSV（含「交易时间」和「金额」表头）"

/** 文件打不开（SAF 返回 null、权限被回收）：文案与改前完全一致，不冒充"导入失败" */
private class FileUnreadable : Exception("读不到这个文件")

/** CSV 认不出来（不是支付宝/微信导出的那种表头） */
private class BillFormatUnsupported : Exception(BILL_FORMAT_HINT)

/**
 * 记录页状态机（UDF）。
 *
 * 改前这个页面自己 `AppGraph.records.recent(120)` + 四个 `remember` + 三段
 * `withContext(Dispatchers.IO)`；现在页面只做两件事：把状态画出来、把动作转过来。
 *
 * 【一次性动作的返回方式】导入这类动作的结果既要"给用户看"（notice 进状态），
 * 又要"给调用方用"（Result 返回）。所以返回值是 `Result`，文案仍只有状态一个来源。
 */
class RecordListViewModel(
    private val records: RecordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecordListUiState())
    val uiState: StateFlow<RecordListUiState> = _uiState.asStateFlow()

    /**
     * 进入页面。
     *
     * 改前每次进页面都是新 composition：`LaunchedEffect(Unit)` 重查、`query` / `notice` /
     * 账单预览都从初值开始。ViewModel 活得比页面久，所以这里显式把它们复位，
     * 行为才和以前一样 —— 否则上次导入的提示会在下次进页面时再冒一次、搜索词也会留着。
     * （若将来要按 03 §6.3 保留搜索词，改的是这一处，而不是页面。）
     */
    fun onEnter() {
        _uiState.update {
            it.copy(
                query = "",
                groups = groupsOf(it.records, ""),
                notice = null,
                billPreview = null
            )
        }
        reload()
    }

    /** 搜索框输入：过滤 + 按月分组都在这里做完 */
    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query, groups = groupsOf(it.records, query)) }
    }

    /**
     * 导入旧版备份（zip / json / md）。
     *
     * [open] 在 IO 线程上调用一次：页面在那里用 SAF 打开文件并给出名字 + 流；
     * 返回 null 表示读不到（权限被回收 / 文件已删）。
     * 文案与改前逐字一致：成功"已导入 N 天记录（来源 X）"、读不到"读不到这个文件"、
     * 其它异常"导入失败：…"。
     */
    fun importLegacyBackup(
        open: () -> LegacyBackupSource?,
        onResult: (Result<ImportResult>) -> Unit = {}
    ) {
        if (_uiState.value.importing) {
            // 改前靠按钮 disabled 挡着，这里再挡一次：导入中途重入会写两遍。
            onResult(Result.failure(IllegalStateException("上一次导入还没结束")))
            return
        }
        _uiState.update { it.copy(importing = true, notice = null) }

        viewModelScope.launch {
            val result: Result<ImportResult> = try {
                Result.success(withContext(Dispatchers.IO) { importBlocking(open) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: FileUnreadable) {
                Result.failure(e)
            } catch (e: Throwable) {
                Result.failure(e)
            }

            _uiState.update { state ->
                state.copy(
                    importing = false,
                    notice = result.fold(
                        onSuccess = { r -> "已导入 ${r.records.size} 天记录（来源 ${r.source}）" },
                        onFailure = { e ->
                            if (e is FileUnreadable) "读不到这个文件"
                            else "导入失败：${e.message?.take(80) ?: "未知错误"}"
                        }
                    )
                )
            }
            // 改前不管成败都会重查列表（部分成功也要看见）
            reload()
            onResult(result)
        }
    }

    /**
     * 解析账单 CSV → 只出预览，不写库。
     *
     * 认不出来时给"没认出账单格式…"的提示，与改前同一句话。
     */
    fun previewBillCsv(read: () -> String?, onResult: (Result<List<BillDay>>) -> Unit = {}) {
        _uiState.update { it.copy(importing = true) }

        viewModelScope.launch {
            val result: Result<List<BillDay>> = try {
                val days = withContext(Dispatchers.IO) {
                    val text = read()
                    // 读不到就当空文本：BillCsv.parse 会给空结果，最后落到"没认出格式"的提示
                    if (text == null) emptyList() else BillCsv.summarize(BillCsv.parse(text))
                }
                if (days.isEmpty()) Result.failure(BillFormatUnsupported()) else Result.success(days)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }

            _uiState.update { state ->
                state.copy(
                    importing = false,
                    billPreview = result.getOrNull()?.let { BillImportPreview.of(it) },
                    // 成功只是弹预览，不动提示；失败才写提示（与改前一致）
                    notice = if (result.isSuccess) state.notice else result.fold(
                        onSuccess = { state.notice },
                        onFailure = { e ->
                            if (e is BillFormatUnsupported) BILL_FORMAT_HINT
                            else "账单读取失败：${e.message?.take(80) ?: "未知错误"}"
                        }
                    )
                )
            }
            onResult(result)
        }
    }

    /**
     * 确认导入账单预览。
     *
     * 合并口径与改前完全一致：在已有的支出上**累加**（不是替换），明细并进「花在哪」，
     * 状态记为 done。改前每天套一个 `runCatching` 且一律提示成功；
     * 这里仍逐天容错，但失败的天数会如实写进提示，不再"写挂了也说成功"。
     */
    fun importBillPreview(onResult: (Result<Int>) -> Unit = {}) {
        val preview = _uiState.value.billPreview
        if (preview == null || preview.days.isEmpty()) {
            onResult(Result.failure(IllegalStateException("没有可导入的账单")))
            return
        }

        viewModelScope.launch {
            val failed = withContext(Dispatchers.IO) {
                var bad = 0
                preview.days.forEach { day ->
                    try {
                        val existing = records.byDate(day.date.toString())
                        val base = existing ?: DailyRecordEntity(date = day.date.toString())
                        records.upsert(
                            base.copy(
                                expense = (existing?.expense ?: 0.0) + day.total,
                                expenseDetail = when {
                                    existing?.expenseDetail.isNullOrBlank() -> "账单：${day.detail}"
                                    else -> existing.expenseDetail + "；账单：${day.detail}"
                                },
                                status = DailyRecordEntity.STATUS_DONE,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        bad++
                    }
                }
                bad
            }

            val ok = preview.days.size - failed
            _uiState.update {
                it.copy(
                    billPreview = null,
                    notice = if (failed == 0) "已导入 ${preview.days.size} 天的支出"
                    else "已导入 $ok 天，$failed 天写入失败"
                )
            }
            reload()
            onResult(
                if (failed == 0) Result.success(preview.days.size)
                else Result.failure(IllegalStateException("$failed 天写入失败"))
            )
        }
    }

    /** 关掉预览（点遮罩 / 取消） */
    fun dismissBillPreview() {
        _uiState.update { it.copy(billPreview = null) }
    }

    // ---------------------------------------------------------------- 内部

    /** 重新读一遍列表（进页面、导入后各一次；条数与改前一致） */
    private fun reload() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { records.recent(PAGE_SIZE) }
            _uiState.update { it.copy(records = list, groups = groupsOf(list, it.query)) }
        }
    }

    /** 读文件 + 解析 + 入库。整段在 IO 上跑；stream 由这里关闭。 */
    private suspend fun importBlocking(open: () -> LegacyBackupSource?): ImportResult {
        val source = open() ?: throw FileUnreadable()
        return source.input.use { input ->
            val parsed = LegacyImporter.import(input, source.name)
            records.upsertAll(parsed.records)
            parsed
        }
    }

    private companion object {
        /** 列表窗口：与改前的 `recent(120)` 一致 */
        const val PAGE_SIZE = 120

        /**
         * 过滤 + 按月分组。
         *
         * 算法逐字沿用改前的 `remember(records, query)` 与 `remember(filtered)`：
         * 日期按忽略大小写 contains，其余文本字段忽略大小写 contains，
         * 分组键为 `date.take(7)`，保持记录原有顺序（列表本来就是时间倒序）。
         */
        fun groupsOf(
            records: List<DailyRecordEntity>,
            query: String
        ): List<RecordMonthGroup> {
            val filtered = if (query.isBlank()) records else records.filter { r ->
                r.date.contains(query, true) ||
                    listOfNotNull(
                        r.note, r.done, r.delay, r.expenseDetail,
                        r.quickNote, r.diet, r.sport, r.redo, r.moodWord, r.body
                    ).any { it.contains(query, ignoreCase = true) }
            }
            return filtered.groupBy { it.date.take(7) }.map { (month, list) ->
                RecordMonthGroup(
                    month = month,
                    records = list,
                    expenseTotal = list.mapNotNull { it.expense }.sum()
                )
            }
        }
    }
}
