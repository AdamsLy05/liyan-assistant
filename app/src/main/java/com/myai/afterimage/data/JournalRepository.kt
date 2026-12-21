/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.JournalAttachmentEntity
import com.myai.afterimage.data.db.JournalDao
import com.myai.afterimage.data.db.JournalEntryEntity
import com.myai.afterimage.data.db.JournalWithAttachmentCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class JournalDraft(
    val id: Long = 0,
    val title: String,
    val body: String,
    val pinned: Boolean,
    val draft: Boolean
)

class JournalRepository(
    private val dao: JournalDao,
    private val prefs: PrefsStore
) {
    fun observeTimeline(): Flow<List<JournalWithAttachmentCount>> = dao.observeTimeline()

    suspend fun timeline(): List<JournalWithAttachmentCount> =
        withContext(Dispatchers.IO) { dao.timeline() }

    suspend fun byId(id: Long): JournalEntryEntity? = withContext(Dispatchers.IO) { dao.byId(id) }

    suspend fun attachments(entryId: Long): List<JournalAttachmentEntity> =
        withContext(Dispatchers.IO) { dao.attachments(entryId) }

    suspend fun save(
        draft: JournalDraft,
        attachments: List<JournalAttachmentEntity>
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = if (draft.id == 0L) {
            dao.insertEntry(
                JournalEntryEntity(
                    title = draft.title.trim(),
                    body = draft.body.trim(),
                    pinned = draft.pinned,
                    draft = draft.draft,
                    updatedAt = now
                )
            )
        } else {
            val existing = dao.byId(draft.id) ?: error("手记不存在或已删除")
            dao.updateEntry(
                existing.copy(
                    title = draft.title.trim(),
                    body = draft.body.trim(),
                    pinned = draft.pinned,
                    draft = draft.draft,
                    updatedAt = now
                )
            )
            draft.id
        }
        attachments.filter { it.id == 0L }.forEach {
            dao.insertAttachment(it.copy(entryId = id))
        }
        id
    }

    suspend fun deleteAttachment(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteAttachment(id)
    }

    suspend fun deleteEntry(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteAttachments(id)
        dao.softDelete(id)
    }

    suspend fun search(query: String, limit: Int = 50): List<JournalWithAttachmentCount> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) emptyList() else dao.search(query.trim(), limit)
        }

    suspend fun allEntries(): List<JournalEntryEntity> = withContext(Dispatchers.IO) { dao.allEntries() }
    suspend fun allAttachments(): List<JournalAttachmentEntity> = withContext(Dispatchers.IO) { dao.allAttachments() }

    suspend fun restore(entries: List<JournalEntryEntity>, attachments: List<JournalAttachmentEntity>): Int =
        withContext(Dispatchers.IO) {
            var count = 0
            entries.forEach { entry ->
                val id = dao.insertEntry(entry.copy(id = 0))
                attachments.filter { it.entryId == entry.id }.forEach {
                    dao.insertAttachment(it.copy(id = 0, entryId = id))
                }
                count++
            }
            count
        }

    /** 只初始化一次；用户删光示例后由 prefs 标记阻止重建。 */
    suspend fun ensureExamples() = withContext(Dispatchers.IO) {
        if (prefs.journalExamplesSeeded()) return@withContext
        if (dao.exampleCount() == 0) {
            val now = System.currentTimeMillis()
            dao.insertEntry(
                JournalEntryEntity(
                    title = "示例 · 今天的一束光",
                    body = "欢迎来到手记。这里适合写自由文字、留下照片和文件，不必像每日记录那样填表。\n\n这条是示例，可以删除。",
                    createdAt = now - 86_400_000,
                    updatedAt = now - 86_400_000,
                    isExample = true
                )
            )
            dao.insertEntry(
                JournalEntryEntity(
                    title = "示例 · 一个待继续的想法",
                    body = "把想到的一半先放在这里。以后可以回来补充，也可以只保留这一刻。",
                    createdAt = now - 172_800_000,
                    updatedAt = now - 172_800_000,
                    isExample = true
                )
            )
        }
        prefs.setJournalExamplesSeeded(true)
    }
}
