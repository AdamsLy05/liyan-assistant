/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.data.db.InsightSnapshotEntity
import com.myai.afterimage.data.db.LiyanDb
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Room 迁移验证（JVM 内跑，替代"装机升级一次看看"）。
 *
 * 规范依据：08 §5.1「数据库版本变化必须测试迁移路径；不得只验证新安装数据库，忽略旧版本升级；
 *          破坏性迁移必须经过明确批准」；08 §3.4（集成测试：数据迁移与旧版本兼容）。
 *
 * 当前库版本 **9**（v8→v9 清理 notifyCount，并加入手记、附件与自定义助手）。
 *
 * ## 为什么没有直接用 MigrationTestHelper（降级说明，如实记录）
 *
 * `androidx.room:room-testing` 的 `MigrationTestHelper.createDatabase(name, 6)` 是按版本号去
 * **测试 assets** 里读 `com.myai.afterimage.data.db.LiyanDb/6.json` 来建旧库的。本工程
 *  - v1–v5 的 schema 从未导出过（`exportSchema` 在 v6 之前一直是 false），那几份 JSON 补不回来；
 *  - `6.json` 现在**确实有了**（`app/schemas/…`），但它没进测试 classpath ——
 *    `app/build.gradle.kts` 里没有 `sourceSets["test"].assets.srcDir("$projectDir/schemas")`，
 *    要用标准工具就得改构建脚本加这一行；本次任务不允许改构建、不允许加依赖，所以仍走等价方案。
 *
 * 于是下面这条链用一套"不依赖 assets"的做法，且**严格程度不降级**：
 *
 * ## 等价方案：旧库用 Room 自己的 DDL 造，迁移让 Room 自己跑，schema 让 Room 自己校验
 *
 * 1. 用 Room 建一个全新 v7 库（探针库），从 `sqlite_master` 把需要的建表/建索引语句**原样读出**。
 *    这些 DDL 是 Room 自己生成的 —— 手抄一份 DDL 去"验证"迁移，只验证了我抄得对不对。
 * 2. 拼出旧库（一律"当前表集合 减去 后加的表"，因为每条迁移都只加表/加列、从不改旧表）：
 *    - v6 基线 = 全量减去 v7 才有的 `insight_snapshot`；
 *    - v5 基线 = 再减掉 v6 才有的 `mem_collection` / `mem_item`；
 *    - v1 基线 = 只有 `conversation` / `message` / `provider_config`
 *      （v2–v7 七条迁移从未 ALTER 过这三张表，所以它们今天的 DDL 就是 v1 的 DDL）。
 *    写种子数据，再用 `PRAGMA user_version` 标成 1 / 5 / 6。
 * 3. 用 `Room.databaseBuilder(...).addMigrations(*LiyanDb.MIGRATIONS)` 打开同一个文件：
 *    SQLite 看到版本低 → Room 依次跑 MIGRATION_1_2 … MIGRATION_6_7 →
 *    **跑完立刻按实体定义逐表逐列校验**（列名/类型/非空/主键位次/默认值/外键/索引名），
 *    对不上就抛 `IllegalStateException: Migration didn't properly handle ...`。
 *    这一步的严格程度与 `runMigrationsAndValidate` 是同一个东西，只是旧库来源换了。
 * 4. 再断言"数据还在""新表/新索引真的有了""唯一约束真的挡得住重复"。
 *
 * ## 反向对照（为什么必须有）
 *
 * 每个迁移用例都配一条"不给迁移就必须抛错"的对照。没有它，上面那些断言可能只是在验证
 * "Room 能打开一个空库"——迁移根本没跑也会绿。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** 本轮用到的库文件名，全部在 @Before/@After 删干净，避免上次的残留文件冒充"旧库" */
    private val databases = listOf(
        DB_PROBE, DB_V8, DB_V7, DB_V6, DB_V6_NO_MIGRATION, DB_V5, DB_V1, DB_V1_NO_MIGRATION
    )

    @Before
    fun cleanUpBefore() {
        databases.forEach { context.deleteDatabase(it) }
    }

    @After
    fun cleanUpAfter() {
        databases.forEach { context.deleteDatabase(it) }
    }

    // ---------------------------------------------------------------- 迁移清单

    @Test
    fun `迁移清单必须是一条 1 到 10 的连续链`() {
        // 少登记一条 = 用户升级时直接 IllegalStateException；这条断言比人眼数数可靠
        val chain = LiyanDb.MIGRATIONS.map { it.startVersion to it.endVersion }
        assertEquals(
            "MIGRATIONS 必须从 1 连续覆盖到 10（顺序也要对）",
            listOf(1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6, 6 to 7, 7 to 8, 8 to 9, 9 to 10),
            chain
        )
    }

    @Test
    fun `v8 升级到 v9 删除通知计数并加入手记与助手`() {
        buildLegacyDatabase(name = DB_V8, version = 8, ddl = collectDdl(V8_TABLES)) {
            execSQL("DROP TABLE studio_extension")
            execSQL(
                """CREATE TABLE `studio_extension` (
                    `id` TEXT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL,
                    `version` TEXT NOT NULL, `author` TEXT NOT NULL, `description` TEXT NOT NULL,
                    `manifestJson` TEXT NOT NULL, `enabled` INTEGER NOT NULL,
                    `installedAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
                    `lastError` TEXT, PRIMARY KEY(`id`)
                )"""
            )
            execSQL("CREATE INDEX `index_studio_extension_kind` ON `studio_extension` (`kind`)")
            execSQL("CREATE INDEX `index_studio_extension_enabled` ON `studio_extension` (`enabled`)")
            execSQL("CREATE INDEX `index_studio_extension_updatedAt` ON `studio_extension` (`updatedAt`)")
            execSQL("ALTER TABLE daily_record ADD COLUMN notifyCount INTEGER")
            execSQL(
                "INSERT INTO daily_record (date, mood, note, phoneHours, notifyCount, status, quick, updatedAt, importedAt) " +
                    "VALUES ('2026-12-09', 8, '保留的记录', 3.5, 12, 'done', 0, 1, 1)"
            )
            execSQL(
                "INSERT INTO inbox_item (kind,title,content,source,createdAt,updatedAt,archived,pinned) " +
                    "VALUES ('text','旧收件箱','内容','test',1,1,0,0)"
            )
        }
        val db = openCurrent(DB_V8).openHelper.writableDatabase
        assertEquals(10, db.version)
        assertTrue("attachmentsJson" in columnsOf(db, "message"))
        assertTrue(tableExists(db, "journal_entry"))
        assertTrue(tableExists(db, "journal_attachment"))
        assertTrue(tableExists(db, "assistant_profile"))
        assertTrue("notifyCount" !in columnsOf(db, "daily_record"))
        assertEquals("保留的记录", singleString(db, "SELECT note FROM daily_record WHERE date = '2026-12-09'"))
        assertEquals("3.5", singleString(db, "SELECT phoneHours FROM daily_record WHERE date = '2026-12-09'"))
        assertEquals("旧收件箱", singleString(db, "SELECT title FROM inbox_item LIMIT 1"))
    }

    @Test
    fun `v7 升级到 v8 建出 studio 表 且旧数据完好`() {
        buildLegacyDatabase(name = DB_V7, version = 7, ddl = collectDdl(V7_TABLES)) {
            execSQL(
                "INSERT INTO conversation (id, title, providerId, model, createdAt, updatedAt, pinnedAt) " +
                    "VALUES (8, 'v7 的会话', 'deepseek', 'deepseek-chat', 1, 2, 0)"
            )
            execSQL(
                "INSERT INTO insight_snapshot (weekKey, createdAt, payloadJson, recordCount) " +
                    "VALUES ('2026-W49', 1, '[]', 0)"
            )
        }

        val liyanDb = openCurrent(DB_V7)
        val db = liyanDb.openHelper.writableDatabase
        assertEquals("迁移完成后库版本必须是 10", 10, db.version)
        assertTrue(tableExists(db, "inbox_item"))
        assertTrue(tableExists(db, "studio_extension"))
        assertTrue(tableExists(db, "activity_event"))
        assertEquals("v7 的会话", singleString(db, "SELECT title FROM conversation WHERE id = 8"))
        assertEquals("2026-W49", singleString(db, "SELECT weekKey FROM insight_snapshot LIMIT 1"))

        db.execSQL(
            "INSERT INTO inbox_item (kind, title, content, source, createdAt, updatedAt, archived, pinned) " +
                "VALUES ('text', '迁移后的第一条', '本机内容', 'test', 1, 1, 0, 0)"
        )
        assertEquals(1, countRows(db, "inbox_item"))
    }

    // ---------------------------------------------------------------- v6 → v7

    @Test
    fun `v6 升级到 v7 建出 insight_snapshot 与唯一索引 且 旧数据完好`() {
        buildLegacyDatabase(name = DB_V6, version = 6, ddl = collectDdl(V6_TABLES)) {
            // v1 就有的会话表：一条都别丢
            execSQL(
                "INSERT INTO conversation (id, title, providerId, model, createdAt, updatedAt, pinnedAt) " +
                    "VALUES (2, 'v6 时代的会话', 'deepseek', 'deepseek-chat', 1000, 1000, 0)"
            )
            // 天天在写的主表：这次迁移连它的一根手指都不该碰
            execSQL(
                "INSERT INTO daily_record (date, mood, note, status, quick, updatedAt, importedAt) " +
                    "VALUES ('2026-11-30', 4, 'v6 时写下的那一天', 'done', 0, 12345, 12345)"
            )
            // v6 刚加的两张表：迁移到 v7 之后也必须还在
            execSQL("INSERT INTO mem_collection (id, name, createdAt, updatedAt) VALUES (9, '旧收藏集', 1, 2)")
            execSQL(
                "INSERT INTO mem_item (collectionId, uri, name, addedAt) " +
                    "VALUES (9, 'content://media/external/images/42', 'a', 1)"
            )
            execSQL(
                "INSERT INTO countdown (id, title, date, yearly, note, createdAt) " +
                    "VALUES (3, '生日', '2026-12-31', 1, NULL, 1)"
            )
        }

        val liyanDb = openCurrent(DB_V6)
        val db = liyanDb.openHelper.writableDatabase

        assertEquals("迁移完成后库版本必须是 10", 10, db.version)

        // 1. 表与索引真的建出来了
        assertTrue("MIGRATION_6_7 没跑：insight_snapshot 缺失", tableExists(db, "insight_snapshot"))
        assertTrue(
            "weekKey 的唯一索引没建出来（否则一周能存两条）",
            indexExists(db, "index_insight_snapshot_weekKey")
        )
        assertTrue(
            "weekKey 的索引必须是 UNIQUE —— 普通索引挡不住重复",
            indexIsUnique(db, "insight_snapshot", "index_insight_snapshot_weekKey")
        )

        // 2. 列集合与实体一一对应（多一列少一列都会被 Room 启动校验拦下，这里给出更可读的失败信息）
        assertEquals(
            "insight_snapshot 的列必须与实体严格一致",
            setOf("id", "weekKey", "createdAt", "payloadJson", "recordCount"),
            columnsOf(db, "insight_snapshot").toSet()
        )

        // 3. NOT NULL 不是洁癖：SQLite 的唯一索引对 NULL **不生效**，weekKey 可空就能存进无数条"同一周"
        val notNull = notNullColumns(db, "insight_snapshot")
        listOf("weekKey", "createdAt", "payloadJson", "recordCount").forEach {
            assertTrue("$it 必须 NOT NULL（可空会让唯一约束失效 / 读到 null 崩在界面上）", notNull[it] == true)
        }

        // 4. 旧数据一个字段都没动
        assertEquals(1, countRows(db, "conversation"))
        assertEquals("v6 时代的会话", singleString(db, "SELECT title FROM conversation WHERE id = 2"))
        assertEquals(
            "v6 时写下的那一天",
            singleString(db, "SELECT note FROM daily_record WHERE date = '2026-11-30'")
        )
        assertEquals("done", singleString(db, "SELECT status FROM daily_record WHERE date = '2026-11-30'"))
        assertEquals("旧收藏集", singleString(db, "SELECT name FROM mem_collection WHERE id = 9"))
        assertEquals(1, countRows(db, "mem_item"))
        assertEquals("生日", singleString(db, "SELECT title FROM countdown WHERE id = 3"))

        // 5. 唯一约束真的挡得住同一周重复插入（08 §5.1「验证唯一约束」）
        db.execSQL(
            "INSERT INTO insight_snapshot (weekKey, createdAt, payloadJson, recordCount) " +
                "VALUES ('2026-W49', 111, '[{\"title\":\"这周记了 6 天\"}]', 6)"
        )
        val duplicate = runCatching {
            db.execSQL(
                "INSERT INTO insight_snapshot (weekKey, createdAt, payloadJson, recordCount) " +
                    "VALUES ('2026-W49', 222, '[]', 0)"
            )
        }.exceptionOrNull()
        assertNotNull("同一 weekKey 重复插入必须被唯一索引挡下", duplicate)
        assertEquals("重复插入失败后，那一周仍应只有 1 行", 1, countRows(db, "insight_snapshot"))
        assertEquals(
            "原本那一行不能被脏数据覆盖",
            "111",
            singleString(db, "SELECT createdAt FROM insight_snapshot WHERE weekKey = '2026-W49'")
        )

        // 6. 不同的周可以共存（唯一约束只在 weekKey 上，不是整表只能一行）
        db.execSQL(
            "INSERT INTO insight_snapshot (weekKey, createdAt, payloadJson, recordCount) " +
                "VALUES ('2026-W50', 333, '[]', 0)"
        )
        assertEquals(2, countRows(db, "insight_snapshot"))

        // 7. 迁移建出来的表能被 DAO 正常读写（Room 已在打开时校验过 schema，这一步走 ORM 端到端）
        val dao = liyanDb.insightSnapshotDao()
        runBlocking {
            // 同一周再存一次 = 覆盖，不是新增（REPLACE 语义）
            dao.upsertByWeek(
                InsightSnapshotEntity(
                    weekKey = "2026-W50",
                    createdAt = 444,
                    payloadJson = "[{\"title\":\"覆盖后的卡\"}]",
                    recordCount = 3
                )
            )
            val row = dao.byWeek("2026-W50")
            assertNotNull("DAO 必须能读到迁移建出来的表", row)
            assertEquals(444L, row!!.createdAt)
            assertEquals(3, row.recordCount)
            assertEquals("覆盖后仍只能有一行", 2, dao.recent(10).size)
            assertEquals("recent 必须新的在前", "2026-W50", dao.recent(10).first().weekKey)
        }
    }

    @Test
    fun `v6 库在缺少 6 到 7 迁移时必须拒绝打开（反向对照）`() {
        buildLegacyDatabase(name = DB_V6_NO_MIGRATION, version = 6, ddl = collectDdl(V6_TABLES)) {
            execSQL(
                "INSERT INTO conversation (id, title, providerId, model, createdAt, updatedAt, pinnedAt) " +
                    "VALUES (5, '不能被清掉的会话', 'openai', 'gpt-4o-mini', 1, 2, 0)"
            )
        }

        // 故意只给到 v6 的迁移：如果这里也能打开，上面那条 v6→v7 用例就是空跑
        val migrationsUpTo6 = LiyanDb.MIGRATIONS.filter { it.endVersion <= 6 }.toTypedArray()
        val thrown = runCatching {
            Room.databaseBuilder(context, LiyanDb::class.java, DB_V6_NO_MIGRATION)
                .addMigrations(*migrationsUpTo6)
                .allowMainThreadQueries()
                .build()
                .openHelper
                .writableDatabase
        }.exceptionOrNull()

        assertNotNull("没有 6→7 迁移时 Room 必须报错，而不是悄悄建新库或清空数据", thrown)
    }

    // ---------------------------------------------------------------- v5 → v7

    @Test
    fun `v5 升级到 v7 迁移不抛错 且 旧数据还在 新表可用`() {
        buildLegacyDatabase(name = DB_V5, version = 5, ddl = collectDdl(V5_TABLES)) {
            // v1 就有的会话表：一条都别丢
            execSQL(
                "INSERT INTO conversation (id, title, providerId, model, createdAt, updatedAt, pinnedAt) " +
                    "VALUES (1, '升级前的会话', 'deepseek', 'deepseek-chat', 1000, 1000, 0)"
            )
            // v2 起就有、v3/v4/v5 一直在加列的表，迁移后要能原样读到
            execSQL(
                "INSERT INTO daily_record (date, mood, note, status, quick, updatedAt, importedAt) " +
                    "VALUES ('2026-12-06', 4, '迁移前写下的那一天', 'done', 0, 12345, 12345)"
            )
        }

        val db = openCurrent(DB_V5).openHelper.writableDatabase

        assertEquals("迁移完成后库版本必须是 10", 10, db.version)

        assertTrue("mem_collection 应已建出", tableExists(db, "mem_collection"))
        assertTrue("mem_item 应已建出", tableExists(db, "mem_item"))
        assertTrue(
            "mem_item 的 collectionId 索引应已建出（否则按集查图全表扫）",
            indexExists(db, "index_mem_item_collectionId")
        )
        assertTrue("MIGRATION_6_7 没跑：insight_snapshot 缺失", tableExists(db, "insight_snapshot"))
        assertTrue(
            "MIGRATION_6_7 没跑：weekKey 唯一索引缺失",
            indexExists(db, "index_insight_snapshot_weekKey")
        )

        // 断言具体值，不是"表还在"
        assertEquals("旧会话必须还在", 1, countRows(db, "conversation"))
        assertEquals("升级前的会话", singleString(db, "SELECT title FROM conversation WHERE id = 1"))
        assertEquals("迁移前写下的那一天", singleString(db, "SELECT note FROM daily_record WHERE date = '2026-12-06'"))
        assertEquals("done", singleString(db, "SELECT status FROM daily_record WHERE date = '2026-12-06'"))

        // 复合主键 (collectionId, uri) 必须真的去重 —— 08 §5.1「验证唯一约束」
        db.execSQL("INSERT INTO mem_collection (id, name, createdAt, updatedAt) VALUES (1, '2026 的夏天', 1, 1)")
        db.execSQL(
            "INSERT INTO mem_item (collectionId, uri, name, addedAt) " +
                "VALUES (1, 'content://media/external/images/1', 'a', 1)"
        )
        val duplicate = runCatching {
            db.execSQL(
                "INSERT INTO mem_item (collectionId, uri, name, addedAt) " +
                    "VALUES (1, 'content://media/external/images/1', 'b', 2)"
            )
        }.exceptionOrNull()
        assertNotNull("同一张照片重复加入同一个收藏集必须被主键挡下", duplicate)
    }

    // ---------------------------------------------------------------- v1 → v8

    @Test
    fun `v1 一路升级到 v8 八条迁移链走通 且 老数据不丢`() {
        // v1 只有三张表；v2–v8 的建表/加列全靠迁移自己补
        buildLegacyDatabase(name = DB_V1, version = 1, ddl = collectDdl(V1_TABLES)) {
            execSQL(
                "INSERT INTO conversation (id, title, providerId, model, createdAt, updatedAt, pinnedAt) " +
                    "VALUES (7, '一年前建的会话', 'openai', 'gpt-4o-mini', 111, 222, 0)"
            )
        }

        val db = openCurrent(DB_V1).openHelper.writableDatabase

        assertEquals("迁移完成后库版本必须是 10", 10, db.version)

        // 每条迁移各自的产物：少跑一条就会缺表/缺列
        assertTrue("MIGRATION_1_2 没跑：daily_record 缺失", tableExists(db, "daily_record"))
        assertTrue("MIGRATION_1_2 没跑：tool_audit 缺失", tableExists(db, "tool_audit"))
        assertTrue("MIGRATION_2_3 没跑：countdown 缺失", tableExists(db, "countdown"))
        assertTrue("MIGRATION_5_6 没跑：mem_collection 缺失", tableExists(db, "mem_collection"))
        assertTrue("MIGRATION_5_6 没跑：mem_item 缺失", tableExists(db, "mem_item"))
        assertTrue("MIGRATION_6_7 没跑：insight_snapshot 缺失", tableExists(db, "insight_snapshot"))

        val dailyColumns = columnsOf(db, "daily_record")
        listOf("status", "quick", "updatedAt").forEach {
            assertTrue("MIGRATION_3_4 没跑：daily_record 缺列 $it", it in dailyColumns)
        }
        assertTrue("MIGRATION_3_4 没跑：daily_record 缺列 quickNote", "quickNote" in dailyColumns)
        assertTrue("v9 应移除自动采集列 notifyCount", "notifyCount" !in dailyColumns)

        // 老数据一个字段都别动
        assertEquals(1, countRows(db, "conversation"))
        assertEquals("一年前建的会话", singleString(db, "SELECT title FROM conversation WHERE id = 7"))
        assertEquals("openai", singleString(db, "SELECT providerId FROM conversation WHERE id = 7"))

        // v4 之后的 NOT NULL 列必须带 DEFAULT，否则老库插入只给 date 的行会直接失败
        db.execSQL("INSERT INTO daily_record (`date`) VALUES ('2026-01-01')")
        assertEquals("draft", singleString(db, "SELECT status FROM daily_record WHERE date = '2026-01-01'"))
        assertEquals("0", singleString(db, "SELECT quick FROM daily_record WHERE date = '2026-01-01'"))
        assertEquals("0", singleString(db, "SELECT updatedAt FROM daily_record WHERE date = '2026-01-01'"))

        // 一条从 v1 一路升上来的库里，快照表也得能直接写能读
        db.execSQL(
            "INSERT INTO insight_snapshot (weekKey, createdAt, payloadJson, recordCount) " +
                "VALUES ('2026-W01', 1, '[]', 0)"
        )
        assertNull(
            "不存在的周必须查不到（空结果不能变成异常）",
            singleString(db, "SELECT weekKey FROM insight_snapshot WHERE weekKey = '2026-W02'")
        )
    }

    @Test
    fun `v1 库在缺少迁移时必须拒绝打开（证明这组测试真的在跑迁移）`() {
        buildLegacyDatabase(name = DB_V1_NO_MIGRATION, version = 1, ddl = collectDdl(V1_TABLES)) { }

        // 故意不给 addMigrations：如果这里也能打开，上面的链测试就是空跑
        val thrown = runCatching {
            Room.databaseBuilder(context, LiyanDb::class.java, DB_V1_NO_MIGRATION)
                .allowMainThreadQueries()
                .build()
                .openHelper
                .writableDatabase
        }.exceptionOrNull()

        assertNotNull("没有迁移路径时 Room 必须报错，而不是悄悄建新库", thrown)
    }

    // ---------------------------------------------------------------- 造旧库

    /** 用 Room 建一个全新 v7 库，把 [tables] 的建表/建索引语句原样读出来，然后删库 */
    private fun collectDdl(tables: List<String>): List<String> {
        val probe = Room.databaseBuilder(context, LiyanDb::class.java, DB_PROBE)
            .addMigrations(*LiyanDb.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        return try {
            val probeDb = probe.openHelper.writableDatabase
            tables.flatMap { ddlOf(probeDb, it) }
        } finally {
            probe.close()
            context.deleteDatabase(DB_PROBE)
        }
    }

    /** 某张表的 CREATE TABLE + 它名下的 CREATE INDEX（表在前，索引在后） */
    private fun ddlOf(db: SupportSQLiteDatabase, table: String): List<String> {
        val createTable = mutableListOf<String>()
        val createOthers = mutableListOf<String>()
        // table 取自本类的常量白名单（V1_TABLES / V5_TABLES / V6_TABLES），不接受外部输入，
        // 因此直接用标识符插值；这里也不该用 ? 绑定（sqlite_master 查询不支持 bind 到标识符）
        val sql = "SELECT type, sql FROM sqlite_master WHERE tbl_name = '$table' AND sql IS NOT NULL"
        db.query(SimpleSQLiteQuery(sql)).use { c ->
            while (c.moveToNext()) {
                val statement = c.getString(1) ?: continue
                if (c.getString(0) == "table") createTable += statement else createOthers += statement
            }
        }
        return createTable + createOthers
    }

    /**
     * 建一个"旧版本"库：执行给定 DDL、插种子数据、把 user_version 标成 [version]。
     *
     * 用裸 `FrameworkSQLiteOpenHelperFactory` 而不是 Room：这一步要的就是"没有 Room 参与"的
     * 原始库文件；Room 只在下一步作为"升级者"出现。
     */
    private fun buildLegacyDatabase(
        name: String,
        version: Int,
        ddl: List<String>,
        seed: SupportSQLiteDatabase.() -> Unit
    ) {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            ddl.forEach { db.execSQL(it) }
            db.seed()
            db.version = version
        } finally {
            helper.close()
        }
    }

    private fun openCurrent(name: String): LiyanDb =
        Room.databaseBuilder(context, LiyanDb::class.java, name)
            .addMigrations(*LiyanDb.MIGRATIONS)
            .allowMainThreadQueries()
            .build()

    // ---------------------------------------------------------------- 断言小工具

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query(SimpleSQLiteQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name = '$table'"))
            .use { it.moveToFirst() }

    private fun indexExists(db: SupportSQLiteDatabase, index: String): Boolean =
        db.query(SimpleSQLiteQuery("SELECT name FROM sqlite_master WHERE type = 'index' AND name = '$index'"))
            .use { it.moveToFirst() }

    /** 索引是不是 UNIQUE —— `indexExists` 只能证明"有这个东西"，挡不挡重复要看这个 */
    private fun indexIsUnique(db: SupportSQLiteDatabase, table: String, index: String): Boolean {
        db.query(SimpleSQLiteQuery("PRAGMA index_list(`$table`)")).use { c ->
            val nameIdx = c.getColumnIndexOrThrow("name")
            val uniqueIdx = c.getColumnIndexOrThrow("unique")
            while (c.moveToNext()) {
                if (c.getString(nameIdx) == index) return c.getInt(uniqueIdx) == 1
            }
        }
        return false
    }

    private fun columnsOf(db: SupportSQLiteDatabase, table: String): List<String> =
        db.query(SimpleSQLiteQuery("PRAGMA table_info(`$table`)")).use { c ->
            val out = mutableListOf<String>()
            while (c.moveToNext()) out += c.getString(c.getColumnIndexOrThrow("name"))
            out
        }

    /** 列名 → 是否 NOT NULL */
    private fun notNullColumns(db: SupportSQLiteDatabase, table: String): Map<String, Boolean> =
        db.query(SimpleSQLiteQuery("PRAGMA table_info(`$table`)")).use { c ->
            val nameIdx = c.getColumnIndexOrThrow("name")
            val notNullIdx = c.getColumnIndexOrThrow("notnull")
            val out = mutableMapOf<String, Boolean>()
            while (c.moveToNext()) out[c.getString(nameIdx)] = c.getInt(notNullIdx) != 0
            out
        }

    private fun countRows(db: SupportSQLiteDatabase, table: String): Int =
        db.query(SimpleSQLiteQuery("SELECT COUNT(*) FROM `$table`")).use { c ->
            if (c.moveToFirst()) c.getInt(0) else -1
        }

    private fun singleString(db: SupportSQLiteDatabase, query: String): String? =
        db.query(SimpleSQLiteQuery(query)).use { c -> if (c.moveToFirst()) c.getString(0) else null }

    private companion object {
        const val DB_PROBE = "migration_probe.db"
        const val DB_V8 = "migration_v8.db"
        const val DB_V7 = "migration_v7.db"
        const val DB_V6 = "migration_v6.db"
        const val DB_V6_NO_MIGRATION = "migration_v6_nomig.db"
        const val DB_V5 = "migration_v5.db"
        const val DB_V1 = "migration_v1.db"
        const val DB_V1_NO_MIGRATION = "migration_v1_nomig.db"

        /** v1 就存在的三张表（v2–v7 从未 ALTER 过它们，今天的 DDL 即 v1 的 DDL） */
        val V1_TABLES = listOf("conversation", "message", "provider_config")

        /** v9 的全部表（探针库建立后从这里取 DDL，再"减掉后加的表"回推历史版本） */
        val V9_TABLES = V1_TABLES + listOf(
            "daily_record", "tool_audit", "countdown", "mem_collection", "mem_item", "insight_snapshot",
            "inbox_item", "studio_extension", "activity_event",
            "journal_entry", "journal_attachment", "assistant_profile"
        )

        /** v8 = v9 减去 v9 才加的 Journal/Assistant 表 */
        val V8_TABLES = V9_TABLES - listOf("journal_entry", "journal_attachment", "assistant_profile")

        /** v7 = v8 减去 v8 才加的 LY Studio 三张表 */
        val V7_TABLES = V8_TABLES - listOf("inbox_item", "studio_extension", "activity_event")

        /** v7 基线再减掉 v7 才加的 insight_snapshot */
        val V6_TABLES = V7_TABLES - "insight_snapshot"

        /** v5 = v6 再减去 v6 才加的 mem_* 两张 */
        val V5_TABLES = V6_TABLES - listOf("mem_collection", "mem_item")
    }
}
