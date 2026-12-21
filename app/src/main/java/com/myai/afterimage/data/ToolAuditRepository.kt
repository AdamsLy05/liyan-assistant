/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.ToolAuditDao
import com.myai.afterimage.domain.AuditRedaction
import com.myai.afterimage.data.db.ToolAuditEntity

/**
 * 工具调用审计。
 *
 * 代码路径只写不改：这张表是证据，不是可编辑的日志。
 * 唯一的例外是 [clearAll] / [clearOlderThan] —— 那是**用户**在审计页点了确认才走得到的清理入口
 * （09 §7.3：删除能力必须存在、必须有明确后果，且不得把"隐藏"说成"删除"）。
 */
class ToolAuditRepository(private val dao: ToolAuditDao) {

    suspend fun record(
        conversationId: Long,
        toolName: String,
        argsJson: String,
        resultSummary: String,
        riskLevel: String,
        confirmed: Boolean,
        ok: Boolean
    ) {
        dao.insert(
            ToolAuditEntity(
                conversationId = conversationId,
                toolName = toolName,
                // 09 §6：审计只留"做了什么"，不留用户正文与完整命令（见 AuditRedaction）
                argsJson = AuditRedaction.redactArgs(toolName, argsJson),
                resultSummary = AuditRedaction.redactResult(resultSummary),
                riskLevel = riskLevel,
                confirmed = confirmed,
                ok = ok,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recent(limit: Int = 50): List<ToolAuditEntity> = dao.recent(limit)

    /**
     * 清空全部审计，返回删除条数。
     *
     * 【只能由用户点确认触发】这张表是"模型到底动了什么"的证据，代码路径里不得自动调用
     * （09 §7.3：删除能力必须与产品承诺一致，且不得把"隐藏"说成"删除"）。
     */
    suspend fun clearAll(): Int = dao.clearAll()

    /**
     * 只保留近 [days] 天，返回删除条数；[days] < 0 按 0 处理（等于清空）。
     *
     * 用截止时间戳比较，不用 `date()` 之类的 SQL 函数 —— 后者对时区与索引都不友好。
     */
    suspend fun clearOlderThan(days: Int): Int {
        val keep = if (days < 0) 0 else days
        val cutoff = System.currentTimeMillis() - keep * DAY_MS
        return dao.deleteBefore(cutoff)
    }

    private companion object {
        const val DAY_MS = 24L * 60L * 60L * 1000L
    }
}
