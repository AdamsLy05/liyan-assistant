/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.ActivityEventDao
import com.myai.afterimage.data.db.ActivityEventEntity
import com.myai.afterimage.data.db.ConversationDao
import com.myai.afterimage.data.db.CountdownDao
import com.myai.afterimage.data.db.DailyRecordDao
import com.myai.afterimage.data.db.InboxDao
import com.myai.afterimage.data.db.InboxItemEntity
import com.myai.afterimage.data.db.MessageDao
import com.myai.afterimage.data.db.StudioExtensionDao
import com.myai.afterimage.data.db.StudioExtensionEntity
import com.myai.afterimage.data.db.StudioSearchHit
import com.myai.afterimage.domain.studio.BuiltinExtensions
import com.myai.afterimage.domain.studio.ExtensionKind
import com.myai.afterimage.domain.studio.ExtensionManifest
import com.myai.afterimage.domain.studio.ExtensionManifestValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * LY Studio 的本地扩展与信息层。
 *
 * 这里是 UI 与 Room 之间的稳定边界：界面不直接访问 DAO；凭证只经 SecureKeyStore。
 */
class StudioRepository(
    private val inboxDao: InboxDao,
    private val extensionDao: StudioExtensionDao,
    private val activityDao: ActivityEventDao,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
    private val recordDao: DailyRecordDao,
    private val countdownDao: CountdownDao,
    private val keys: SecureKeyStore
) {
    suspend fun ensureBuiltins() = withContext(Dispatchers.IO) {
        BuiltinExtensions.all.forEach { manifest ->
            if (extensionDao.byId(manifest.id) == null) {
                extensionDao.upsert(
                    StudioExtensionEntity(
                        id = manifest.id,
                        kind = manifest.kind.name,
                        name = manifest.name,
                        version = manifest.version,
                        author = manifest.author,
                        description = manifest.description,
                        manifestJson = manifest.toJson(),
                        enabled = false
                    )
                )
            }
        }
    }

    suspend fun extensions(): List<StudioExtensionEntity> = withContext(Dispatchers.IO) {
        stableExtensions(extensionDao.all())
    }

    suspend fun enabledExtensions(): List<StudioExtensionEntity> = withContext(Dispatchers.IO) {
        stableExtensions(extensionDao.all()).filter { it.enabled }
    }

    private fun stableExtensions(list: List<StudioExtensionEntity>): List<StudioExtensionEntity> {
        val builtinOrder = BuiltinExtensions.all.map { it.id }
        return list.sortedWith(
            compareBy<StudioExtensionEntity> {
                builtinOrder.indexOf(it.id).takeIf { index -> index >= 0 } ?: 100
            }.thenByDescending { it.updatedAt }.thenBy { it.id }
        )
    }

    suspend fun install(rawManifest: String, enable: Boolean = false, credential: String? = null):
        Result<StudioExtensionEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val manifest = ExtensionManifest.parse(rawManifest).getOrThrow()
            ExtensionManifestValidator.validate(manifest)?.let { error(it) }
            val existing = extensionDao.byId(manifest.id)
            if (existing != null && compareVersion(manifest.version, existing.version) < 0) {
                error("新版本 ${manifest.version} 低于已安装的 ${existing.version}")
            }
            if (manifest.tool.auth == "bearer" && credential.isNullOrBlank() && !keys.has(credentialId(manifest.id))) {
                error("该扩展使用 Bearer 认证，请填写 Token")
            }
            if (!credential.isNullOrBlank() && !keys.put(credentialId(manifest.id), credential)) {
                error("Token 未写入 Android Keystore")
            }
            val entity = StudioExtensionEntity(
                id = manifest.id,
                kind = manifest.kind.name,
                name = manifest.name,
                version = manifest.version,
                author = manifest.author,
                description = manifest.description,
                manifestJson = rawManifest,
                enabled = enable,
                installedAt = existing?.installedAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                lastError = null
            )
            extensionDao.upsert(entity)
            recordActivity(
                module = "plugin",
                action = if (existing == null) "install" else "update",
                summary = "${manifest.name} ${manifest.version}",
                riskLevel = "WRITE",
                ok = true
            )
            entity
        }
    }

    suspend fun setExtensionEnabled(id: String, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val ext = extensionDao.byId(id) ?: return@withContext false
        extensionDao.setEnabled(id, enabled)
        recordActivity(
            module = if (ext.kind == ExtensionKind.CONNECTOR.name) "connector" else "plugin",
            action = if (enabled) "enable" else "disable",
            summary = ext.name,
            riskLevel = "WRITE",
            ok = true
        )
        true
    }

    suspend fun deleteExtension(id: String): Boolean = withContext(Dispatchers.IO) {
        val ext = extensionDao.byId(id) ?: return@withContext false
        extensionDao.delete(id)
        keys.remove(credentialId(id))
        recordActivity(
            module = if (ext.kind == ExtensionKind.CONNECTOR.name) "connector" else "plugin",
            action = "delete",
            summary = ext.name,
            riskLevel = "WRITE",
            ok = true
        )
        true
    }

    suspend fun setExtensionError(id: String, error: String?) = withContext(Dispatchers.IO) {
        extensionDao.setError(id, error?.take(160))
    }

    fun credential(extensionId: String): String? = keys.get(credentialId(extensionId))

    suspend fun addInbox(
        title: String,
        content: String,
        kind: String = autoKind(content),
        source: String = "manual"
    ): Long = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().ifBlank { content.trim().lineSequence().firstOrNull().orEmpty().take(48) }
        require(cleanTitle.isNotBlank()) { "标题和内容不能同时为空" }
        require(content.length <= MAX_INBOX_CHARS) { "单条内容不能超过 ${MAX_INBOX_CHARS / 1000}K 字符" }
        val now = System.currentTimeMillis()
        val id = inboxDao.insert(
            InboxItemEntity(
                kind = kind,
                title = cleanTitle.take(120),
                content = content.trim(),
                source = source,
                createdAt = now,
                updatedAt = now
            )
        )
        recordActivity("inbox", "capture", cleanTitle.take(80), "WRITE", true)
        id
    }

    suspend fun inbox(limit: Int = 200): List<InboxItemEntity> = withContext(Dispatchers.IO) {
        inboxDao.recent(limit)
    }

    suspend fun updateInbox(item: InboxItemEntity) = withContext(Dispatchers.IO) {
        inboxDao.update(item.copy(updatedAt = System.currentTimeMillis()))
        recordActivity("inbox", "update", item.title.take(80), "WRITE", true)
    }

    suspend fun deleteInbox(item: InboxItemEntity) = withContext(Dispatchers.IO) {
        inboxDao.delete(item.id)
        recordActivity("inbox", "delete", item.title.take(80), "WRITE", true)
    }

    suspend fun activity(limit: Int = 300): List<ActivityEventEntity> = withContext(Dispatchers.IO) {
        activityDao.recent(limit)
    }

    suspend fun recordActivity(
        module: String,
        action: String,
        summary: String,
        riskLevel: String = "READ",
        ok: Boolean = true
    ) = withContext(Dispatchers.IO) {
        activityDao.insert(
            ActivityEventEntity(
                module = module.take(32),
                action = action.take(48),
                summary = redactSummary(summary),
                riskLevel = riskLevel,
                ok = ok
            )
        )
    }

    suspend fun clearActivity(days: Int? = null): Int = withContext(Dispatchers.IO) {
        if (days == null) activityDao.clearAll()
        else activityDao.deleteBefore(System.currentTimeMillis() - days.coerceAtLeast(0) * DAY_MS)
    }

    suspend fun restoreInbox(items: List<InboxItemEntity>): Int = withContext(Dispatchers.IO) {
        var count = 0
        items.forEach { item ->
            runCatching {
                inboxDao.insert(item.copy(id = 0))
                count++
            }
        }
        count
    }

    suspend fun restoreExtensions(items: List<StudioExtensionEntity>): Int = withContext(Dispatchers.IO) {
        var count = 0
        items.forEach { ext ->
            runCatching {
                val manifest = ExtensionManifest.parse(ext.manifestJson).getOrThrow()
                ExtensionManifestValidator.validate(manifest)?.let { error(it) }
                extensionDao.upsert(ext.copy(enabled = false, lastError = null))
                count++
            }
        }
        count
    }

    suspend fun restoreActivity(items: List<ActivityEventEntity>): Int = withContext(Dispatchers.IO) {
        var count = 0
        items.forEach { event ->
            runCatching {
                activityDao.insert(event.copy(id = 0))
                count++
            }
        }
        count
    }

    /**
     * Universal Search：跨本地模块返回统一结果。
     *
     * 使用参数绑定查询；各模块独立失败不会拖垮整次搜索。
     */
    suspend fun search(rawQuery: String, limit: Int = 30): List<StudioSearchHit> =
        withContext(Dispatchers.IO) {
            val query = rawQuery.trim()
            if (query.length < 1) return@withContext emptyList()
            val cap = limit.coerceIn(1, 60)
            val out = mutableListOf<StudioSearchHit>()

            runCatching {
                conversationDao.search(query, 8).forEach {
                    out += StudioSearchHit(
                        module = "conversation",
                        title = it.title,
                        snippet = "对话标题匹配",
                        route = "chat",
                        ref = it.id.toString(),
                        createdAt = it.updatedAt
                    )
                }
            }
            runCatching {
                messageDao.search(query, 8).forEach {
                    out += StudioSearchHit(
                        module = "message",
                        title = it.conversationTitle,
                        snippet = snippetAround(it.content, query),
                        route = "chat",
                        ref = it.conversationId.toString(),
                        createdAt = it.createdAt
                    )
                }
            }
            runCatching {
                recordDao.search(query, 8).forEach {
                    out += StudioSearchHit(
                        module = "record",
                        title = it.date,
                        snippet = snippetAround(it.note ?: it.quickNote.orEmpty(), query),
                        route = "record-edit|${it.date}",
                        ref = it.date,
                        createdAt = it.updatedAt
                    )
                }
            }
            runCatching {
                inboxDao.search(query, 8).forEach {
                    out += StudioSearchHit(
                        module = "inbox",
                        title = it.title,
                        snippet = snippetAround(it.content, query),
                        route = "inbox",
                        ref = it.id.toString(),
                        createdAt = it.createdAt
                    )
                }
            }
            runCatching {
                countdownDao.search(query, 5).forEach {
                    out += StudioSearchHit(
                        module = "countdown",
                        title = it.title,
                        snippet = "${it.date} ${it.note.orEmpty()}".trim(),
                        route = "countdown",
                        ref = it.id.toString(),
                        createdAt = it.createdAt
                    )
                }
            }
            runCatching {
                extensionDao.search(query, 8).forEach {
                    out += StudioSearchHit(
                        module = if (it.kind == ExtensionKind.CONNECTOR.name) "connector" else "plugin",
                        title = it.name,
                        snippet = it.description,
                        route = if (it.kind == ExtensionKind.CONNECTOR.name) "connectors" else "plugins",
                        ref = it.id,
                        createdAt = it.updatedAt
                    )
                }
            }
            out.sortedByDescending { it.createdAt }.take(cap)
        }

    private fun credentialId(extensionId: String): String = "studio_$extensionId"

    private fun autoKind(content: String): String =
        if (content.trim().startsWith("http://") || content.trim().startsWith("https://")) "link" else "text"

    private fun redactSummary(raw: String): String = raw
        .replace(Regex("""(?i)(bearer\s+)[A-Za-z0-9._~+/=-]+"""), "$1[REDACTED]")
        .replace(Regex("""(?i)(api[_-]?key|token|password)\s*[:=]\s*\S+"""), "$1=[REDACTED]")
        .replace('\n', ' ')
        .take(180)

    private fun snippetAround(text: String, query: String): String {
        if (text.isBlank()) return "无附加文本"
        val index = text.indexOf(query, ignoreCase = true)
        val start = (index - 28).coerceAtLeast(0)
        return text.substring(start, minOf(text.length, start + 120)).replace('\n', ' ')
    }

    private fun compareVersion(a: String, b: String): Int {
        val aa = a.split('.').map(String::toInt)
        val bb = b.split('.').map(String::toInt)
        for (i in 0..2) {
            val diff = aa[i].compareTo(bb[i])
            if (diff != 0) return diff
        }
        return 0
    }

    private companion object {
        const val MAX_INBOX_CHARS = 200_000
        const val DAY_MS = 24L * 60L * 60L * 1000L
    }
}
