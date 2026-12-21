/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 合并规则测试（06 §2.5 业务规则唯一归属 / §7.4 规则可测试）。
 *
 * 这条规则对应的是**用户数据的正确性**：手填表单与助手写入必须走同一套语义，
 * 否则会出现"手动保存的和助手记的不一样"。所以每个分支都要有断言。
 */
class RecordMergeTest {

    private val now = 1_767_000_000_000L

    private fun existing() = DailyRecordEntity(
        date = "2026-12-08",
        mood = 7,
        sleepHours = 7.5,
        sleepQuality = 4,
        energy = 3,
        expense = 20.0,
        expenseDetail = "早饭",
        steps = 3000,
        phoneHours = 2.5,
        weather = "晴",
        done = "写完了交接文档",
        delay = "没拖",
        diet = "正常",
        sport = "跑步",
        redo = "早点睡",
        note = "旧的一条速记",
        status = DailyRecordEntity.STATUS_DONE,
        updatedAt = 1,
        importedAt = 2
    )

    @Test
    fun `没有旧记录时新建一天`() {
        val merged = RecordMerge.merge(null, "2026-12-09", RecordPatch(mood = 5), now)
        assertEquals("2026-12-09", merged.date)
        assertEquals(5, merged.mood)
        assertEquals(now, merged.updatedAt)
        assertEquals(now, merged.importedAt)
    }

    @Test
    fun `只覆盖本次提供的字段`() {
        val merged = RecordMerge.merge(existing(), "2026-12-08", RecordPatch(mood = 9), now)
        assertEquals(9, merged.mood)
        assertEquals(7.5, merged.sleepHours!!, 0.001)
        assertEquals("旧的一条速记", merged.note)
        assertEquals(20.0, merged.expense!!, 0.001)
    }

    @Test
    fun `空白字符串不会清掉旧内容`() {
        val merged = RecordMerge.merge(
            existing(), "2026-12-08", RecordPatch(note = "   ", done = ""), now
        )
        assertEquals("旧的一条速记", merged.note)
        assertEquals("写完了交接文档", merged.done)
    }

    @Test
    fun `支出是累加而不是覆盖`() {
        val merged = RecordMerge.merge(existing(), "2026-12-08", RecordPatch(expenseToAdd = 12.5), now)
        assertEquals(32.5, merged.expense!!, 0.001)
    }

    @Test
    fun `当天没有支出时直接取本次金额`() {
        val base = existing().copy(expense = null, expenseDetail = null)
        val merged = RecordMerge.merge(base, "2026-12-08", RecordPatch(expenseToAdd = 8.0), now)
        assertEquals(8.0, merged.expense!!, 0.001)
    }

    @Test
    fun `明细用分号追加且不覆盖`() {
        val merged = RecordMerge.merge(
            existing(), "2026-12-08", RecordPatch(expenseDetailSegment = "打车 12.5元"), now
        )
        assertEquals("早饭；打车 12.5元", merged.expenseDetail)
    }

    @Test
    fun `明细片段为空时保留旧明细`() {
        val merged = RecordMerge.merge(existing(), "2026-12-08", RecordPatch(expenseDetailSegment = "  "), now)
        assertEquals("早饭", merged.expenseDetail)
    }

    @Test
    fun `助手写入的片段格式保持 说明加金额`() {
        assertEquals("打车 12.5元", RecordMerge.segmentWithAmount("打车", 12.5))
        assertEquals("12.5元", RecordMerge.segmentWithAmount(null, 12.5))
        assertEquals("打车", RecordMerge.segmentWithAmount("打车", null))
        assertNull(RecordMerge.segmentWithAmount(null, null))
    }

    @Test
    fun `状态未提供时保持原状态`() {
        val merged = RecordMerge.merge(existing(), "2026-12-08", RecordPatch(mood = 6), now)
        assertEquals(DailyRecordEntity.STATUS_DONE, merged.status)
    }

    @Test
    fun `旧记录的 importedAt 不会被刷新`() {
        val merged = RecordMerge.merge(existing(), "2026-12-08", RecordPatch(mood = 6), now)
        assertEquals(2L, merged.importedAt)
        assertEquals(now, merged.updatedAt)
    }

    @Test
    fun `空补丁被识别为没有内容`() {
        assertTrue(RecordPatch().isEmpty)
        assertFalse(RecordPatch(mood = 1).isEmpty)
        assertTrue(RecordPatch(note = " ").isEmpty)
    }
}
