/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.data.db.LiyanDb
import com.myai.afterimage.domain.WeekKey
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 洞察历史快照的 DAO / 仓库行为测试（08 §5.1「对 Entity、DAO、Repository 的关键行为建立测试；
 * 验证唯一约束、排序、分页、筛选」）。
 *
 * 用 Room 的 **内存库**：这里验的是"一周只能有一条""recent 新的在前""空键不许落库"这类
 * 与数据形状强相关、与磁盘文件无关的行为。迁移路径由 [MigrationTest] 单独负责，两者不重叠。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InsightSnapshotRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var db: LiyanDb
    private lateinit var repo: InsightSnapshotRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, LiyanDb::class.java)
            .allowMainThreadQueries()
            .build()
        repo = InsightSnapshotRepository(db.insightSnapshotDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    // ------------------------------------------------------------- 读写

    @Test
    fun `save 之后 byWeek 能原样读回三个字段`() = runBlocking {
        val payload = """[{"title":"这周记了 6 天","detail":"几乎每天都在","kind":"days","level":"good"}]"""

        assertTrue("保存必须成功", repo.save("2026-W49", payload, 6))

        val row = repo.byWeek("2026-W49")
        assertEquals("2026-W49 没存上", "2026-W49", row?.weekKey)
        assertEquals(payload, row?.payloadJson)
        assertEquals(6, row?.recordCount)
        assertTrue("createdAt 应被写成当前时间", (row?.createdAt ?: 0L) > 0L)
    }

    @Test
    fun `同一 weekKey 再 save 是覆盖 不是新增`() = runBlocking {
        repo.save("2026-W49", """[{"title":"第一次算的"}]""", 4)
        repo.save("2026-W49", """[{"title":"重算后"}]""", 7)

        val all = repo.recent(10)
        assertEquals("同一周只能有一条", 1, all.size)
        assertEquals("重算的内容必须覆盖旧的", """[{"title":"重算后"}]""", all[0].payloadJson)
        assertEquals(7, all[0].recordCount)
    }

    @Test
    fun `不同的周各自独立 互不覆盖`() = runBlocking {
        repo.save("2026-W47", "[]", 1)
        repo.save("2026-W48", "[]", 2)
        assertEquals(1, repo.recent(10).count { it.weekKey == "2026-W47" })
        assertEquals(1, repo.recent(10).count { it.weekKey == "2026-W48" })
    }

    // ------------------------------------------------------------- 排序与分页

    @Test
    fun `recent 新的在前 且 limit 生效`() = runBlocking {
        listOf("2026-W47", "2026-W48", "2026-W49", "2026-W50").forEach { repo.save(it, "[]", 0) }

        assertEquals(listOf("2026-W50", "2026-W49", "2026-W48", "2026-W47"), repo.recent(10).map { it.weekKey })
        assertEquals("limit=2 只取最近两周", listOf("2026-W50", "2026-W49"), repo.recent(2).map { it.weekKey })
        assertEquals("limit 大于总数时返回全部", 4, repo.recent(100).size)
    }

    @Test
    fun `recent 传 0 或负数返回空表 而不是整张表`() = runBlocking {
        repo.save("2026-W49", "[]", 0)
        // SQLite 的 LIMIT -1 是"不限"，不守这一层的话负数会把整张表读回来
        assertTrue(repo.recent(0).isEmpty())
        assertTrue(repo.recent(-1).isEmpty())
    }

    @Test
    fun `跨年周的排序仍按时间 而不是按字母`() = runBlocking {
        // 这几周的键里，2026-W53 排在 2027-W01 之前，2025-W52 排在 2026-W01 之前
        val weeks = listOf(
            LocalDate.of(2025, 12, 28), // 2025-W52
            LocalDate.of(2026, 1, 4),   // 2026-W01
            LocalDate.of(2026, 12, 31), // 2026-W53
            LocalDate.of(2027, 1, 4)    // 2027-W01
        )
        weeks.forEach { repo.save(WeekKey.of(it), "[]", 0) }

        assertEquals(
            listOf("2027-W01", "2026-W53", "2026-W01", "2025-W52"),
            repo.recent(10).map { it.weekKey }
        )
    }

    // ------------------------------------------------------------- 异常入口

    @Test
    fun `空白 weekKey 直接判失败 且不落库`() = runBlocking {
        assertFalse(repo.save("", "[]", 0))
        assertFalse(repo.save("   ", "[]", 0))
        assertTrue("失败的保存不能留下脏行", repo.recent(10).isEmpty())
    }

    @Test
    fun `byWeek 空白键返回 null 而不是抛错`() = runBlocking {
        assertNull(repo.byWeek(""))
        assertNull(repo.byWeek("   "))
        assertNull("没有这一周时返回 null", repo.byWeek("2026-W49"))
    }

    @Test
    fun `负的 recordCount 被夹到 0`() = runBlocking {
        repo.save("2026-W49", "[]", -5)
        assertEquals(0, repo.byWeek("2026-W49")?.recordCount)
    }

    @Test
    fun `weekKey 两端空白会被 trim`() = runBlocking {
        repo.save("  2026-W49  ", "[]", 1)
        assertEquals("2026-W49", repo.byWeek("2026-W49")?.weekKey)
    }

    // ------------------------------------------------------------- 清理（用户显式触发）

    @Test
    fun `pruneBefore 只删更早的周 并返回真实条数`() = runBlocking {
        listOf("2026-W47", "2026-W48", "2026-W49", "2026-W50").forEach { repo.save(it, "[]", 0) }

        assertEquals(2, repo.pruneBefore("2026-W49"))
        assertEquals(listOf("2026-W50", "2026-W49"), repo.recent(10).map { it.weekKey })
        assertEquals("没有更早的了，应为 0", 0, repo.pruneBefore("2026-W49"))
    }

    @Test
    fun `pruneBefore 传空键时什么都不删`() = runBlocking {
        repo.save("2026-W49", "[]", 0)
        assertEquals(0, repo.pruneBefore(""))
        assertEquals(1, repo.recent(10).size)
    }
}
