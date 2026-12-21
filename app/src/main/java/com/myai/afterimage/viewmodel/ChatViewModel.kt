/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myai.afterimage.data.ConversationRepository
import com.myai.afterimage.data.ProviderConfigStore
import com.myai.afterimage.data.ProviderReadiness
import com.myai.afterimage.data.ProviderStatus
import com.myai.afterimage.data.db.ConversationEntity
import com.myai.afterimage.data.db.MessageEntity
import com.myai.afterimage.domain.ChatRepository
import com.myai.afterimage.domain.ChatTaskRuntime
import com.myai.afterimage.domain.ChatTaskSnapshot
import com.myai.afterimage.domain.PersistedToolStep
import com.myai.afterimage.domain.AuthorizationClass
import com.myai.afterimage.domain.AuthorizationGrant
import com.myai.afterimage.domain.ConfirmDecision
import com.myai.afterimage.provider.ProviderError
import com.myai.afterimage.provider.StreamEvent
import com.myai.afterimage.provider.ChatAttachment
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 聊天状态机。
 *
 * 状态只有四个：空闲 / 流式中 / 失败 / 无配置。所有 UI 差异都由这四个推导出来，
 * 不再另立"发送中""重试中"之类的中间态 —— 状态一多必然出现互相矛盾的组合。
 *
 * 【为什么流式文本单独放一个 StateFlow 而不是直接读数据库】
 * 数据库写入按 250ms 节流（见 ChatRepository），如果 UI 只听数据库，
 * 打字机会一顿一顿的。这里让流式文本走内存、终态才落库的"最后一次"，
 * 两边各自负责自己擅长的部分。
 */
