/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 会话。
 *
 * 【为什么 title 存在表里而不是每次从首条消息截取】
 * 用户会手动改名（P1 起长按可改），一旦允许手改，就不能再"永远等于首条消息"，
 * 必须落一个独立字段。首条消息只用于**首次自动命名**。
 */
@Entity(tableName = "conversation")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** 会话创建时用的厂商配置 id；切厂商不追溯旧会话，历史消息保持原样 */
    val providerId: String,
    val model: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** 置顶排序用，P1 先都写 0 */
    val pinnedAt: Long = 0
)

/**
 * 消息。
 *
 * status 用字符串而不是枚举：Room 存枚举要写 TypeConverter，而这里只有三种值，
 * 存 `"ok" / "streaming" / "error"` 更好排查（真机导库时肉眼可读）。
 */
@Entity(
    tableName = "message",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    /** "user" / "assistant" / "system" */
    val role: String,
    val content: String,
    /** 用户附件快照；文本附件保存解码文本，图像/可读二进制保存 base64。 */
    val attachmentsJson: String = "",
    /** 思考链：只用于展示，不回传给模型（P1 默认关思考，留字段给 P2） */
    val reasoning: String? = null,
    val createdAt: Long,
    val status: String = "ok",
    /** 失败时的错误码（HTTP 或本地约定：-1 网络、-2 超时） */
    val errorCode: Int? = null,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0
)

/**
 * 厂商配置。
 *
 * key 不在这里 —— 只存一个 `keyRef`（SecureKeyStore 里的条目名）。
 * 这样导出的数据库文件里永远没有明文密钥。
 */
@Entity(tableName = "provider_config")
data class ProviderConfigEntity(
    @PrimaryKey val id: String,
    /** 预设 id：deepseek / openai / kimi / qwen / zhipu / openrouter / ollama / anthropic / gemini / custom */
    val preset: String,
    val label: String,
    val baseUrl: String,
    val model: String,
    val keyRef: String,
    val enabled: Boolean = true,
    val createdAt: Long = 0
)

/**
 * 每日记录（P3 迁入）。
 *
 * 【为什么字段比旧版少】旧版 DailyRecord 有 30 多个字段，其中一半是"自动采集"
 * （手机使用时长、通知条数、步数）。P3 只迁入**用户亲手填的**那部分，
 * 自动采集等 P4 拿到系统权限再说。少而准，比全而空好。
 *
 * date 用 ISO 字符串（yyyy-MM-dd）作主键：一天一条，天然幂等，
 * 重复导入同一天只会覆盖，不会产生两条。
 */
@Entity(tableName = "daily_record")
data class DailyRecordEntity(
    @PrimaryKey val date: String,

    // ---- 睡眠与状态 ----
    val sleepHours: Double? = null,
    val sleepBed: String? = null,
    val sleepWake: String? = null,
    val sleepQuality: Int? = null,
    val mood: Int? = null,
    val moodWord: String? = null,
    val energy: Int? = null,
    val energyBest: String? = null,
    val energyWorst: String? = null,
    val body: String? = null,

    // ---- 行为流水 ----
    val timeline: String? = null,
    val done: String? = null,
    val delay: String? = null,
    val diet: String? = null,
    val sport: String? = null,

    // ---- 资源与环境 ----
    val expense: Double? = null,
    val expenseDetail: String? = null,
    val phoneHours: Double? = null,
    val phoneTop: String? = null,
    val phoneUnlock: Int? = null,
    val steps: Int? = null,
    val sportMin: Int? = null,
    val interact: String? = null,
    val info: String? = null,
    val weather: String? = null,

    // ---- 情绪与反思 ----
    val emotionPeak: String? = null,
    val redo: String? = null,

    // ---- 思考题 ----
    val thinkId: String? = null,
    val thinkKind: String? = null,
    val thinkDim: String? = null,
    val thinkText: String? = null,
    val thinkAnswer: String? = null,

    // ---- 文本与配图 ----
    val note: String? = null,
    /** 配图文件名 JSON 数组，文件在 filesDir/photos/ */
    val photos: String? = null,

    // ---- 元信息 ----
    @ColumnInfo(defaultValue = "draft")
    val status: String = "draft",
    @ColumnInfo(defaultValue = "0")
    val quick: Boolean = false,
    val quickNote: String? = null,
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = 0,

    /** 旧备份里的整条原样 JSON：迁不准的字段先留着，不丢数据 */
    val rawJson: String? = null,
    @ColumnInfo(defaultValue = "0")
    val importedAt: Long = 0
) {
    /** 这一条算不算"有内容"（决定它会不会出现在列表里） */
    fun hasContent(): Boolean = mood != null || sleepHours != null || expense != null ||
        !note.isNullOrBlank() || !done.isNullOrBlank() || !timeline.isNullOrBlank() ||
        !quickNote.isNullOrBlank() || !diet.isNullOrBlank() || !sport.isNullOrBlank()

    companion object {
        const val STATUS_DRAFT = "draft"
        const val STATUS_DONE = "done"
    }
}

