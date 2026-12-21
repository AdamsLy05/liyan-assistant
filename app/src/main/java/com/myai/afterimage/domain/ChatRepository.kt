/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.ConversationRepository
import com.myai.afterimage.data.ActiveProvider
import com.myai.afterimage.data.ProviderConfigStore
import com.myai.afterimage.data.ToolAuditRepository
import com.myai.afterimage.domain.tools.ToolOutcome
import com.myai.afterimage.domain.tools.ToolRegistry
import com.myai.afterimage.provider.ApiFlavor
import com.myai.afterimage.provider.ChatMsg
import com.myai.afterimage.provider.ChatAttachment
import com.myai.afterimage.provider.ChatRequest
import com.myai.afterimage.provider.Net
import com.myai.afterimage.provider.Provider
import com.myai.afterimage.provider.ProviderFactory
import com.myai.afterimage.provider.StreamEvent
import com.myai.afterimage.provider.ToolCall
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.UUID
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 一次发送的结果摘要，供 ViewModel 决定 UI 状态 */
data class SendResult(
    val conversationId: Long,
    val assistantMessageId: Long?,
    val failed: StreamEvent.Failed? = null,
    val emptyText: Boolean = false
)

/**
 * 对话编排（含工具循环）。
 *
 * 顺序固定，别调换：
 *   1. 取厂商配置（没有就失败，不落库）；
 *   2. 用户消息先落库（网络失败也不能让用户的话消失）；
 *   3. 建空的 assistant 消息并标 `streaming`（进程被杀也能看出"当时在回答"）；
 *   4. 循环：请求 → 模型要调工具 → 执行（写操作先等确认）→ 结果回灌 → 再请求；
 *   5. 无论正常结束、报错还是用户点停止，finally 都把已收到的内容落终态。
 *
 * 工具轮次上限 [MAX_TOOL_ROUNDS]：有了 shell 之后一次任务可能是"装包 → 写脚本 → 跑 → 修 → 再跑"，
 * 4 轮根本不够（装包就吃掉 2 轮）。12 轮是"够用且不至于失控"的值：
 * 每轮都有审计与确认兜底，真跑飞了用户随时能点停止。
 */
