/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity

/**
 * 「同一天记录的合并规则」——**唯一实现**。
 *
 * 规范依据：06《软件架构与代码质量》§2.5（业务规则要有明确归属）、§14.4（避免重复逻辑）、
 *          §7.4（规则应可测试）。
 *
 * 背景：这条规则原来写在两个地方 ——
 *  1. `RecordEditScreen.save()`：手填表单，空格子不覆盖旧值，支出累加，明细用「；」拼；
 *  2. `ToolRegistry.date_write`：模型写入，只覆盖给了的字段，支出累加，明细带「元」。
 * 两套实现已经出现细微差异（明细格式、importedAt 处理），任何一边改动都会让"手动填的"
 * 和"助手写的"不一致。现在两边都走 [RecordMerge.merge]，差异只体现在传入的 [RecordPatch]。
 *
 * 语义约定（与 UI 一致，避免"清空"与"没填"混淆）：
 *  - `null` 表示**本次没提供**，保留原值；
 *  - 字符串 `""` 也按"没提供"处理（界面空格子不覆盖旧内容）；
 *  - 支出是**累加**而不是覆盖：`expenseToAdd` 加到当天已有金额上。
 */
data class RecordPatch(
    val mood: Int? = null,
    val sleepHours: Double? = null,
    val sleepQuality: Int? = null,
    val energy: Int? = null,
    /** 本次新增的支出（会累加到当天总额） */
    val expenseToAdd: Double? = null,
    /** 本次要追加的明细片段（已拼好，例如「打车」或「打车 12.5元」） */
    val expenseDetailSegment: String? = null,
    val steps: Int? = null,
    val phoneHours: Double? = null,
    val weather: String? = null,
    val done: String? = null,
    val delay: String? = null,
    val diet: String? = null,
    val sport: String? = null,
    val redo: String? = null,
    val note: String? = null,
    /** 写完后置为 done；不传则保持原状态 */
    val status: String? = null,
) {
    /** 是否一个字段都没提供（界面用来提示"什么都没填"） */
    val isEmpty: Boolean
        get() = mood == null && sleepHours == null && sleepQuality == null && energy == null &&
            expenseToAdd == null && steps == null && phoneHours == null &&
            weather.isNullOrBlank() && done.isNullOrBlank() && delay.isNullOrBlank() &&
            diet.isNullOrBlank() && sport.isNullOrBlank() && redo.isNullOrBlank() && note.isNullOrBlank()
}

object RecordMerge {

    /**
     * 把 [patch] 合并进 [existing]（为 null 表示当天还没有记录）。
     *
     * @param now 写入时间（测试可注入固定值 —— 08 §3.2 不得依赖真实时钟）
     */
    fun merge(existing: DailyRecordEntity?, date: String, patch: RecordPatch, now: Long): DailyRecordEntity {
        val base = existing ?: DailyRecordEntity(date = existing?.date ?: date)
        return base.copy(
            mood = patch.mood ?: base.mood,
            sleepHours = patch.sleepHours ?: base.sleepHours,
            sleepQuality = patch.sleepQuality ?: base.sleepQuality,
            energy = patch.energy ?: base.energy,
            expense = when {
                patch.expenseToAdd == null -> base.expense
                base.expense != null -> base.expense + patch.expenseToAdd
                else -> patch.expenseToAdd
            },
            expenseDetail = appendDetail(base.expenseDetail, patch.expenseDetailSegment),
            steps = patch.steps ?: base.steps,
            phoneHours = patch.phoneHours ?: base.phoneHours,
            weather = patch.weather?.takeIf { it.isNotBlank() } ?: base.weather,
            done = patch.done?.takeIf { it.isNotBlank() } ?: base.done,
            delay = patch.delay?.takeIf { it.isNotBlank() } ?: base.delay,
            diet = patch.diet?.takeIf { it.isNotBlank() } ?: base.diet,
            sport = patch.sport?.takeIf { it.isNotBlank() } ?: base.sport,
            redo = patch.redo?.takeIf { it.isNotBlank() } ?: base.redo,
            note = patch.note?.takeIf { it.isNotBlank() } ?: base.note,
            status = patch.status ?: base.status,
            updatedAt = now,
            importedAt = base.importedAt.takeIf { it > 0 } ?: now
        )
    }

    /** 明细追加：已有内容时用「；」连，避免覆盖上一次的说明 */
    fun appendDetail(existing: String?, segment: String?): String? {
        val add = segment?.trim().orEmpty()
        if (add.isBlank()) return existing
        return if (existing.isNullOrBlank()) add else "$existing；$add"
    }

    /** 助手写入时把"说明 + 金额"拼成一个片段（保持 4.4.0 的展示格式） */
    fun segmentWithAmount(detail: String?, amount: Double?): String? {
        val d = detail?.trim().orEmpty()
        return when {
            d.isBlank() && amount == null -> null
            amount == null -> d
            d.isBlank() -> "${amount}元"
            else -> "$d ${amount}元"
        }
    }
}
