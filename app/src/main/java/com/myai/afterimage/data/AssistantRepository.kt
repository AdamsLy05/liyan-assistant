/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.AssistantProfileDao
import com.myai.afterimage.data.db.AssistantProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray

class AssistantRepository(
    private val dao: AssistantProfileDao,
    private val prefs: PrefsStore
) {
    fun observeAll(): Flow<List<AssistantProfileEntity>> = dao.observeAll().map(::stableOrder)

    suspend fun all(): List<AssistantProfileEntity> = withContext(Dispatchers.IO) { stableOrder(dao.all()) }

    suspend fun byId(id: String): AssistantProfileEntity? = withContext(Dispatchers.IO) { dao.byId(id) }

    suspend fun save(profile: AssistantProfileEntity) = withContext(Dispatchers.IO) {
        dao.upsert(profile.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) { dao.deleteCustom(id) }

    private fun stableOrder(list: List<AssistantProfileEntity>): List<AssistantProfileEntity> {
        val builtins = listOf("assistant.liyan.default", "assistant.writer", "assistant.developer")
        return list.sortedWith(
            compareBy<AssistantProfileEntity> {
                if (it.builtin) builtins.indexOf(it.id).takeIf { index -> index >= 0 } ?: 99 else 100
            }.thenByDescending { it.updatedAt }
        )
    }

    suspend fun ensureBuiltins() = withContext(Dispatchers.IO) {
        // Built-in assistants are product infrastructure and cannot be deleted by
        // users. Repair them if a database restore/reset left only the seed flag.
        if (dao.builtinCount() >= 3) {
            // 新文件工具上线后，已有安装的开发助手也要真正看到这些工具，
            // 否则“注册了但默认助手 Allowlist 里没有”会造成能力声明与实际调用不一致。
            dao.byId("assistant.developer")?.takeIf { it.toolAllowlistJson.isNotBlank() }?.let { developer ->
                val tools = runCatching {
                    val arr = JSONArray(developer.toolAllowlistJson)
                    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toMutableSet()
                }.getOrDefault(mutableSetOf<String>())
                tools += setOf("file_copy", "file_delete", "file_move", "file_restore")
                dao.upsert(
                    developer.copy(
                        toolAllowlistJson = JSONArray(tools.toList()).toString(),
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            if (!prefs.assistantTemplatesSeeded()) prefs.setAssistantTemplatesSeeded(true)
            return@withContext
        }
        listOf(
            AssistantProfileEntity(
                id = "assistant.liyan.default",
                name = "理砚",
                description = "通用工作台助手，兼顾记录、写作、文件与工具任务。",
                icon = "spark",
                systemPrompt = "你是理砚，本地优先的个人 AI 工作台助手。先理解任务，再选择必要工具；不得绕过权限与确认。",
                builtin = true
            ),
            AssistantProfileEntity(
                id = "assistant.writer",
                name = "写作助手",
                description = "整理资料、搭结构、改稿，保留作者自己的语气。",
                icon = "pen",
                systemPrompt = "你是克制的中文写作与编辑助手。优先梳理结构、删冗余、保留作者原意，不虚构事实。",
                toolAllowlistJson = """["file_read","file_write","web_search"]""",
                builtin = true
            ),
            AssistantProfileEntity(
                id = "assistant.developer",
                name = "开发助手",
                description = "阅读代码、定位问题、执行受控开发和验证。",
                icon = "code",
                systemPrompt = "你是严谨的软件工程助手。先审计调用链再修改；高风险命令逐次确认；不得声称未执行的验证通过。",
                toolAllowlistJson = """["file_list","file_read","file_write","file_copy","file_move","file_delete","file_restore","shell_exec","web_fetch"]""",
                builtin = true
            )
        ).forEach { dao.upsert(it) }
        prefs.setAssistantTemplatesSeeded(true)
    }
}