/**
 * 工具调用审计。
 *
 * 每次模型请求的"动作"都落一条：谁（哪次会话）、做了什么、参数、结果、是否用户确认。
 * 自用场景也要这张表 —— 出问题时这是唯一能还原"它到底动了什么"的证据。
 */
@Entity(tableName = "tool_audit", indices = [Index("conversationId")])
data class ToolAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val toolName: String,
    val argsJson: String,
    val resultSummary: String,
    val riskLevel: String,
    val confirmed: Boolean,
    val ok: Boolean,
    val createdAt: Long
)

/**
 * 倒数日（P5 迁入）。
 *
 * `date` 存 ISO 字符串，全部计算在读取时做（不存"还剩几天"，否则第二天就错了）。
 */
@Entity(tableName = "countdown")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val date: String,
    /** 1 = 每年重复（生日这类），0 = 一次性 */
    val yearly: Int = 0,
    val note: String? = null,
    val createdAt: Long = 0
)

/**
 * 收藏集（时光回忆）。
 *
 * 与旧版一致：不存封面、不存条数，都从 [MemItemEntity] 现算 ——
 * 存冗余列就得在每次增删后同步，早晚有一处忘记，界面上出现
 * "写着 12 张、点进去 11 张"这种最伤信任的错。
 */
@Entity(tableName = "mem_collection")
data class MemCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** 最近一次被改动（加图 / 改名）的时间，列表按它倒序 */
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 收藏集里的一张照片。
 *
 * 【为什么存 uri 而不是自增 id】新版没有 media_assets 索引表（直接查 MediaStore），
 * `content://media/.../123` 里的 id 就是照片在系统相册里的稳定身份；
 * 照片被删了这里会有悬空行，展示时查不到就跳过，不做级联删除 ——
 * 用户重新拍/恢复之后它又能对上。
 */
@Entity(
    tableName = "mem_item",
    primaryKeys = ["collectionId", "uri"],
    indices = [Index("collectionId")]
)
data class MemItemEntity(
    val collectionId: Long,
    val uri: String,
    val name: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

/**
 * 洞察历史快照（v7 新增）。
 *
 * 【为什么要把算出来的东西存下来】
 * 洞察卡是**当场算**的：`Insights.weekly` 拿当前库里的记录现推，所以用户回头翻"上周那张卡"
 * 时看到的其实是"按今天的记录重算一遍的上周"。记录一旦补写/修改/删除，历史结论就跟着变，
 * 甚至同一天翻两次能看到两条不同的"上周花了多少"。
 * 快照表把**当周结论冻结一次**：weekKey 不变，内容就不再变。
 *
 * 【为什么是 payloadJson 一列，而不是每张卡一个表】
 * 卡片的种类（现在 8 种 key）、字段（title/body/tone）都还在长。给每种卡建列，
 * 每次加一种卡就是一次数据库迁移；存 JSON 数组则只动 domain 层的序列化。
 * 代价是没法对卡片内容做 SQL 查询 —— 但这里唯一的查询维度是"哪一周"，weekKey 已经覆盖。
 * 所以这一列是 TEXT 而不是 blob：出问题时能直接在设备导出的库里用肉眼读。
 *
 * 【为什么 recordCount 要冗余一列】
 * 列表页要显示"那周记了 3 天"，若只存 JSON 就得每周都解析一遍 JSON 才能画一行；
 * 存成整型列之后列表可以直接读，且它（当天记录条数）是快照的**可信度标注**：
 * payloadJson 与它不一致，说明这份快照是拿不完整的数据算的。
 *
 * 【privacy】payloadJson 里是本地生成的文案（含用户自己填的支出摘要这类内容），
 * 只落本地库、不出设备、不进日志（09 §2 / §6）。
 */
@Entity(
    tableName = "insight_snapshot",
    indices = [Index(value = ["weekKey"], unique = true)]
)
data class InsightSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    /**
     * ISO-8601 周键，形如 `"2026-W49"`（年-周，周为零填充两位）。
     *
     * 【必须是这个形状】`recent` 按 `weekKey` 排序、`deleteBefore` 按它比大小，
     * 靠的正是"四年四位零填充 + 两位零填充"让**字符串序等于时间序**。
     * 生成请一律走 `domain/WeekKey.of(date)`，不要手拼。
     */
    val weekKey: String,

    /** 这一周是哪一刻算出来的（毫秒）。重算覆盖时刷新，方便判断快照新旧 */
    val createdAt: Long = System.currentTimeMillis(),

    /** 当周洞察卡的 JSON 数组，如 `[{"title":"…","detail":"…","kind":"…","level":"…"}]` */
    val payloadJson: String,

    /** 算这份快照时该周有几天记录（列表直接显示，也用于判断快照是否基于不完整数据） */
    val recordCount: Int = 0
)

