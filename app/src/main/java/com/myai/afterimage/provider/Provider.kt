/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import kotlinx.coroutines.flow.Flow

/**
 * 一条对话消息（领域模型，与数据库实体解耦）。
 *
 * 后三个字段是给工具调用用的：OpenAI 协议要求把"模型要求调工具"的那条 assistant
 * 消息（含 tool_calls 原文）和"工具执行结果"的 tool 消息原样回传，
 * 否则第二轮上下文对不上，模型会重复调同一个工具。
 */
data class ChatMsg(
    val role: String,
    val content: String,
    val toolCallId: String? = null,
    val toolName: String? = null,
    /** 该 assistant 消息的 tool_calls 原样 JSON 数组 */
    val toolCallsJson: String? = null,
    val attachments: List<ChatAttachment> = emptyList()
) {
    companion object {
        fun system(text: String) = ChatMsg("system", text)
        fun user(text: String, attachments: List<ChatAttachment> = emptyList()) =
            ChatMsg("user", text, attachments = attachments)
        fun assistant(text: String) = ChatMsg("assistant", text)
        fun tool(id: String, name: String, text: String) =
            ChatMsg("tool", text, toolCallId = id, toolName = name)
    }
}

/**
 * 一次请求。
 *
 * `thinking` 默认关：操作类对话要快，且 P2 的工具路由在思考模式下有额外约束
 * （`tool_choice: required` 直接 400）。想开时由调用方显式打开。
 */
data class ChatRequest(
    val model: String,
    val messages: List<ChatMsg>,
    val maxTokens: Int = 2048,
    val temperature: Double = 0.7,
    val thinking: Boolean = false,
    /** 非空时下发工具定义；适配器负责转换成 OpenAI、Anthropic 或 Gemini 的原生协议。 */
    val tools: List<ToolSpec> = emptyList()
)

/** 流式事件：UI 只认这几种 */
sealed interface StreamEvent {
    data class Delta(val text: String) : StreamEvent
    data class Reasoning(val text: String) : StreamEvent
    data class Usage(val promptTokens: Int, val completionTokens: Int) : StreamEvent
    data class Failed(val code: Int, val message: String) : StreamEvent

    /** 模型要求调用工具（流结束时一次性给出，避免 UI 处理半截参数） */
    data class ToolCalls(val calls: List<ToolCall>) : StreamEvent

    /**
     * 某一步开始执行。
     *
     * 先发"开始"再发"结果"，界面才能把这一步显示成"正在跑"而不是凭空出现一行已完成记录。
     * 有 shell 之后一步可能跑十几秒，中间没有反馈会让人以为卡死。
     */
    data class ToolStart(
        val stepIndex: Int,
        val name: String,
        val detail: String
    ) : StreamEvent

    /** 命令的实时输出（逐行）。只用于展示，回灌给模型的是最终聚合结果 */
    data class ToolOutput(val stepIndex: Int, val line: String) : StreamEvent

    /** 工具执行结果的回声，用于在对话里留痕（任务卡按 stepIndex 排） */
    data class ToolResult(
        val name: String,
        val summary: String,
        val ok: Boolean,
        val stepIndex: Int = 0,
        val elapsedMs: Long = 0
    ) : StreamEvent

    /**
     * 需要用户确认才能执行的写操作。
     *
     * 【为什么要一个"请求"事件而不是直接弹窗】Repository 不知道 UI 长什么样；
     * 它只负责把"有一件事要你点头"这个事实抛出来，并挂起等待答复。
     * 这样确认流程可以换皮（对话框 / 底部条 / 通知），编排层不用改。
     *
     * [danger] 为真时（shell_exec 这类）界面按"危险操作"呈现，按钮文案与配色都不同 ——
     * 同样的确认框配同样的措辞，用户点几次之后就不过脑子了。
     */
    data class ConfirmRequest(
        val proposalId: String,
        val title: String,
        val detail: String,
        val danger: Boolean = false,
        /** 哪个工具在请求：界面据此给出"本次对话都允许"的选项 */
        val toolName: String = "",
        val riskClass: String = "",
        val riskLabel: String = "",
        val allowTaskScope: Boolean = true,
        val allowSessionScope: Boolean = true
    ) : StreamEvent

    data object Done : StreamEvent
}

data class ToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String
)


data class BalanceInfo(val currency: String, val total: Double, val available: Double)

/**
 * 厂商适配器。
 *
 * 约定：
 * - [stream] 不抛异常给 UI，一切失败都转成 [StreamEvent.Failed] 后结束；
 * - 取消协程即停止读流并关闭连接（`use` 负责）；
 * - 不做重试，重试策略在 Repository 层，避免同一请求被放大成三次扣费。
 */
interface Provider {
    val preset: ProviderPreset

    suspend fun stream(request: ChatRequest): Flow<StreamEvent>

    /** 设置页「测试连接」与模型下拉用；失败返回空表，不抛 */
    suspend fun listModels(): List<String>

    /** 只有部分厂商有余额接口；无则返回 null */
    suspend fun balance(): BalanceInfo? = null
}
