/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {

    @Query("SELECT * FROM conversation ORDER BY pinnedAt DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversation WHERE id = :id")
    suspend fun byId(id: Long): ConversationEntity?

    @Query("SELECT * FROM conversation ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(): ConversationEntity?

    @Insert
    suspend fun insert(c: ConversationEntity): Long

    @Update
    suspend fun update(c: ConversationEntity)

    @Query("UPDATE conversation SET title = :title, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, title: String, now: Long)

    @Query("UPDATE conversation SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("DELETE FROM conversation WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        "SELECT id, title, updatedAt FROM conversation WHERE title LIKE '%' || :query || '%' " +
            "ORDER BY updatedAt DESC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<ConversationSearchRow>
}

@Dao
interface MessageDao {

    @Query("SELECT * FROM message WHERE conversationId = :convId ORDER BY id ASC")
    fun observeByConversation(convId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM message WHERE conversationId = :convId ORDER BY id DESC LIMIT :limit")
    suspend fun recent(convId: Long, limit: Int): List<MessageEntity>

    @Insert
    suspend fun insert(m: MessageEntity): Long

    @Query("UPDATE message SET content = :content, reasoning = :reasoning, status = :status, errorCode = :errorCode, promptTokens = :pt, completionTokens = :ct WHERE id = :id")
    suspend fun updateContent(
        id: Long,
        content: String,
        reasoning: String?,
        status: String,
        errorCode: Int?,
        pt: Int,
        ct: Int
    )

    @Query("DELETE FROM message WHERE conversationId = :convId")
    suspend fun deleteByConversation(convId: Long)

    @Query("DELETE FROM message WHERE id = :id")
    suspend fun deleteById(id: Long)

    /**
     * 删掉这条及其之后的全部消息（「编辑并重发」用）。
     *
     * 语义是"从这条开始重来"：改的是这条提问，它之后的所有往来都不再成立 ——
     * 留着会让模型看到一份自相矛盾的历史。
     */
    @Query("DELETE FROM message WHERE conversationId = :convId AND id >= :id")
    suspend fun deleteFrom(convId: Long, id: Long)

    @Query("SELECT * FROM message WHERE conversationId = :convId ORDER BY id DESC LIMIT 1")
    suspend fun last(convId: Long): MessageEntity?

    @Query("SELECT COUNT(*) FROM message WHERE conversationId = :convId")
    suspend fun count(convId: Long): Int

    @Query(
        "SELECT m.conversationId AS conversationId, c.title AS conversationTitle, " +
            "m.content AS content, m.createdAt AS createdAt " +
            "FROM message m JOIN conversation c ON c.id = m.conversationId " +
            "WHERE m.content LIKE '%' || :query || '%' ORDER BY m.createdAt DESC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<MessageSearchRow>
}

@Dao
interface ProviderDao {

    @Query("SELECT * FROM provider_config ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<ProviderConfigEntity>>

    @Query("SELECT * FROM provider_config ORDER BY createdAt ASC")
    suspend fun all(): List<ProviderConfigEntity>

    @Query("SELECT * FROM provider_config WHERE id = :id")
    suspend fun byId(id: String): ProviderConfigEntity?

    /**
     * 【必须是 REPLACE】编辑已有配置时 id 不变，用裸 @Insert 会撞主键，
     * 直接抛 SQLiteConstraintException 崩在主线程之外 —— 真机 crash buffer 里
     * 抓到过 `UNIQUE constraint failed: provider_config.id`。
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: ProviderConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceAll(list: List<ProviderConfigEntity>)

    @Query("DELETE FROM provider_config WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface DailyRecordDao {

    @Query("SELECT * FROM daily_record ORDER BY date DESC")
    fun observeAll(): Flow<List<DailyRecordEntity>>

    @Query("SELECT * FROM daily_record ORDER BY date DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<DailyRecordEntity>

    @Query("SELECT * FROM daily_record WHERE date >= :from AND date <= :to ORDER BY date ASC")
    suspend fun between(from: String, to: String): List<DailyRecordEntity>

    @Query("SELECT * FROM daily_record WHERE date = :date")
    suspend fun byDate(date: String): DailyRecordEntity?

    @Query("SELECT COUNT(*) FROM daily_record")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(r: DailyRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<DailyRecordEntity>)

    @Query("DELETE FROM daily_record WHERE date = :date")
    suspend fun delete(date: String)

    @Query(
        "SELECT date, note, quickNote, updatedAt FROM daily_record " +
            "WHERE note LIKE '%' || :query || '%' OR quickNote LIKE '%' || :query || '%' " +
            "ORDER BY date DESC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<RecordSearchRow>
}

@Dao
interface ToolAuditDao {
    @Insert
    suspend fun insert(a: ToolAuditEntity)

    @Query("SELECT * FROM tool_audit ORDER BY id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<ToolAuditEntity>

    /**
     * 清空整张审计表（09 §7.3：删除能力必须由用户显式触发，代码里不得自动调用）。
     *
     * 返回删除条数，供界面反馈真实结果 —— 不能"点了就当删了"。
     */
    @Query("DELETE FROM tool_audit")
    suspend fun clearAll(): Int

    /** 只保留 `createdAt >= cutoff` 的记录；返回删除条数。 */
    @Query("DELETE FROM tool_audit WHERE createdAt < :cutoff")
    suspend fun deleteBefore(cutoff: Long): Int
}

@Dao
interface CountdownDao {
    @Query("SELECT * FROM countdown ORDER BY date ASC")
    fun observeAll(): Flow<List<CountdownEntity>>

    @Query("SELECT * FROM countdown ORDER BY date ASC")
    suspend fun all(): List<CountdownEntity>

    @Insert
    suspend fun insert(c: CountdownEntity): Long

    @Query("DELETE FROM countdown WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        "SELECT id, title, date, note, createdAt FROM countdown " +
            "WHERE title LIKE '%' || :query || '%' OR note LIKE '%' || :query || '%' " +
            "ORDER BY date ASC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<CountdownSearchRow>
}

/**
 * 收藏集（时光回忆）。
 *
 * 条数用子查询现算，不存冗余列 —— 旧版定过这条：存了就要在增删后同步，
 * 早晚有一处忘记，界面上出现"写着 12 张、点进去 11 张"最伤信任。
 */
@Dao
interface MemCollectionDao {

    @Query("SELECT * FROM mem_collection ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MemCollectionEntity>>

    @Query("SELECT * FROM mem_collection ORDER BY updatedAt DESC")
    suspend fun all(): List<MemCollectionEntity>

    @Query("SELECT COUNT(*) FROM mem_item WHERE collectionId = :id")
    suspend fun countOf(id: Long): Int

    @Query("SELECT * FROM mem_item WHERE collectionId = :id ORDER BY addedAt DESC")
    fun observeItems(id: Long): Flow<List<MemItemEntity>>

    @Insert
    suspend fun insertCollection(c: MemCollectionEntity): Long

    @Query("UPDATE mem_collection SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, name: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM mem_collection WHERE id = :id")
    suspend fun deleteCollection(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItem(item: MemItemEntity): Long

    @Query("DELETE FROM mem_item WHERE collectionId = :id AND uri = :uri")
    suspend fun removeItem(id: Long, uri: String)

    @Query("SELECT COUNT(*) FROM mem_item WHERE collectionId = :id AND uri = :uri")
    suspend fun contains(id: Long, uri: String): Int

    @Query("UPDATE mem_collection SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long = System.currentTimeMillis())
}

/**
 * 洞察历史快照（v7）。
 *
 * 【为什么 upsertByWeek 用 REPLACE 而不是先查再改】
 * 一周只允许一条（`weekKey` 唯一索引已经保证了这一点）。REPLACE 让"重算当周快照"
 * 变成一条原子语句，不会出现"查完发现没有 → 并发插入两条"的窗口。
 * 代价：命中的是索引不是主键，SQLite 的做法是**先删旧行再插新行**，所以覆盖后 id 会变。
 * 这对快照无害 —— 外部一律按 weekKey 找行，从不缓存 id。
 *
 * 【为什么 deleteBefore 比的是 weekKey 而不是 createdAt】
 * 清理的口径是"只留最近 N 周"，周是业务单位；按 createdAt 删会把"补算的老周快照"
 * 一起清掉（它的 createdAt 是今天）。前提是 weekKey 由 `WeekKey.of` 生成：
 * 四位年 + 两位周零填充，字符串序才等于时间序。
 */
@Dao
interface InsightSnapshotDao {

    /** 按周写入/覆盖；返回新行 id，失败由 Room 抛异常（仓库层负责转成 false） */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertByWeek(snapshot: InsightSnapshotEntity): Long

    @Query("SELECT * FROM insight_snapshot WHERE weekKey = :weekKey LIMIT 1")
    suspend fun byWeek(weekKey: String): InsightSnapshotEntity?

    /** 最近 [limit] 周，新的在前 */
    @Query("SELECT * FROM insight_snapshot ORDER BY weekKey DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<InsightSnapshotEntity>

    /** 删掉早于 [weekKey] 的快照，返回删除条数（供界面反馈真实结果，不"点了就当删了"） */
    @Query("DELETE FROM insight_snapshot WHERE weekKey < :weekKey")
    suspend fun deleteBefore(weekKey: String): Int
}

@Dao
interface InboxDao {
    @Query("SELECT * FROM inbox_item ORDER BY pinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<InboxItemEntity>>

    @Query("SELECT * FROM inbox_item ORDER BY pinned DESC, createdAt DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<InboxItemEntity>

    @Query(
        "SELECT * FROM inbox_item WHERE archived = 0 AND " +
            "(title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%') " +
            "ORDER BY pinned DESC, createdAt DESC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<InboxItemEntity>

    @Insert
    suspend fun insert(item: InboxItemEntity): Long

    @Update
    suspend fun update(item: InboxItemEntity)

    @Query("DELETE FROM inbox_item WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface StudioExtensionDao {
    @Query("SELECT * FROM studio_extension ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<StudioExtensionEntity>>

    @Query("SELECT * FROM studio_extension ORDER BY updatedAt DESC")
    suspend fun all(): List<StudioExtensionEntity>

    @Query("SELECT * FROM studio_extension WHERE id = :id")
    suspend fun byId(id: String): StudioExtensionEntity?

    @Query(
        "SELECT * FROM studio_extension WHERE name LIKE '%' || :query || '%' " +
            "OR description LIKE '%' || :query || '%' ORDER BY updatedAt DESC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<StudioExtensionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(extension: StudioExtensionEntity)

    @Query("UPDATE studio_extension SET enabled = :enabled, updatedAt = :now, lastError = NULL WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE studio_extension SET lastError = :error, updatedAt = :now WHERE id = :id")
    suspend fun setError(id: String, error: String?, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM studio_extension WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ActivityEventDao {
    @Query("SELECT * FROM activity_event ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<ActivityEventEntity>

    @Insert
    suspend fun insert(event: ActivityEventEntity)

    @Query("DELETE FROM activity_event")
    suspend fun clearAll(): Int

    @Query("DELETE FROM activity_event WHERE createdAt < :cutoff")
    suspend fun deleteBefore(cutoff: Long): Int
}

data class JournalWithAttachmentCount(
    val id: Long,
    val title: String,
    val body: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
    val draft: Boolean,
    val isExample: Boolean,
    val attachmentCount: Int
)

@Dao
interface JournalDao {
    @Query(
        "SELECT j.*, (SELECT COUNT(*) FROM journal_attachment a WHERE a.entryId = j.id) AS attachmentCount " +
            "FROM journal_entry j WHERE j.deleted = 0 ORDER BY j.pinned DESC, j.updatedAt DESC"
    )
    fun observeTimeline(): Flow<List<JournalWithAttachmentCount>>

    @Query(
        "SELECT j.*, (SELECT COUNT(*) FROM journal_attachment a WHERE a.entryId = j.id) AS attachmentCount " +
            "FROM journal_entry j WHERE j.deleted = 0 ORDER BY j.pinned DESC, j.updatedAt DESC"
    )
    suspend fun timeline(): List<JournalWithAttachmentCount>

    @Query("SELECT * FROM journal_entry WHERE id = :id AND deleted = 0")
    suspend fun byId(id: Long): JournalEntryEntity?

    @Query("SELECT * FROM journal_attachment WHERE entryId = :entryId ORDER BY createdAt ASC")
    suspend fun attachments(entryId: Long): List<JournalAttachmentEntity>

    @Query(
        "SELECT j.*, (SELECT COUNT(*) FROM journal_attachment a WHERE a.entryId = j.id) AS attachmentCount " +
            "FROM journal_entry j WHERE j.deleted = 0 AND " +
            "(j.title LIKE '%' || :query || '%' OR j.body LIKE '%' || :query || '%') " +
            "ORDER BY j.pinned DESC, j.updatedAt DESC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<JournalWithAttachmentCount>

    @Insert
    suspend fun insertEntry(entry: JournalEntryEntity): Long

    @Update
    suspend fun updateEntry(entry: JournalEntryEntity)

    @Query("UPDATE journal_entry SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long = System.currentTimeMillis())

    @Insert
    suspend fun insertAttachment(attachment: JournalAttachmentEntity): Long

    @Query("DELETE FROM journal_attachment WHERE id = :id")
    suspend fun deleteAttachment(id: Long)

    @Query("DELETE FROM journal_attachment WHERE entryId = :entryId")
    suspend fun deleteAttachments(entryId: Long)

    @Query("SELECT COUNT(*) FROM journal_entry WHERE isExample = 1 AND deleted = 0")
    suspend fun exampleCount(): Int

    @Query("SELECT * FROM journal_entry WHERE deleted = 0")
    suspend fun allEntries(): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_attachment")
    suspend fun allAttachments(): List<JournalAttachmentEntity>
}

@Dao
interface AssistantProfileDao {
    @Query("SELECT COUNT(*) FROM assistant_profile WHERE builtin = 1")
    suspend fun builtinCount(): Int

    @Query("SELECT * FROM assistant_profile ORDER BY builtin DESC, updatedAt DESC")
    fun observeAll(): Flow<List<AssistantProfileEntity>>

    @Query("SELECT * FROM assistant_profile ORDER BY builtin DESC, updatedAt DESC")
    suspend fun all(): List<AssistantProfileEntity>

    @Query("SELECT * FROM assistant_profile WHERE id = :id")
    suspend fun byId(id: String): AssistantProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: AssistantProfileEntity)

    @Query("DELETE FROM assistant_profile WHERE id = :id AND builtin = 0")
    suspend fun deleteCustom(id: String)
}