class ChatRepository(
    private val conversations: ConversationRepository,
    private val providers: ProviderConfigStore,
    private val tools: ToolRegistry,
    private val audit: ToolAuditRepository,
    private val prefs: com.myai.afterimage.data.PrefsStore? = null,
    private val assistants: com.myai.afterimage.data.AssistantRepository? = null
) {

    /** 等待用户点头的写操作：proposalId → 答复 */
    private val pendingConfirms = mutableMapOf<String, PendingAsk>()

    /** 本对话内已授权的“工具 + 风险等级”（进程内有效，重启清空）。 */
    private val _sessionAuthorizations =
        MutableStateFlow<Map<Long, Set<AuthorizationGrant>>>(emptyMap())
    val sessionAuthorizations: StateFlow<Map<Long, Set<AuthorizationGrant>>> =
        _sessionAuthorizations.asStateFlow()

    /**
     * 本轮任务生效的授权。它和会话授权分开保存，任务结束由 [runLoop] 的 finally 清除；
     * 设置页可在任务运行中撤销，之后同类工具会重新询问。
     */
    private val _taskAuthorizations =
        MutableStateFlow<Map<Long, Set<AuthorizationGrant>>>(emptyMap())
    val taskAuthorizations: StateFlow<Map<Long, Set<AuthorizationGrant>>> =
        _taskAuthorizations.asStateFlow()

    private data class PendingAsk(
        val deferred: CompletableDeferred<ConfirmDecision>,
        val conversationId: Long,
        val request: AuthorizationRequest
    )

    /**
     * UI 答复某个待确认项。
     *
     * [trustSession] 为真时，本对话后续同类工具不再询问 —— 用户原话：
     * "执行命令时会反复询问，可以加一个本次任务或本次对话都允许"。
     * 只对**同一个会话**生效，且只对**同一个工具**生效：授权 shell 不等于授权写文件。
     */
    fun answerConfirm(proposalId: String, approved: Boolean, trustSession: Boolean = false) {
        answerConfirm(
            proposalId,
            when {
                !approved -> ConfirmDecision.DENY
                trustSession -> ConfirmDecision.SESSION
                else -> ConfirmDecision.ONCE
            }
        )
    }

    fun answerConfirm(proposalId: String, decision: ConfirmDecision) {
        val ask = pendingConfirms.remove(proposalId) ?: return
        if (decision == ConfirmDecision.SESSION && ask.request.canRemember) {
            val current = _sessionAuthorizations.value[ask.conversationId].orEmpty()
            val grant = AuthorizationGrant(
                key = ask.request.key,
                label = ask.request.actionLabel,
                riskClass = ask.request.riskClass
            )
            _sessionAuthorizations.value =
                _sessionAuthorizations.value + (ask.conversationId to (current + grant))
        }
        ask.deferred.complete(decision)
    }

    fun revokeSessionAuthorizations(conversationId: Long) {
        _sessionAuthorizations.value = _sessionAuthorizations.value - conversationId
    }

    fun revokeTaskAuthorizations(conversationId: Long) {
        _taskAuthorizations.value = _taskAuthorizations.value - conversationId
    }

    private fun sessionTrusted(conversationId: Long, key: String): Boolean =
        _sessionAuthorizations.value[conversationId]?.any { it.key == key } == true

    private fun taskTrusted(conversationId: Long, key: String): Boolean =
        _taskAuthorizations.value[conversationId]?.any { it.key == key } == true

    private fun rememberTaskAuthorization(conversationId: Long, request: AuthorizationRequest) {
        val current = _taskAuthorizations.value[conversationId].orEmpty()
        val grant = AuthorizationGrant(
            key = request.key,
            label = request.actionLabel,
            riskClass = request.riskClass
        )
        _taskAuthorizations.value =
            _taskAuthorizations.value + (conversationId to (current + grant))
    }

    private fun clearTaskAuthorizations(conversationId: Long) {
        _taskAuthorizations.value = _taskAuthorizations.value - conversationId
    }

    suspend fun ensureConversation(): Long {
        conversations.latest()?.let { return it.id }
        val selected = activeForAssistant()
        return conversations.create(
            providerId = selected?.first?.config?.id ?: "",
            model = selected?.second ?: ""
        )
    }

    suspend fun newConversation(): Long {
        val selected = activeForAssistant()
        return conversations.create(
            providerId = selected?.first?.config?.id ?: "",
            model = selected?.second ?: ""
        )
    }

    suspend fun send(
        conversationId: Long,
        text: String,
        attachments: List<ChatAttachment> = emptyList(),
        onEvent: (StreamEvent) -> Unit
    ): SendResult {
        val selected = activeForAssistant()
            ?: return SendResult(
                conversationId, null,
                StreamEvent.Failed(Net.ERR_NO_KEY, Net.messageOf(Net.ERR_NO_KEY))
            )
        val (active, model) = selected

        conversations.append(conversationId, "user", text, attachments = attachments)
        if (conversations.count(conversationId) <= 1) {
            conversations.rename(
                conversationId,
                Prompts.titleOf(text.ifBlank { attachments.firstOrNull()?.name ?: "附件对话" })
            )
        }

        val assistantId = conversations.append(conversationId, "assistant", "", status = "streaming")
        val provider = ProviderFactory.create(
            active.preset, active.config.baseUrl, active.apiKey, model
        )

        return runLoop(
            conversationId = conversationId,
            assistantId = assistantId,
            provider = provider,
            model = model,
            toolsEnabled = active.preset.flavor == ApiFlavor.OPENAI,
            history = conversations.contextOf(conversationId),
            onEvent = onEvent
        )
    }

    suspend fun retry(conversationId: Long, onEvent: (StreamEvent) -> Unit): SendResult {
        conversations.lastMessage(conversationId)?.takeIf { it.role == "assistant" }
            ?.let { conversations.deleteMessage(it.id) }

        val history = conversations.contextOf(conversationId)
        if (history.none { it.role == "user" }) {
            return SendResult(conversationId, null, StreamEvent.Failed(0, "没有可重试的消息"))
        }
        val selected = activeForAssistant()
            ?: return SendResult(
                conversationId, null,
                StreamEvent.Failed(Net.ERR_NO_KEY, Net.messageOf(Net.ERR_NO_KEY))
            )
        val (active, model) = selected

        val assistantId = conversations.append(conversationId, "assistant", "", status = "streaming")
        val provider = ProviderFactory.create(
            active.preset, active.config.baseUrl, active.apiKey, model
        )
        return runLoop(
            conversationId, assistantId, provider, model,
            active.preset.flavor == ApiFlavor.OPENAI, history, onEvent
        )
    }

    // ---------------------------------------------------------------- 主循环

    private suspend fun runLoop(
        conversationId: Long,
        assistantId: Long,
        provider: Provider,
        model: String,
        toolsEnabled: Boolean,
        history: List<ChatMsg>,
        onEvent: (StreamEvent) -> Unit
    ): SendResult {
        var wire = listOf(ChatMsg.system(systemPrompt())) + history
        val buffer = StringBuilder()
        /** 思考过程（DeepSeek-R1 这类模型会先吐 reasoning_content）：单独攒，落库给用户回看 */
        val reasoningBuf = StringBuilder()
        var failure: StreamEvent.Failed? = null
        var promptTokens = 0
        var completionTokens = 0
        var lastFlush = 0L

        try {
            var round = 0
            var stepIndex = 0
            while (round < MAX_TOOL_ROUNDS) {
                round++
                val roundText = StringBuilder()
                val calls = mutableListOf<ToolCall>()

                provider.stream(
                    ChatRequest(
                        model = model,
                        messages = wire,
                        thinking = false,
                        tools = if (toolsEnabled) visibleToolSpecs() else emptyList()
                    )
                ).collect { event ->
                    when (event) {
                        is StreamEvent.Delta -> {
                            roundText.append(event.text)
                            buffer.append(event.text)
                            onEvent(event)
                            val now = System.currentTimeMillis()
                            if (now - lastFlush > FLUSH_MS) {
                                lastFlush = now
                                conversations.updateMessage(assistantId, buffer.toString(), null, "streaming")
                            }
                        }
                        is StreamEvent.Reasoning -> {
                            reasoningBuf.append(event.text)
                            onEvent(event)
                        }
                        is StreamEvent.Usage -> {
                            if (event.promptTokens > 0) promptTokens = event.promptTokens
                            if (event.completionTokens > 0) completionTokens = event.completionTokens
                            onEvent(event)
                        }
                        is StreamEvent.ToolCalls -> calls += event.calls
                        is StreamEvent.Failed -> {
                            failure = event
                            onEvent(event)
                        }
                        else -> Unit
                    }
                }

                if (failure != null) break
                if (calls.isEmpty()) break

                // 先把带 tool_calls 的 assistant 消息接上，再逐条执行并回灌结果
                wire = wire + ChatMsg(
                    role = "assistant",
                    content = roundText.toString(),
                    toolCallsJson = calls.joinToString(",", "[", "]") { call ->
                        """{"id":"${call.id}","type":"function","function":{"name":"${call.name}","arguments":${quote(call.argumentsJson)}}}"""
                    }
                )

                for (call in calls) {
                    stepIndex++
                    val outcome = handleToolCall(
                        conversationId = conversationId,
                        call = call,
                        stepIndex = stepIndex,
                        onEvent = onEvent
                    )
                    wire = wire + ChatMsg.tool(call.id, call.name, clampForModel(outcome.modelText))
                }
            }

            if (buffer.isEmpty() && failure == null) {
                // 工具跑完但模型没给文字：给一句人话，不留空气泡
                val text = "（这一步没有产生回复）"
                buffer.append(text)
                onEvent(StreamEvent.Delta(text))
            }
        } finally {
            clearTaskAuthorizations(conversationId)
            withContext(NonCancellable) {
                conversations.updateMessage(
                    id = assistantId,
                    content = buffer.toString(),
                    reasoning = reasoningBuf.toString().ifBlank { null },
                    status = if (failure != null) "error" else "ok",
                    errorCode = failure?.code,
                    promptTokens = promptTokens,
                    completionTokens = completionTokens
                )
            }
        }

        return SendResult(conversationId, assistantId, failure, buffer.isEmpty())
    }

    /**
     * 执行一次工具调用；写操作先挂起等用户确认。
     *
     * 被拒绝时回灌一段"用户拒绝"的说明 —— 模型据此改口解释，而不是继续试同一个动作。
     *
     * [stepIndex] 从 1 开始，跨轮连续计数：任务卡要按"第几步"排，而不是每轮从 1 重来。
     * 耗时从**开始执行**算起（确认框等待时间不计入），否则用户犹豫两分钟，
     * 卡片上会显示"执行了 120 秒"，看起来像命令卡死。
     */
    private suspend fun handleToolCall(
        conversationId: Long,
        call: ToolCall,
        stepIndex: Int,
        onEvent: (StreamEvent) -> Unit
    ): ToolOutcome {
        val spec = tools.specs().firstOrNull { it.name == call.name }
            ?: return ToolOutcome(false, "未知工具", "错误：没有名为 ${call.name} 的工具")

        val auth = ToolAuthorization.classify(spec, call.argumentsJson)
        val taskTrusted = taskTrusted(conversationId, auth.key)
        val sessionGranted = sessionTrusted(conversationId, auth.key)
        val autoTrusted = auth.riskClass == AuthorizationClass.READ_ONLY || taskTrusted || sessionGranted
        var confirmed = autoTrusted
        var decision: ConfirmDecision? = null
        val requestDetail = tools.requestDetail(call) ?: describe(call.name, call.argumentsJson)
        if (!confirmed) {
            val proposalId = UUID.randomUUID().toString()
            val deferred = CompletableDeferred<ConfirmDecision>()
            pendingConfirms[proposalId] = PendingAsk(deferred, conversationId, auth)
            onEvent(
                StreamEvent.ConfirmRequest(
                    proposalId = proposalId,
                    title = when (auth.riskClass) {
                        AuthorizationClass.READ_ONLY -> "要读取一些信息"
                        AuthorizationClass.ROUTINE -> "要让理砚执行这个任务"
                        AuthorizationClass.FILE_CHANGE -> "要修改文件"
                        AuthorizationClass.HIGH_RISK -> "这是一项高风险操作"
                    },
                    detail = requestDetail,
                    danger = auth.riskClass == AuthorizationClass.HIGH_RISK,
                    toolName = call.name,
                    riskClass = auth.riskClass.name,
                    riskLabel = auth.riskClass.label,
                    allowTaskScope = auth.canRemember,
                    allowSessionScope = auth.canRemember
                )
            )
            decision = deferred.await()
            confirmed = decision != ConfirmDecision.DENY
            if (decision == ConfirmDecision.TASK && auth.canRemember) {
                rememberTaskAuthorization(conversationId, auth)
            }
        }

        val authorizationSource = when {
            !confirmed -> "拒绝或撤回"
            auth.riskClass == AuthorizationClass.READ_ONLY -> "自动·只读"
            decision == ConfirmDecision.ONCE -> "仅本次"
            decision == ConfirmDecision.TASK || taskTrusted -> "本轮任务"
            decision == ConfirmDecision.SESSION || sessionGranted -> "本次对话"
            else -> "单次确认"
        }
        val started = System.currentTimeMillis()
        val outcome = if (confirmed) {
            onEvent(StreamEvent.ToolStart(stepIndex, call.name, requestDetail.lines().last()))
            try {
                tools.execute(call) { line -> onEvent(StreamEvent.ToolOutput(stepIndex, line)) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                // 【必须兜住】工具内部任何异常（SQLite、文件权限、进程启动、解析……）
                // 以前会一路冒到 viewModelScope，直接崩掉整个 App。
                // 工具失败是常态，应该变成一条"这一步失败了"的回灌，让模型改路。
                ToolOutcome(
                    ok = false,
                    summary = "这一步出错了：${e.javaClass.simpleName}",
                    modelText = "错误：工具执行时抛出异常 ${e.javaClass.simpleName}: ${e.message?.take(200)}。" +
                        "请判断是否换个做法，或如实告诉用户这一步没成功。"
                )
            }
        } else {
            ToolOutcome(false, "已取消", "用户拒绝或收回了执行授权，不要重试，改口说明即可。")
        }
        val elapsed = System.currentTimeMillis() - started

        runCatching {
            audit.record(
                conversationId = conversationId,
                toolName = call.name,
                argsJson = call.argumentsJson,
                resultSummary = "[授权：$authorizationSource] ${outcome.summary}",
                riskLevel = auth.riskClass.name,
                confirmed = confirmed,
                ok = outcome.ok
            )
        }
        onEvent(
            StreamEvent.ToolResult(
                name = call.name,
                summary = outcome.summary,
                ok = outcome.ok && confirmed,
                stepIndex = stepIndex,
                elapsedMs = elapsed
            )
        )
        return outcome
    }

    /** 系统提示：基础提示 + 技能库（技能文件读盘，放到 IO 线程） */
    private suspend fun systemPrompt(): String = withContext(Dispatchers.IO) {
        val selected = prefs?.selectedAssistantId()
        val assistant = if (selected != null && assistants != null) assistants.byId(selected) else null
        val allowedSkills = assistant?.let { parseAllowlist(it.skillAllowlistJson) }
        val base = Prompts.system(Skills.promptSection(allowedSkills))
        if (assistant == null) base else buildString {
            append(base)
            append("\n\n## 当前自定义助手\n")
            append("名称：").append(assistant.name).append('\n')
            append("行为说明（与系统安全规则冲突时以安全规则为准）：\n")
            append(assistant.systemPrompt.take(4000))
        }
    }

    private suspend fun visibleToolSpecs(): List<com.myai.afterimage.provider.ToolSpec> {
        val all = tools.specs()
        val assistantId = prefs?.selectedAssistantId() ?: return all
        val assistant = assistants?.byId(assistantId) ?: return all
        val allow = parseAllowlist(assistant.toolAllowlistJson)
        return if (allow.isEmpty()) all else all.filter { it.name in allow }
    }

    private suspend fun activeForAssistant(): Pair<ActiveProvider, String>? {
        val selectedId = prefs?.selectedAssistantId()
        val assistant = selectedId?.let { assistants?.byId(it) }
        val provider = assistant?.defaultProviderId?.takeIf { it.isNotBlank() }?.let { preferred ->
            val config = providers.byId(preferred)
            val key = providers.keyOf(preferred)
            if (config != null && key != null) {
                ActiveProvider(
                    config = config,
                    apiKey = key,
                    preset = com.myai.afterimage.provider.ProviderDetector.resolve(config.preset, config.baseUrl)
                )
            } else {
                null
            }
        } ?: providers.active() ?: return null
        val model = assistant?.defaultModel?.takeIf { it.isNotBlank() } ?: provider.config.model
        return provider to model
    }

    private fun parseAllowlist(json: String): Set<String> = runCatching {
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
    }.getOrDefault(emptySet())

    /**
     * 提示词优化：把用户随手打的一句话改写成"清楚、具体、能执行"的指令。
     *
     * 【为什么单独走一次请求】它要的是"改写"而不是"回答"，用同一份系统提示会跑偏；
     * 这里给一个只有几十字的专用提示，且温度调低、输出上限 600 token —— 一次点击的成本
     * 大概是一次正常对话的几十分之一，用户点得放心。
     */
    suspend fun optimizePrompt(text: String): String? {
        val active = providers.active() ?: return null
        val provider = ProviderFactory.create(
            active.preset, active.config.baseUrl, active.apiKey, active.config.model
        )
        val sb = StringBuilder()
        var failed = false
        provider.stream(
            ChatRequest(
                model = active.config.model,
                messages = listOf(
                    ChatMsg.system(
                        "你是提示词改写器。把用户这句话改写成更清晰、具体、可执行的指令。" +
                            "保留原意与关键细节，补上必要的上下文与输出要求，不要扩展成新任务。" +
                            "只输出改写后的文本本身，不要解释、不要加引号、不要分点说明。"
                    ),
                    ChatMsg.user(text)
                ),
                maxTokens = 600,
                temperature = 0.3
            )
        ).collect { e ->
            when (e) {
                is StreamEvent.Delta -> sb.append(e.text)
                is StreamEvent.Failed -> failed = true
                else -> Unit
            }
        }
        if (failed) return null
        return sb.toString().trim().trim('"').ifBlank { null }
    }

    /**
     * 回灌给模型的工具结果上限。
     *
     * shell 一次能吐 8KB，12 轮就是近百 KB —— 大多数模型当场超上下文。
     * 掐头留尾是刻意的：开头通常是"我在干什么"，结尾通常是错误或结果，
     * 中间那些滚动的进度条丢掉不影响判断。完整输出仍然在任务卡里给人看。
     */
    private fun clampForModel(text: String, max: Int = 4000): String {
        if (text.length <= max) return text
        val half = max / 2
        return text.take(half) +
            "\n…（中间省略 ${text.length - max} 字，完整输出在任务卡里）…\n" +
            text.takeLast(half)
    }

    private fun describe(name: String, argsJson: String): String = when (name) {
        "liyan_add_record" -> "往记录里写一笔\n$argsJson"
        "shell_exec" -> {
            val cmd = runCatching { JSONObject(argsJson).optString("command") }.getOrDefault("")
            "在手机内置 Ubuntu 里执行：\n$cmd"
        }
        "file_write" -> {
            val path = runCatching { JSONObject(argsJson).optString("path") }.getOrDefault("")
            "写入文件：$path"
        }
        "file_copy" -> {
            val to = runCatching { JSONObject(argsJson).optString("to") }.getOrDefault("")
            "复制文件到：$to"
        }
        "file_delete" -> {
            val path = runCatching { JSONObject(argsJson).optString("path") }.getOrDefault("")
            "删除到回收目录：$path"
        }
        "file_move" -> {
            val o = runCatching { JSONObject(argsJson) }.getOrNull()
            "移动：${o?.optString("from").orEmpty()} → ${o?.optString("to").orEmpty()}"
        }
        "file_restore" -> {
            val path = runCatching { JSONObject(argsJson).optString("trash_path") }.getOrDefault("")
            "从回收目录恢复：$path"
        }
        else -> "执行 $name\n$argsJson"
    }

    /** 把一段 JSON 字符串安全地嵌进另一个 JSON（转义引号与换行） */
    private fun quote(s: String): String {
        val escaped = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        return "\"$escaped\""
    }

    private companion object {
        const val FLUSH_MS = 250L

        /**
         * 4 → 12：装包、跑脚本、修脚本再跑，一轮任务经常要十几步。
         * 上限存在只是为了不无限烧钱，正常任务摸不到。
         */
        const val MAX_TOOL_ROUNDS = 12
    }
}