/**
 * LY Studio 统一信息收件箱。
 *
 * 先收下、后整理：内容只保存在本地 Room，不因分类而丢失。
 * kind 用可读字符串（text/link/file/image/conversation/todo），便于导库和迁移排查。
 */
@Entity(
    tableName = "inbox_item",
    indices = [Index("createdAt"), Index("archived"), Index("kind")]
)
data class InboxItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String = "text",
    val title: String,
    val content: String,
    val source: String = "manual",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val archived: Boolean = false,
    val pinned: Boolean = false
)

/**
 * 声明式扩展清单。
 *
 * 不在 Android 上动态加载任意 Kotlin/DEX。插件与连接器都以经过校验的 JSON Manifest
 * 描述能力，执行器只支持受控的本地摘要和 HTTPS HTTP-JSON 调用。
 */
@Entity(
    tableName = "studio_extension",
    indices = [Index("kind"), Index("enabled"), Index("updatedAt")]
)
data class StudioExtensionEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val manifestJson: String,
    val enabled: Boolean = false,
    val installedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastError: String? = null,
    val source: String = "local",
    val apiVersion: Int = 1,
    val manifestVersion: Int = 1,
    val toolCount: Int = 1
)

/**
 * 跨模块活动日志。
 *
 * 与 tool_audit 的分工：
 *  - tool_audit：AI 工具调用的详细证据（参数、确认、结果）；
 *  - activity_event：插件/连接器/收件箱/备份等产品动作的统一时间线。
 *
 * summary 必须由代码写入脱敏后的短句，不保存用户正文或凭证。
 */
@Entity(
    tableName = "activity_event",
    indices = [Index("createdAt"), Index("module")]
)
data class ActivityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val module: String,
    val action: String,
    val summary: String,
    val riskLevel: String = "READ",
    val ok: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

/** 全局搜索的跨表结果；route 指向可打开的目的地，ref 是该模块内的业务主键。 */
data class StudioSearchHit(
    val module: String,
    val title: String,
    val snippet: String,
    val route: String,
    val ref: String,
    val createdAt: Long
)

data class ConversationSearchRow(
    val id: Long,
    val title: String,
    val updatedAt: Long
)

data class MessageSearchRow(
    val conversationId: Long,
    val conversationTitle: String,
    val content: String,
    val createdAt: Long
)

data class RecordSearchRow(
    val date: String,
    val note: String?,
    val quickNote: String?,
    val updatedAt: Long
)

data class CountdownSearchRow(
    val id: Long,
    val title: String,
    val date: String,
    val note: String?,
    val createdAt: Long
)

/**
 * 自由手记与结构化每日记录刻意分开：
 * 每日记录是一天一条的可统计状态，手记是可随时新增、带附件的持续写作。
 */
@Entity(
    tableName = "journal_entry",
    indices = [Index("updatedAt"), Index("pinned"), Index("isExample")]
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val body: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val draft: Boolean = false,
    val isExample: Boolean = false,
    val deleted: Boolean = false
)

@Entity(
    tableName = "journal_attachment",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("entryId")]
)
data class JournalAttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: Long,
    val uri: String,
    val name: String,
    val mimeType: String,
    val size: Long,
    val kind: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 自定义助手是“提示词 + 工具范围 + Skill 范围 + 默认模型”的配置组合，
 * 不是可执行插件。
 */
@Entity(tableName = "assistant_profile", indices = [Index("updatedAt")])
data class AssistantProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val icon: String = "spark",
    val systemPrompt: String,
    val toolAllowlistJson: String = "[]",
    val skillAllowlistJson: String = "[]",
    val defaultProviderId: String? = null,
    val defaultModel: String? = null,
    val builtin: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
