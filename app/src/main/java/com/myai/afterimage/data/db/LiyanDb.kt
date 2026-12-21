/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 本地库 v1 —— 三张表：会话、消息、厂商配置。
 *
 * 【为什么不等 P2 再加表】
 * 会话与消息是聊天功能的基础，越晚建越难迁移；厂商配置虽可以放 DataStore，
 * 但它是"多条同构记录"，用列表语义存更顺，也省一套序列化。
 *
 * 【迁移纪律】从 v1 起就建 MIGRATIONS 常量并登记，**禁止** fallbackToDestructiveMigration ——
 * 那是"升级一次清一次数据"，对个人记录类 App 等于灾难。
 *
 * 【当前的版本史】v2 每日记录 + 工具审计、v3 倒数日、v4 记录补全字段、v5 通知条数、
 * v6 收藏集（mem_collection / mem_item）、v7 洞察历史快照（insight_snapshot）。
 * 七条迁移全部是纯增量（只 CREATE 表 / ALTER 加列），从未删过表、改过旧列。
 *
 * 【exportSchema 从 false 改为 true】（本次唯一的 main 代码改动，为验证目的）
 * 原本关着，代价是 v1–v5 的 schema 从没落盘，`MigrationTestHelper` 缺旧版本 JSON 就用不了。
 * 打开后 KSP 会把当前版本导出到 `app/schemas/`（见 app/build.gradle.kts 的 `ksp { arg(...) }`），
 * **从 v7 起的每次迁移都能用标准工具验证**；v1–v5 已无法回溯，本次迁移验证改用
 * "Room 自己生成的 DDL 造旧库 → 跑全链迁移 → Room schema 校验"（见 data 层 MigrationTest）。
 * 打开它不影响运行时行为，也不改任何表结构。
 */
@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ProviderConfigEntity::class,
        DailyRecordEntity::class,
        ToolAuditEntity::class,
        CountdownEntity::class,
        MemCollectionEntity::class,
        MemItemEntity::class,
        InsightSnapshotEntity::class,
        InboxItemEntity::class,
        StudioExtensionEntity::class,
        ActivityEventEntity::class,
        JournalEntryEntity::class,
        JournalAttachmentEntity::class,
        AssistantProfileEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class LiyanDb : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun providerDao(): ProviderDao
    abstract fun dailyRecordDao(): DailyRecordDao
    abstract fun toolAuditDao(): ToolAuditDao
    abstract fun countdownDao(): CountdownDao
    abstract fun memCollectionDao(): MemCollectionDao
    abstract fun insightSnapshotDao(): InsightSnapshotDao
    abstract fun inboxDao(): InboxDao
    abstract fun studioExtensionDao(): StudioExtensionDao
    abstract fun activityEventDao(): ActivityEventDao
    abstract fun journalDao(): JournalDao
    abstract fun assistantProfileDao(): AssistantProfileDao

    companion object {
        /** 以后每加一版迁移，往这里加一条，不要走破坏性重建 */
        val MIGRATIONS: Array<Migration> =
            arrayOf(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10
            )

        @Volatile
        private var instance: LiyanDb? = null

        fun get(context: Context): LiyanDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LiyanDb::class.java,
                    "liyan_assistant.db"
                ).apply {
                    MIGRATIONS.forEach { addMigrations(it) }
                }.build().also { instance = it }
            }
    }
}

