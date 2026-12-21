/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.InsightSnapshotDao
import com.myai.afterimage.data.db.InsightSnapshotEntity
import kotlinx.coroutines.CancellationException

/**
 * 洞察历史快照仓库（06 §8：Repository 是上层访问数据的统一边界）。
 *
 * 只负责"按周存一次 / 按周取 / 取最近几周"，**不做**洞察计算 ——
 * 算什么是 `domain/Insights` 的事，怎么按周归档是这里的事，界面只知道有"周"这个键。
 *
 * ## 失败语义（06 §12 / 09 §4.3）
 *
 * 快照是**附属数据**：算不出来最多是历史页少一张卡，绝不该把用户的记录页拖崩。
 * 所以写失败、读失败都在这里收住，不往上抛：
 *  - [save] 返回 Boolean —— 失败是 false，调用方必须能看见它（不许"点了就当存了"）；
 *  - [recent] / [byWeek] 失败返回空列表 / null，界面退化成"这一周还没存过快照"。
 *
 * 唯一仍然往上抛的是 [CancellationException]：那是协程被取消（页面走了），
 * 不是"数据坏了"。把它也吞掉会让协程取消失效、越界执行（06 §12.2）。
 *
 * ## 为什么没有 Flow
 * 快照的订阅者只有一个"历史页"，且它要的是"进页面时的一次快照 + 手动重算后刷新"，
 * 不是持续跟着数据库变化。06 §8.4 明确写了：不要为了响应式把所有操作都改成 Flow。
 */
class InsightSnapshotRepository(private val dao: InsightSnapshotDao) {

    /**
     * 冻结某一周的洞察卡。
     *
     * @param weekKey 必须来自 `domain/WeekKey.of(date)`（形如 `"2026-W49"`）。
     *   同一周重复调用 = 覆盖上一次（靠 `weekKey` 唯一索引 + REPLACE）。
     * @param payloadJson 当周洞察卡的 JSON 数组。这里**不做**校验与解析：
     *   序列化是 domain 层的事，仓库不替它猜格式；解析失败的历史数据由界面兜住。
     * @param recordCount 该周有几天记录，作为这份快照的可信度标注。
     * @return true = 已落库；false = 没写进去（库被锁、磁盘满、weekKey 为空），
     *   调用方据此提示"这周的快照没存上"，而不是假装成功。
     */
    suspend fun save(weekKey: String, payloadJson: String, recordCount: Int): Boolean {
        val key = weekKey.trim()
        // 空键会在库里留下一条"没有周的"脏行，且永远查不到 —— 直接判失败
        if (key.isEmpty()) return false
        return try {
            val rowId = dao.upsertByWeek(
                InsightSnapshotEntity(
                    weekKey = key,
                    createdAt = System.currentTimeMillis(),
                    payloadJson = payloadJson,
                    recordCount = recordCount.coerceAtLeast(0)
                )
            )
            rowId != -1L
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * 最近 [limit] 周的快照，新的在前。
     *
     * [limit] <= 0 直接返回空表：SQLite 的 `LIMIT -1` 是"不限"，没有这条守卫的话，
     * 一个传错的负数会把整张表读回来。
     */
    suspend fun recent(limit: Int): List<InsightSnapshotEntity> {
        if (limit <= 0) return emptyList()
        return try {
            dao.recent(limit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            emptyList()
        }
    }

    /** 取某一周的快照；没有（或读失败）返回 null */
    suspend fun byWeek(key: String): InsightSnapshotEntity? {
        val weekKey = key.trim()
        if (weekKey.isEmpty()) return null
        return try {
            dao.byWeek(weekKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }
    }

    /**
     * 清理早于 [weekKey] 的快照，返回真实删除条数（清不动就是 0，不撒谎）。
     *
     * 目前没有调用方 —— 清理是"用户显式触发"的动作（09 §7.3），
     * 留这个入口但**不在任何地方自动调用**，避免"删历史"这种事背着用户发生。
     */
    suspend fun pruneBefore(weekKey: String): Int {
        val key = weekKey.trim()
        if (key.isEmpty()) return 0
        return try {
            dao.deleteBefore(key)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            0
        }
    }
}
