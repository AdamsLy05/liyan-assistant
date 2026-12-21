/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.MemCollectionDao
import com.myai.afterimage.data.db.MemCollectionEntity
import com.myai.afterimage.data.db.MemItemEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/**
 * 收藏集仓库（时光回忆）。
 *
 * 只做读写；"哪张照片属于哪个集"这个关系的语义在实体注释里：
 * 用 uri 当成员身份、悬空成员不级联删除、条数永远现算。
 *
 * 【失败语义】增/删收藏集返回 Boolean：写库失败（库被锁、磁盘满）返回 false，
 * 由页面提示"没建成 / 没删掉，请重试"。以前页面用 `runCatching{}` 一裹，
 * 失败被吞掉，界面上什么都不发生（06 §12.1 / §12.3）。
 */
class MemRepository(private val dao: MemCollectionDao) {

    fun observeCollections(): Flow<List<MemCollectionEntity>> = dao.observeAll()

    suspend fun all(): List<MemCollectionEntity> = dao.all()

    /** 返回 true = 建成了；false = 没写进库 */
    suspend fun create(name: String): Boolean =
        try {
            dao.insertCollection(MemCollectionEntity(name = name.trim().ifBlank { "未命名" })) != -1L
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            false
        }

    suspend fun rename(id: Long, name: String) {
        if (name.isBlank()) return
        dao.rename(id, name.trim())
    }

    /** 返回 true = 删掉了；false = 没写进库 */
    suspend fun delete(id: Long): Boolean =
        try {
            dao.deleteCollection(id)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            false
        }

    fun observeItems(id: Long): Flow<List<MemItemEntity>> = dao.observeItems(id)

    suspend fun countOf(id: Long): Int = dao.countOf(id)

    /** 返回 true = 新加入；false = 本来就在里面 */
    suspend fun add(id: Long, uri: String, name: String): Boolean {
        val rowId = dao.addItem(MemItemEntity(collectionId = id, uri = uri, name = name))
        dao.touch(id)
        return rowId != -1L
    }

    suspend fun remove(id: Long, uri: String) {
        dao.removeItem(id, uri)
        dao.touch(id)
    }

    suspend fun contains(id: Long, uri: String): Boolean = dao.contains(id, uri) > 0
}