class ChatViewModel(
    private val chat: ChatRepository,
    private val conversations: ConversationRepository,
    private val providers: ProviderConfigStore,
    private val taskRuntime: ChatTaskRuntime,
    private val localized: (Int, List<Any>) -> String = { id, _ -> id.toString() }
) : ViewModel() {

    private val _conversationId = MutableStateFlow<Long?>(null)
    val conversationId: StateFlow<Long?> = _conversationId.asStateFlow()

    private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val messages: StateFlow<List<MessageEntity>> = _messages.asStateFlow()

    private val _streaming = MutableStateFlow("")
    val streaming: StateFlow<String> = _streaming.asStateFlow()

    /** 当前这一轮正在生成的思考过程（DeepSeek-R1 等模型才会吐） */
    private val _reasoning = MutableStateFlow("")
    val reasoning: StateFlow<String> = _reasoning.asStateFlow()

    /** 就地切换模型后，顶栏要跟着变（配置在 ViewModel 外面改的，这里主动刷新一次） */
    fun refreshActiveModel() {
        viewModelScope.launch {
            applyProviderStatus(loadProviderStatus())
        }
    }

    /**
     * 正在「编辑并重发」的那条消息 id。
     *
     * 非空时输入框进入编辑态；发送会先把它及其之后的消息删掉再发 ——
     * 改的是这条提问，它之后的往来就不成立了（dsh-Go 的 edit-and-resend 语义）。
     */
    private val _editingId = MutableStateFlow<Long?>(null)
    val editingId: StateFlow<Long?> = _editingId.asStateFlow()

    fun startEdit(messageId: Long) {
        if (_busy.value) return      // 生成中不给改，避免和活着的协程抢同一条记录
        _editingId.value = messageId
    }

    fun cancelEdit() {
        _editingId.value = null
    }

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /**
     * 失败：**类型化**承载（06 §12.3 —— 不再用字符串当唯一错误协议）。
     *
     * 界面那边只需要一句人话（[error]），而"是哪一类失败"由 [errorDetail] 给出；
     * 两个都从这一份状态推导，不会各自漂移。
     */
    private val _error = MutableStateFlow<ProviderError?>(null)

    /** 给人看的那一句（ChatShell 的既有契约：`error ?: ""`），文案来自错误的 userMessage */
    val error: StateFlow<String?> = _error
        .map { it?.userMessage }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 给需要"判类别 / 判色 / 决定能不能重试"的地方用 */
    val errorDetail: StateFlow<ProviderError?> = _error.asStateFlow()

    /** 出错的那条消息 id，用于「重试」按钮判断该重试什么 */
    private var failedMessageId: Long? = null

    /** 等待用户确认的写操作 */
    private val _pendingConfirm = MutableStateFlow<PendingConfirm?>(null)
    val pendingConfirm: StateFlow<PendingConfirm?> = _pendingConfirm.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val authorizations: StateFlow<List<AuthorizationGrant>> = _conversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else chat.sessionAuthorizations.map { it[id].orEmpty().sortedBy { g -> g.label } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 本次回答里发生过的工具动作（给界面留痕） */
    private val _toolLog = MutableStateFlow<List<String>>(emptyList())
    val toolLog: StateFlow<List<String>> = _toolLog.asStateFlow()

    /**
     * 任务卡的步骤流。
     *
     * 与 [toolLog] 的区别：那一条是"给人看的摘要行"，这里是"给卡片渲染的结构"。
     * 两者共用一次事件，不做二次解析 —— 结构里已经有 stepIndex / 耗时 / 成败。
     */
    private val _toolSteps = MutableStateFlow<List<ToolStep>>(emptyList())
    val toolSteps: StateFlow<List<ToolStep>> = _toolSteps.asStateFlow()

    /** 最近一次写记录：非空时界面显示"撤销" */
    private val _lastWrite = MutableStateFlow<String?>(null)
    val lastWrite: StateFlow<String?> = _lastWrite.asStateFlow()

    /** 当前模型名：消息下面要按它算钱 */
    private val _activeModel = MutableStateFlow("")
    val activeModel: StateFlow<String> = _activeModel.asStateFlow()

    /** 未配置 / 缺 Key / 配置不完整 / 可用，首页与聊天页共用同一份。 */
    private val _providerStatus = MutableStateFlow(ProviderStatus(ProviderReadiness.NOT_CONFIGURED))
    val providerStatus: StateFlow<ProviderStatus> = _providerStatus.asStateFlow()

    private fun applyProviderStatus(status: ProviderStatus) {
        _providerStatus.value = status
        _activeModel.value = status.displayModel
    }

    private suspend fun loadProviderStatus(): ProviderStatus =
        withContext(Dispatchers.IO) {
            runCatching { providers.status() }.getOrElse {
                ProviderStatus(ProviderReadiness.NOT_CONFIGURED)
            }
        }

    /** 提示词优化进行中（按钮转圈） */
    private val _optimizing = MutableStateFlow(false)
    val optimizing: StateFlow<Boolean> = _optimizing.asStateFlow()

    /**
     * 把输入框里的话改写成一条更好的提示词。
     *
     * 结果通过回调回填输入框 —— ViewModel 不持有输入框的草稿文本，
     * 那是界面状态，塞进 ViewModel 会在旋转/重建时对不上。
     */
    fun optimizePrompt(text: String, onResult: (String) -> Unit) {
        if (text.isBlank() || _optimizing.value) return
        _optimizing.value = true
        viewModelScope.launch {
            try {
                val out = chat.optimizePrompt(text)
                if (out.isNullOrBlank()) {
                    _error.value = ProviderError.Parse(
                        userMessage = localized(com.myai.afterimage.R.string.chat_optimize_empty, emptyList())
                    )
                } else {
                    onResult(out)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                _error.value = ProviderError.Unknown(
                    e.javaClass.simpleName,
                    userMessage = localized(
                        com.myai.afterimage.R.string.chat_optimize_failed,
                        listOf(e.message?.take(80) ?: e.javaClass.simpleName)
                    )
                )
            } finally {
                _optimizing.value = false
            }
        }
    }

    fun undoLastWrite() {
        viewModelScope.launch {
            val date = com.myai.afterimage.AppGraph.tools.undoLastWrite()
            _lastWrite.value = null
            if (date != null) _toolLog.value = _toolLog.value + "已撤销 $date 的写入"
        }
    }

    val conversationList: StateFlow<List<ConversationEntity>> =
        conversations.observeConversations()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var observeJob: Job? = null

    private val _taskNotice = MutableStateFlow<String?>(null)
    val taskNotice: StateFlow<String?> = _taskNotice.asStateFlow()

    /**
     * 流式文本的缓冲区。
     *
     * 【为什么不在每个 delta 上直接更新 StateFlow】模型是一小片一小片吐字的，
     * 每片都推一次状态 = 每片都让整棵消息列表重组一次。回复长一点就掉帧，
     * 看起来"一顿一顿"。这里先攒着，按 [STREAM_FLUSH_MS] 合并推送，
     * 观感反而更连续（人眼也分不出 60ms 的差别）。
     */
    private val streamBuffer = StringBuilder()
    private var flushJob: Job? = null

    /** 这一轮流式是否已经结束（结束时让节拍器把剩下的字追完就退出） */
    @Volatile
    private var streamEnded = false

    /**
     * 流式输出：**速率平滑 + 低频刷新**。
     *
     * 按 16ms 推进 [com.myai.afterimage.domain.StreamPacer]（平滑出字），
     * 但每 [STREAM_FLUSH_MS] 才真正推一次 StateFlow（重组不便宜）。
     * 帧率高、刷新率低，看起来是匀速滑出来的，而不是一团一团跳。
     */
    private fun appendStream(text: String) {
        streamBuffer.append(text)
        if (flushJob?.isActive == true) return
        flushJob = viewModelScope.launch {
            val pacer = com.myai.afterimage.domain.StreamPacer(_streaming.value.length)
            var lastTick = System.nanoTime()
            var lastPush = 0L
            while (isActive) {
                val now = System.nanoTime()
                val dt = (now - lastTick) / 1_000_000_000.0
                lastTick = now
                pacer.advance(dt, streamBuffer.length)
                if (now - lastPush >= STREAM_FLUSH_MS * 1_000_000L) {
                    val shown = minOf(pacer.shown.toInt(), streamBuffer.length)
                    if (shown != _streaming.value.length) {
                        _streaming.value = streamBuffer.substring(0, shown)
                    }
                    lastPush = now
                }
                if (streamEnded && pacer.shown >= streamBuffer.length) {
                    // 追平且本轮已结束：补最后一帧就收工
                    _streaming.value = streamBuffer.toString()
                    break
                }
                kotlinx.coroutines.delay(16)
            }
            flushJob = null
        }
    }

    init {
        viewModelScope.launch {
            taskRuntime.events.collect { event ->
                handle(event)
                if (event is StreamEvent.Done) finish(null, null)
            }
        }
        viewModelScope.launch {
            taskRuntime.snapshot.collect { snapshot ->
                applyTaskSnapshot(snapshot)
            }
        }
        viewModelScope.launch {
            val id = chat.ensureConversation()
            open(id)
        }
        viewModelScope.launch {
            providers.revision.collect {
                applyProviderStatus(loadProviderStatus())
            }
        }
    }

    /** 清掉上一轮留在界面上的任务痕迹（新建对话、切换会话都必须做） */
    private fun clearTurnState() {
        _toolSteps.value = emptyList()
        _toolLog.value = emptyList()
        _lastWrite.value = null
        streamBuffer.clear()
        flushJob?.cancel()
        flushJob = null
        streamEnded = true
        _streaming.value = ""
        _reasoning.value = ""
        _editingId.value = null
        // 挂着等确认的写操作要"拒绝"掉，否则编排层的协程会一直等下去
        _pendingConfirm.value?.let { taskRuntime.answerConfirm(it.proposalId, ConfirmDecision.DENY) }
        _pendingConfirm.value = null
    }

    /** 切到某个会话（同时重订阅消息流） */
    fun open(id: Long) {
        if (_conversationId.value == id && observeJob != null) return
        _conversationId.value = id
        _error.value = null
        // 先清空消息：否则切到新会话的头一两帧还会显示上一个会话的对话内容（闪一下）
        _messages.value = emptyList()
        // 【新建对话时旧任务卡还挂着，要发一条消息才消失】—— 根因就是这里没清。
        // 切会话 = 进入另一段上下文，上一轮的工具轨迹不该跟过来。
        clearTurnState()
        observeJob?.cancel()
        // 【只在打开时清一次孤儿】之前把这段放在 collect 里，会在流式过程中
        // 把正在写入的那条 placeholder 立刻标成 error —— 表现为"回答刚出一个字就报超时"。
        // 孤儿 = 上次进程被杀时没来得及收尾的消息，只需要在切进会话时处理一次。
        viewModelScope.launch {
            val task = taskRuntime.snapshot.value
            if (!(task.running && task.conversationId == id)) {
                conversations.markStaleStreamingAsInterrupted(id)
            }
        }
        observeJob = viewModelScope.launch {
            conversations.observeMessages(id).collect { list ->
                _messages.value = list
            }
        }
    }

    fun newChat() {
        if (_busy.value) stop()
        viewModelScope.launch {
            val id = chat.newConversation()
            open(id)
        }
    }

    fun send(text: String, attachments: List<ChatAttachment> = emptyList()) {
        val content = text.trim()
        if ((content.isEmpty() && attachments.isEmpty()) || _busy.value ||
            taskRuntime.snapshot.value.running
        ) return
        val convId = _conversationId.value ?: return

        _error.value = null
        _streaming.value = ""
        _reasoning.value = ""
        streamEnded = false
        _toolLog.value = emptyList()
        _toolSteps.value = emptyList()
        _busy.value = true
        failedMessageId = null

        _taskNotice.value = null
        viewModelScope.launch {
            // 编辑重发先清理尾部消息；真正的长任务由 Application 级运行时持有。
            val editId = _editingId.value
            if (editId != null) {
                _editingId.value = null
                runCatching { conversations.deleteFrom(convId, editId) }
            }
            taskRuntime.send(convId, content, attachments)
        }
    }

    fun retry() {
        val convId = _conversationId.value ?: return
        if (_busy.value || taskRuntime.snapshot.value.running) return
        _error.value = null
        _streaming.value = ""
        _reasoning.value = ""
        streamEnded = false
        _toolLog.value = emptyList()
        _toolSteps.value = emptyList()
        _busy.value = true

        _taskNotice.value = null
        taskRuntime.retry(convId)
    }

    /** 流式事件的统一入口：send 与 retry 共用，避免两处逻辑漂移 */
    private fun handle(event: StreamEvent) {
        when (event) {
            // 攒着，由 appendStream 合并推送
            is StreamEvent.Delta -> appendStream(event.text)
            is StreamEvent.Reasoning -> {
                _reasoning.value = (_reasoning.value + event.text).takeLast(MAX_REASONING_KEEP)
            }
            is StreamEvent.Failed -> _error.value =
                ProviderError.fromCode(event.code, event.message)
            is StreamEvent.ConfirmRequest -> _pendingConfirm.value = PendingConfirm(
                proposalId = event.proposalId,
                title = event.title,
                detail = event.detail,
                danger = event.danger,
                toolName = event.toolName,
                riskClass = runCatching { AuthorizationClass.valueOf(event.riskClass) }
                    .getOrDefault(if (event.danger) AuthorizationClass.HIGH_RISK else AuthorizationClass.FILE_CHANGE),
                riskLabel = event.riskLabel,
                allowTaskScope = event.allowTaskScope,
                allowSessionScope = event.allowSessionScope
            )
            is StreamEvent.ToolStart -> _toolSteps.value = _toolSteps.value + ToolStep(
                index = event.stepIndex,
                name = event.name,
                summary = event.detail,
                ok = true,
                elapsedMs = 0,
                running = true
            )
            is StreamEvent.ToolOutput -> _toolSteps.value = _toolSteps.value.map { step ->
                if (step.index != event.stepIndex) step
                else step.copy(output = (step.output + event.line + "\n").takeLast(MAX_OUTPUT_KEEP))
            }
            is StreamEvent.ToolResult -> {
                _toolLog.value = _toolLog.value + event.summary
                _toolSteps.value = _toolSteps.value.map { step ->
                    if (step.index != event.stepIndex) step
                    else step.copy(
                        ok = event.ok,
                        summary = event.summary,
                        elapsedMs = event.elapsedMs,
                        running = false
                    )
                }
                if (event.ok && event.name == "liyan_add_record") {
                    _lastWrite.value = event.summary
                }
            }
            else -> Unit
        }
    }

    private companion object {
        /** 单个步骤保留的输出：够看最后几十行，又不至于把状态流撑爆 */
        const val MAX_OUTPUT_KEEP = 3000

        /** 流式合并推送间隔：60ms ≈ 16 帧一次，肉眼是连续的，重组频率降一个数量级 */
        const val STREAM_FLUSH_MS = 60L

        /** 思考过程只留尾部：几万字的思考全塞进 UI 只会卡，看最后一段就够判断它想清楚没有 */
        const val MAX_REASONING_KEEP = 8000
    }

    private fun finish(failed: StreamEvent.Failed?, assistantId: Long?) {
        _busy.value = false
        if (failed != null) {
            failedMessageId = assistantId
            _error.value = ProviderError.fromCode(failed.code, failed.message)
        }
        // 让节拍器把剩下的字追完
        streamEnded = true
        // 【不要立刻清空流式文本】落库→Room 推送有几帧延迟，先清会让回复"缩回去"一下。
        // 等 DB 那一帧到了（messages 里那条不再是 streaming）再收，视觉才是连续的。
        viewModelScope.launch {
            kotlinx.coroutines.delay(260)
            if (_busy.value) return@launch       // 期间又开始了新一轮，别把新的擦了
            flushJob?.cancel()
            flushJob = null
            streamBuffer.clear()
            _streaming.value = ""
            // 思考过程此时已经落库，从消息实体读即可
            _reasoning.value = ""
        }
    }

    /** 停止：取消协程即可。Repository 的 finally 会把已收到的内容落库。 */
    fun stop() {
        taskRuntime.stop()
        flushJob?.cancel()
        flushJob = null
        streamEnded = true
        _busy.value = false
        // 不立刻清空：Repository 的 finally 还在落库，先清会让已收到的文字"缩回去"一下。
        // 150ms 后 DB 那一帧就到了，再从内存里收走。
        viewModelScope.launch {
            kotlinx.coroutines.delay(150)
            if (_busy.value) return@launch
            streamBuffer.clear()
            _streaming.value = ""
            _reasoning.value = ""
        }
        // 进程不归协程管：协程取消后 waitFor 循环退出，但 proot 子进程还在，
        // 这里显式掐掉，否则「停止」之后命令仍在后台跑（用户以为停了）。
        runCatching { com.myai.afterimage.AppGraph.linux.cancel() }
        val pending = _pendingConfirm.value
        if (pending != null) {
            _pendingConfirm.value = null
            taskRuntime.answerConfirm(pending.proposalId, ConfirmDecision.DENY)
        }
    }

    fun dismissError() {
        _error.value = null
    }

    /** 删除单条消息（用户长按气泡后的显式动作，UI 层已二次确认） */
    fun deleteMessage(id: Long) {
        viewModelScope.launch { conversations.deleteMessage(id) }
    }

    /** 确认或拒绝一次写操作；[trustSession] = 本对话内不再询问同类工具 */
    fun answerConfirm(approved: Boolean, trustSession: Boolean = false) {
        answerConfirm(
            when {
                !approved -> ConfirmDecision.DENY
                trustSession -> ConfirmDecision.SESSION
                else -> ConfirmDecision.ONCE
            }
        )
    }

    fun answerConfirm(decision: ConfirmDecision) {
        val pending = _pendingConfirm.value ?: return
        _pendingConfirm.value = null
        taskRuntime.answerConfirm(pending.proposalId, decision)
    }

    fun dismissTaskNotice() {
        _taskNotice.value = null
    }

    fun revokeAuthorizations() {
        val id = _conversationId.value ?: return
        chat.revokeSessionAuthorizations(id)
    }

    fun rename(convId: Long, title: String) {
        viewModelScope.launch { conversations.rename(convId, title) }
    }

    fun delete(convId: Long) {
        viewModelScope.launch {
            chat.revokeSessionAuthorizations(convId)
            conversations.delete(convId)
            if (_conversationId.value == convId) {
                val next = chat.ensureConversation()
                open(next)
            }
        }
    }

    private fun applyTaskSnapshot(snapshot: ChatTaskSnapshot) {
        val current = _conversationId.value
        val sameConversation = snapshot.conversationId == null || snapshot.conversationId == current
        if (sameConversation) {
            _busy.value = snapshot.running
            _toolSteps.value = snapshot.steps.map { it.toUi() }
            _pendingConfirm.value = snapshot.pendingConfirm?.let { event ->
                PendingConfirm(
                    proposalId = event.proposalId,
                    title = event.title,
                    detail = event.detail,
                    danger = event.danger,
                    toolName = event.toolName,
                    riskClass = runCatching { AuthorizationClass.valueOf(event.riskClass) }
                        .getOrDefault(if (event.danger) AuthorizationClass.HIGH_RISK else AuthorizationClass.FILE_CHANGE),
                    riskLabel = event.riskLabel,
                    allowTaskScope = event.allowTaskScope,
                    allowSessionScope = event.allowSessionScope
                )
            }
            if (snapshot.recoverable) {
                _taskNotice.value = snapshot.message
            }
        }
    }

    private fun PersistedToolStep.toUi(): ToolStep = ToolStep(
        index = index,
        name = name,
        summary = summary,
        ok = ok,
        elapsedMs = elapsedMs,
        running = running,
        output = output
    )
}

/** 等待确认的写操作（UI 弹窗用） */
data class PendingConfirm(
    val proposalId: String,
    val title: String,
    val detail: String,
    /** 危险操作（shell_exec）：界面换措辞、换配色，别让用户闭眼点确认 */
    val danger: Boolean = false,
    /** 哪个工具在请求；界面据此显示"本次对话都允许" */
    val toolName: String = "",
    val riskClass: AuthorizationClass = AuthorizationClass.FILE_CHANGE,
    val riskLabel: String = "",
    val allowTaskScope: Boolean = true,
    val allowSessionScope: Boolean = true
) {
    /** 工具中文名，用于"本次对话都允许执行命令"这类句子 */
    val toolLabel: String get() = when (toolName) {
        "shell_exec" -> "执行命令"
        "file_write" -> "写文件"
        "file_copy" -> "复制文件"
        "file_delete" -> "删除到回收目录"
        "file_move" -> "移动文件"
        "file_restore" -> "恢复回收文件"
        "liyan_add_record" -> "记一笔"
        "liyan_countdown_add" -> "加倒数日"
        "ui_create_page" -> "新建页面"
        else -> "这个操作"
    }
}

/** 任务卡的一步 */
data class ToolStep(
    val index: Int,
    val name: String,
    val summary: String,
    val ok: Boolean,
    val elapsedMs: Long,
    /** 正在执行（还没有结果） */
    val running: Boolean = false,
    /** 实时输出（只留尾部，展示用） */
    val output: String = ""
) {
    /** 工具名 → 人话（卡片上显示这个名字，不是下划线函数名） */
    val label: String get() = when (name) {
        "shell_exec" -> "执行命令"
        "linux_status" -> "查 Linux 环境"
        "web_fetch" -> "抓网页"
        "web_search" -> "搜索"
        "file_list" -> "列目录"
        "file_read" -> "读文件"
        "file_write" -> "写文件"
        "file_copy" -> "复制文件"
        "file_delete" -> "删除到回收目录"
        "file_move" -> "移动文件"
        "file_restore" -> "恢复回收文件"
        "liyan_stats" -> "查统计"
        "liyan_add_record" -> "记一笔"
        "liyan_list_records" -> "看记录"
        "liyan_countdown_add" -> "加倒数日"
        "liyan_countdown_list" -> "看倒数日"
        "ui_create_page" -> "建页面"
        else -> name
    }

    val elapsedText: String get() = when {
        elapsedMs < 1000 -> "${elapsedMs}ms"
        elapsedMs < 60_000 -> String.format(java.util.Locale.US, "%.1fs", elapsedMs / 1000.0)
        else -> "${elapsedMs / 60_000}m${(elapsedMs % 60_000) / 1000}s"
    }
}
