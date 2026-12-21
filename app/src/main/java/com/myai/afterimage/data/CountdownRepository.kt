/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.CountdownDao
import com.myai.afterimage.data.db.CountdownEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 一条倒数日的结算结果（还剩几天 / 已过几天 / 每年重复的下次） */
data class CountdownView(
    val entity: CountdownEntity,
    val target: LocalDate,
    val daysLeft: Long
)

/**
 * 倒数日仓库。
 *
 * `daysLeft` 按天算（`ChronoUnit.DAYS`），不用 `Duration` —— 后者是毫秒，
 * 跨夏令时/时区会差一小时，表现出来就是"明明第二天了还是显示 0 天"。
 */
class CountdownRepository(private val dao: CountdownDao) {

    fun observeAll(): Flow<List<CountdownEntity>> = dao.observeAll()

    suspend fun all(): List<CountdownEntity> = dao.all()

    suspend fun add(title: String, date: String, yearly: Boolean, note: String?): Long =
        dao.insert(
            CountdownEntity(
                title = title.trim(),
                date = date,
                yearly = if (yearly) 1 else 0,
                note = note?.trim()?.ifBlank { null },
                createdAt = System.currentTimeMillis()
            )
        )

    suspend fun delete(id: Long) = dao.delete(id)

    /**
     * 结算成"下次发生的那一天"。
     * 每年重复的：今年已过就顺延到明年同月同日（2-29 在平年落到 3-1，属可接受近似）。
     */
    fun resolve(entity: CountdownEntity, today: LocalDate = LocalDate.now()): CountdownView {
        val base = runCatching { LocalDate.parse(entity.date) }.getOrDefault(today)
        var target = base
        if (entity.yearly == 1) {
            target = base.withYear(today.year)
            if (target.isBefore(today)) target = base.withYear(today.year + 1)
        }
        return CountdownView(entity, target, ChronoUnit.DAYS.between(today, target))
    }
}

