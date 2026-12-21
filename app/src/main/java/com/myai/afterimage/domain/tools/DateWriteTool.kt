/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.tools

import com.myai.afterimage.data.RecordRepository
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.domain.RecordMerge
import com.myai.afterimage.domain.RecordPatch
import org.json.JSONObject
import java.time.LocalDate

/**
 * 「往某一天写记录」（工具名 `liyan_add_record`，设计文档里叫 date_write）的**全部实现**：
 * 参数校验 → 合并计算 → 落库 → 给模型看的文案。
 *
 * 规范依据：06 §2.2（单一职责）、§13.3（文件职责集中）。拆分前这四件事和工具注册表、
 * schema 常量一起挤在 `ToolRegistry.kt`（371 行）里：改一条校验规则要翻过整张工具表，
 * 加一个工具又要穿过这些校验逻辑。现在 `ToolRegistry` 只留"注册 + 分发"，
 * 这里只负责"这一天怎么写"。
 *
 * 【对外行为一字未改】参数规则、中文文案、返回结构、撤销语义都是**原样搬过来**的：
 *  - 金额 0~100000、mood 1~10、sleep_hours 0~24，越界返回同一句说明；
 *  - 至少给一个字段，否则"没有要写入的内容"；
 *  - 合并规则统一走 [RecordMerge]（与界面保存按钮共用同一份实现，06 §2.5），
 *    同一天已有记录时只覆盖本次给的字段，支出累加、明细用「；」拼；
 *  - [ToolOutcome.undoDate] 仍然只在成功写入时给出。
 *
 * 【撤销快照为什么跟着搬过来】`lastWriteDate` / `lastWriteSnapshot` 表达的是
 * "最近一次写入之前那一天的样子"，它和写入代码是同一份事实；留在注册表里反而要让
 * 注册表知道写入细节（回到拆分前的问题）。`AppGraph` 里的 `ToolRegistry` 是单例，
 * 它内部只建一个 [DateWriteTool]，所以"写入 → 撤销"仍在同一个实例上发生，语义不变。
 */
class DateWriteTool(private val records: RecordRepository) {

    /** 最近一次写入的日期与写入前的快照（用于撤销） */
    private var lastWriteDate: String? = null
    private var lastWriteSnapshot: DailyRecordEntity? = null

    /** 执行一次写入。参数全部当作不可信输入重新校验：模型给错就返回说明，不让脏数据进库。 */
    suspend fun addRecord(argsJson: String): ToolOutcome {
        val o = runCatching { JSONObject(argsJson) }.getOrNull()
            ?: return ToolOutcome(false, "参数不是合法 JSON", "错误：参数必须是 JSON 对象")

        val date = o.optString("date").ifBlank { LocalDate.now().toString() }
        if (runCatching { LocalDate.parse(date) }.isFailure) {
            return ToolOutcome(false, "日期格式不对", "错误：date 必须是 yyyy-MM-dd，收到的是 $date")
        }

        val expense = o.optDoubleOrNull("expense")?.also {
            if (it < 0 || it > 100_000) return ToolOutcome(false, "金额超出范围", "错误：expense 必须在 0~100000 之间")
        }
        val mood = o.optIntOrNull("mood")?.also {
            if (it !in 1..10) return ToolOutcome(false, "心情超出范围", "错误：mood 必须在 1~10 之间")
        }
        val sleep = o.optDoubleOrNull("sleep_hours")?.also {
            if (it < 0 || it > 24) return ToolOutcome(false, "睡眠时长超出范围", "错误：sleep_hours 必须在 0~24 之间")
        }
        val note = o.optString("note").ifBlank { null }
        val detail = o.optString("expense_detail").ifBlank { null }

        if (expense == null && mood == null && sleep == null && note == null) {
            return ToolOutcome(false, "没有要写入的内容", "错误：至少提供 expense / mood / sleep_hours / note 之一")
        }

        // 合并写入：同一天已有记录时只覆盖本次给的字段，不清掉原有内容。
        // 【5.0.0】规则统一到 RecordMerge（与界面的保存按钮共用同一份实现，06 §2.5）。
        val existing = records.byDate(date)
        val merged = RecordMerge.merge(
            existing = existing,
            date = date,
            patch = RecordPatch(
                mood = mood,
                sleepHours = sleep,
                expenseToAdd = expense,
                expenseDetailSegment = RecordMerge.segmentWithAmount(detail, expense),
                note = note
            ),
            now = System.currentTimeMillis()
        )
        // 留一份写入前的快照：用户点「撤销」时按原样恢复这一天的记录
        lastWriteDate = date
        lastWriteSnapshot = existing
        records.upsert(merged)

        val what = buildList {
            expense?.let { add("支出 $it 元") }
            mood?.let { add("心情 $it/10") }
            sleep?.let { add("睡眠 $it 小时") }
            note?.let { add("速记一句") }
        }.joinToString("、")

        return ToolOutcome(
            ok = true,
            summary = "已记录 $date：$what",
            modelText = "写入成功：$date 已更新（$what）。当前该日支出合计 ${merged.expense ?: 0.0} 元。",
            undoDate = date
        )
    }

    /**
     * 撤销最近一次写记录。
     *
     * 注意语义：恢复成"写入之前那一天的样子"，不是"减掉这次金额" ——
     * 后者在连续写入时会算错，前者永远对。
     */
    suspend fun undoLastWrite(): String? {
        val date = lastWriteDate ?: return null
        val snapshot = lastWriteSnapshot
        if (snapshot == null) records.delete(date) else records.upsert(snapshot)
        lastWriteDate = null
        lastWriteSnapshot = null
        return date
    }

    private companion object {

        fun JSONObject.optIntOrNull(key: String): Int? =
            if (has(key) && !isNull(key)) optInt(key) else null

        fun JSONObject.optDoubleOrNull(key: String): Double? =
            if (has(key) && !isNull(key)) optDouble(key) else null
    }
}
