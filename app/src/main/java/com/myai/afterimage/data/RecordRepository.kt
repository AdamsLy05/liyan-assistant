/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.DailyRecordDao
import com.myai.afterimage.data.db.DailyRecordEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * 每日记录仓库。
 *
 * 只做读写与简单聚合；真正的统计口径集中在 [com.myai.afterimage.domain.Stats]，
 * 那边是纯函数，能单测，也能被工具层直接调用。
 */
class RecordRepository(private val dao: DailyRecordDao) {

    fun observeAll(): Flow<List<DailyRecordEntity>> = dao.observeAll()

    suspend fun recent(limit: Int = 60): List<DailyRecordEntity> = dao.recent(limit)

    suspend fun byDate(date: String): DailyRecordEntity? = dao.byDate(date)

    suspend fun count(): Int = dao.count()

    suspend fun between(from: LocalDate, to: LocalDate): List<DailyRecordEntity> =
        dao.between(from.toString(), to.toString())

    suspend fun upsert(record: DailyRecordEntity) = dao.upsert(record)

    suspend fun upsertAll(list: List<DailyRecordEntity>) = dao.upsertAll(list)

    suspend fun delete(date: String) = dao.delete(date)
}