/**
 * v1 → v2：加入每日记录与工具审计。
 *
 * 只建表、不改旧表 —— 已装的 1.1.0 里有会话数据，升级不能丢。
 * 索引名与 Room 生成的规则保持一致（`index_<表>_<列>`），否则 schema 校验会失败。
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `daily_record` (
                `date` TEXT NOT NULL,
                `mood` INTEGER,
                `sleepHours` REAL,
                `energy` INTEGER,
                `expense` REAL,
                `expenseDetail` TEXT,
                `note` TEXT,
                `weather` TEXT,
                `rawJson` TEXT,
                `importedAt` INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(`date`)
            )"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `tool_audit` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `conversationId` INTEGER NOT NULL,
                `toolName` TEXT NOT NULL,
                `argsJson` TEXT NOT NULL,
                `resultSummary` TEXT NOT NULL,
                `riskLevel` TEXT NOT NULL,
                `confirmed` INTEGER NOT NULL,
                `ok` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tool_audit_conversationId` " +
                "ON `tool_audit` (`conversationId`)"
        )
    }
}

/** v2 → v3：加入倒数日 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `countdown` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `date` TEXT NOT NULL,
                `yearly` INTEGER NOT NULL DEFAULT 0,
                `note` TEXT,
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )"""
        )
    }
}

/**
 * v3 → v4：每日记录补回旧版的完整字段。
 *
 * 【为什么现在才补】2.0 之前新版只做"导入旧备份 + 列表"，字段够用；
 * 要从旧版把年轮那年今日、洞察卡、图表页搬过来，就得有对应的列，
 * 否则只能去 rawJson 里翻字符串，统计全废。
 *
 * 纯加列、不改不删：老数据一行不动，新列默认 NULL（`status` 给 'draft'、`quick` 给 0、
 * `updatedAt` 给 0），与实体上的 `@ColumnInfo(defaultValue=…)` 一一对应 ——
 * Room 的 schema 校验会逐字比对默认值，写错一个就会在启动时抛 IllegalStateException。
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val columns = listOf(
            "sleepBed" to "TEXT",
            "sleepWake" to "TEXT",
            "sleepQuality" to "INTEGER",
            "moodWord" to "TEXT",
            "energyBest" to "TEXT",
            "energyWorst" to "TEXT",
            "body" to "TEXT",
            "timeline" to "TEXT",
            "done" to "TEXT",
            "delay" to "TEXT",
            "diet" to "TEXT",
            "sport" to "TEXT",
            "phoneHours" to "REAL",
            "phoneTop" to "TEXT",
            "phoneUnlock" to "INTEGER",
            "steps" to "INTEGER",
            "sportMin" to "INTEGER",
            "interact" to "TEXT",
            "info" to "TEXT",
            "emotionPeak" to "TEXT",
            "redo" to "TEXT",
            "thinkId" to "TEXT",
            "thinkKind" to "TEXT",
            "thinkDim" to "TEXT",
            "thinkText" to "TEXT",
            "thinkAnswer" to "TEXT",
            "photos" to "TEXT",
            "quickNote" to "TEXT"
        )
        columns.forEach { (name, type) ->
            db.execSQL("ALTER TABLE `daily_record` ADD COLUMN `$name` $type")
        }
        db.execSQL("ALTER TABLE `daily_record` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'draft'")
        db.execSQL("ALTER TABLE `daily_record` ADD COLUMN `quick` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `daily_record` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
    }
}

/** v4 → v5：通知条数（自动采集只有这一列，正文从不入库） */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `daily_record` ADD COLUMN `notifyCount` INTEGER")
    }
}

