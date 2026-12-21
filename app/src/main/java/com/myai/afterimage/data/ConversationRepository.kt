/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import com.myai.afterimage.data.db.ConversationDao
import com.myai.afterimage.data.db.ConversationEntity
import com.myai.afterimage.data.db.MessageDao
import com.myai.afterimage.data.db.MessageEntity
import com.myai.afterimage.provider.ChatMsg
import com.myai.afterimage.provider.ChatAttachment
import kotlinx.coroutines.flow.Flow

/**
 * 会话与消息的存取。
 *
 * 只做"读写库"这一件事，不碰网络、不碰配置 —— 这样编排层（ChatRepository）
 * 换实现时，这一层不用动。
 */
class ConversationRepository(
    private val convDao: ConversationDao,
    private val msgDao: MessageDao
) {

    fun observeConversations(): Flow<List<ConversationEntity>> = convDao.observeAll()

    fun observeMessages(convId: Long): Flow<List<MessageEntity>> = msgDao.observeByConversation(convId)

    suspend fun latest(): ConversationEntity? = convDao.latest()

    suspend fun byId(id: Long): ConversationEntity? = convDao.byId(id)

    suspend fun create(providerId: String, model: String, title: String = "新对话"): Long {
        val now = System.currentTimeMillis()
        return convDao.insert(
            ConversationEntity(
                title = title,
                providerId = providerId,
                model = model,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /**
     * 追加一条消息，返回 id。
     *
     * assistant 消息先以 `status = "streaming"` 落库，边收边更新 ——
     * 这样即使进程被杀，回来也能看到"当时收到了哪里"，而不是整条丢失。
     */
    suspend fun append(
        convId: Long,
        role: String,
        content: String,
        status: String = "ok",
        attachments: List<ChatAttachment> = emptyList()
    ): Long {
        val id = msgDao.insert(
            MessageEntity(
                conversationId = convId,
                role = role,
                content = content,
                attachmentsJson = ChatAttachment.listToJson(attachments),
                createdAt = System.currentTimeMillis(),
                status = status
            )
        )
        convDao.touch(convId, System.currentTimeMillis())
        return id
    }

    suspend fun updateMessage(
        id: Long,
        content: String,
        reasoning: String? = null,
        status: String = "ok",
        errorCode: Int? = null,
        promptTokens: Int = 0,
        completionTokens: Int = 0
    ) {
        msgDao.updateContent(id, content, reasoning, status, errorCode, promptTokens, completionTokens)
    }

    suspend fun rename(convId: Long, title: String) {
        convDao.rename(convId, title, System.currentTimeMillis())
    }

    suspend fun delete(convId: Long) {
        msgDao.deleteByConversation(convId)
        convDao.delete(convId)
    }

    suspend fun count(convId: Long): Int = msgDao.count(convId)

    suspend fun lastMessage(convId: Long): MessageEntity? = msgDao.last(convId)

    /**
     * 把会话里遗留的 `streaming` 消息标成「已中断」。
     *
     * 只在进入会话时调一次。放进消息流的 collect 里会误伤正在写入的那一条 ——
     * 表现是"刚出一个字就显示超时"。
     */
    suspend fun markStaleStreamingAsInterrupted(convId: Long) {
        val stale = observeMessagesOnce(convId).filter { it.status == "streaming" }
        stale.forEach { m ->
            // 【空消息要给一句话】进程被杀时流式请求还没收尾，库里会留下一条
            // content 为空、status=streaming 的消息。以前只把它标成 error，
            // 界面上就是一个什么都没有的空气泡 —— 用户只会以为"它没理我"。
            val content = if (m.content.isBlank()) {
                "（这次回复被打断了，没有内容。可以点重新生成）"
            } else m.content
            msgDao.updateContent(m.id, content, m.reasoning, "error", -2, 0, 0)
        }
    }

    private suspend fun observeMessagesOnce(convId: Long): List<MessageEntity> =
        msgDao.recent(convId, 200)

    suspend fun deleteMessage(id: Long) = msgDao.deleteById(id)

    /** 删掉这条及其之后的所有消息（「编辑并重发」：改的是这条提问，后面的往来不再成立） */
    suspend fun deleteFrom(convId: Long, id: Long) = msgDao.deleteFrom(convId, id)

    /**
     * 组装上下文：取最近 [limit] 条，转成领域消息。
     *
     * 注意排除"失败的空占位"（status=error 且 content 为空），否则模型会收到一条
     * 空 assistant 消息，部分厂商直接 400。
     */
    suspend fun contextOf(convId: Long, limit: Int = 20): List<ChatMsg> {
        val rows = msgDao.recent(convId, limit).asReversed()
        return rows.mapNotNull { m ->
            val text = m.content.trim()
            if (text.isEmpty() && m.attachmentsJson.isBlank()) null
            else ChatMsg(
                role = m.role,
                content = text,
                attachments = ChatAttachment.parseList(m.attachmentsJson)
            )
        }
    }
}