/**
 * v5 → v6：时光回忆的收藏集。
 *
 * 成员表主键是 (collectionId, uri)：同一张照片在一个集里只能出现一次，
 * 天然去重；索引建在 collectionId 上，按集查图走索引。
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `mem_collection` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `mem_item` (
                `collectionId` INTEGER NOT NULL,
                `uri` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `addedAt` INTEGER NOT NULL,
                PRIMARY KEY(`collectionId`, `uri`)
            )"""
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_mem_item_collectionId` ON `mem_item` (`collectionId`)"
        )
    }
}

/**
 * v6 → v7：洞察历史快照。
 *
 * 【纯增量】只 `CREATE TABLE` + `CREATE UNIQUE INDEX`，一条 ALTER 都没有，
 * 旧表（会话/消息/记录/审计/倒计时/收藏集）一个字节不动 —— 09 §4.3「迁移必须保持数据完整性」，
 * 也绝不 destructive：`fallbackToDestructiveMigration` 在这个库里从未出现过，以后也不加。
 *
 * 【为什么 weekKey 用唯一索引来约束，而不是把它设成主键】
 * 表里仍需要一个稳定的整型 id（自增主键、行身份），"一周只有一条"是业务约束，
 * 用 UNIQUE INDEX 表达最贴切；`IF NOT EXISTS` 保证迁移可重入（中途断电重跑不会炸）。
 *
 * 【列必须与实体逐字对齐】Room 迁移完会按实体校验建表语句的列名/类型/非空/主键/索引名。
 * 这里没有 `DEFAULT`，因为 [InsightSnapshotEntity] 上的 Kotlin 默认值（`= 0` 这类）
 * **不会**写成 SQL 默认值 —— 只有 `@ColumnInfo(defaultValue = …)` 才会。多加一个 DEFAULT
 * 就有可能在打开库、校验 schema 时报 "Migration didn't properly handle"。
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `insight_snapshot` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `weekKey` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `payloadJson` TEXT NOT NULL,
                `recordCount` INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_insight_snapshot_weekKey` " +
                "ON `insight_snapshot` (`weekKey`)"
        )
    }
}

/**
 * v7 → v8：LY Studio 基础层。
 *
 * 纯增量：统一收件箱、声明式扩展清单、跨模块活动日志。
 * 不触碰已有会话、记录、审计、收藏与洞察数据。
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `inbox_item` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `kind` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `archived` INTEGER NOT NULL,
                `pinned` INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_inbox_item_createdAt` ON `inbox_item` (`createdAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_inbox_item_archived` ON `inbox_item` (`archived`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_inbox_item_kind` ON `inbox_item` (`kind`)")

        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `studio_extension` (
                `id` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `version` TEXT NOT NULL,
                `author` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `manifestJson` TEXT NOT NULL,
                `enabled` INTEGER NOT NULL,
                `installedAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `lastError` TEXT,
                PRIMARY KEY(`id`)
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_studio_extension_kind` ON `studio_extension` (`kind`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_studio_extension_enabled` ON `studio_extension` (`enabled`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_studio_extension_updatedAt` ON `studio_extension` (`updatedAt`)")

        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `activity_event` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `module` TEXT NOT NULL,
                `action` TEXT NOT NULL,
                `summary` TEXT NOT NULL,
                `riskLevel` TEXT NOT NULL,
                `ok` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_event_createdAt` ON `activity_event` (`createdAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_event_module` ON `activity_event` (`module`)")
    }
}

/**
 * v8 → v9：清理自动采集字段，加入本机资料相关数据边界。
 *
 * notifyCount 不再属于产品数据；通过“新表复制 → 换名”删除该列，
 * 其余 daily_record 字段逐列保留。手记附件与自定义助手只新增表。
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `daily_record_v9` (
                `date` TEXT NOT NULL,
                `sleepHours` REAL,
                `sleepBed` TEXT,
                `sleepWake` TEXT,
                `sleepQuality` INTEGER,
                `mood` INTEGER,
                `moodWord` TEXT,
                `energy` INTEGER,
                `energyBest` TEXT,
                `energyWorst` TEXT,
                `body` TEXT,
                `timeline` TEXT,
                `done` TEXT,
                `delay` TEXT,
                `diet` TEXT,
                `sport` TEXT,
                `expense` REAL,
                `expenseDetail` TEXT,
                `phoneHours` REAL,
                `phoneTop` TEXT,
                `phoneUnlock` INTEGER,
                `steps` INTEGER,
                `sportMin` INTEGER,
                `interact` TEXT,
                `info` TEXT,
                `weather` TEXT,
                `emotionPeak` TEXT,
                `redo` TEXT,
                `thinkId` TEXT,
                `thinkKind` TEXT,
                `thinkDim` TEXT,
                `thinkText` TEXT,
                `thinkAnswer` TEXT,
                `note` TEXT,
                `photos` TEXT,
                `status` TEXT NOT NULL DEFAULT 'draft',
                `quick` INTEGER NOT NULL DEFAULT 0,
                `quickNote` TEXT,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                `rawJson` TEXT,
                `importedAt` INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(`date`)
            )"""
        )
        db.execSQL(
            """INSERT INTO `daily_record_v9` (
                `date`,`sleepHours`,`sleepBed`,`sleepWake`,`sleepQuality`,`mood`,`moodWord`,
                `energy`,`energyBest`,`energyWorst`,`body`,`timeline`,`done`,`delay`,`diet`,`sport`,
                `expense`,`expenseDetail`,`phoneHours`,`phoneTop`,`phoneUnlock`,`steps`,`sportMin`,
                `interact`,`info`,`weather`,`emotionPeak`,`redo`,`thinkId`,`thinkKind`,`thinkDim`,
                `thinkText`,`thinkAnswer`,`note`,`photos`,`status`,`quick`,`quickNote`,`updatedAt`,
                `rawJson`,`importedAt`
            ) SELECT
                `date`,`sleepHours`,`sleepBed`,`sleepWake`,`sleepQuality`,`mood`,`moodWord`,
                `energy`,`energyBest`,`energyWorst`,`body`,`timeline`,`done`,`delay`,`diet`,`sport`,
                `expense`,`expenseDetail`,`phoneHours`,`phoneTop`,`phoneUnlock`,`steps`,`sportMin`,
                `interact`,`info`,`weather`,`emotionPeak`,`redo`,`thinkId`,`thinkKind`,`thinkDim`,
                `thinkText`,`thinkAnswer`,`note`,`photos`,`status`,`quick`,`quickNote`,`updatedAt`,
                `rawJson`,`importedAt`
            FROM `daily_record`"""
        )
        db.execSQL("DROP TABLE `daily_record`")
        db.execSQL("ALTER TABLE `daily_record_v9` RENAME TO `daily_record`")

        db.execSQL("ALTER TABLE `studio_extension` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'local'")
        db.execSQL("ALTER TABLE `studio_extension` ADD COLUMN `apiVersion` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `studio_extension` ADD COLUMN `manifestVersion` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `studio_extension` ADD COLUMN `toolCount` INTEGER NOT NULL DEFAULT 1")

        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `journal_entry` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `body` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `pinned` INTEGER NOT NULL,
                `draft` INTEGER NOT NULL,
                `isExample` INTEGER NOT NULL,
                `deleted` INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entry_updatedAt` ON `journal_entry` (`updatedAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entry_pinned` ON `journal_entry` (`pinned`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entry_isExample` ON `journal_entry` (`isExample`)")

        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `journal_attachment` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `entryId` INTEGER NOT NULL,
                `uri` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `mimeType` TEXT NOT NULL,
                `size` INTEGER NOT NULL,
                `kind` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`entryId`) REFERENCES `journal_entry`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_attachment_entryId` ON `journal_attachment` (`entryId`)")

        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `assistant_profile` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `systemPrompt` TEXT NOT NULL,
                `toolAllowlistJson` TEXT NOT NULL,
                `skillAllowlistJson` TEXT NOT NULL,
                `defaultProviderId` TEXT,
                `defaultModel` TEXT,
                `builtin` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_assistant_profile_updatedAt` ON `assistant_profile` (`updatedAt`)")
    }
}

/** v9 → v10: persist user attachments with messages so history/retry stay faithful. */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val hasColumn = db.query("PRAGMA table_info(`message`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            var found = false
            while (cursor.moveToNext()) {
                if (nameIndex >= 0 && cursor.getString(nameIndex) == "attachmentsJson") {
                    found = true
                    break
                }
            }
            found
        }
        if (!hasColumn) {
            db.execSQL("ALTER TABLE `message` ADD COLUMN `attachmentsJson` TEXT NOT NULL DEFAULT ''")
        }
    }
}
