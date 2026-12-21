/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.myai.afterimage.provider.ChatAttachment
import com.myai.afterimage.provider.StreamEvent
import com.myai.afterimage.system.ChatTaskService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PersistedToolStep(
    val index: Int,
    val name: String,
    val summary: String,
    val ok: Boolean,
    val elapsedMs: Long,
    val running: Boolean,
    val output: String
)

data class ChatTaskSnapshot(
    val conversationId: Long? = null,
    val running: Boolean = false,
    val status: String = "idle",
    val startedAt: Long = 0,
    val updatedAt: Long = 0,
    val pendingConfirm: StreamEvent.ConfirmRequest? = null,
    val steps: List<PersistedToolStep> = emptyList(),
    val message: String? = null
) {
    val recoverable: Boolean
        get() = !running && status in setOf("interrupted", "failed", "cancelled")
}

/**
 * 应用级聊天任务运行时。
 *
 * Page/ViewModel 只订阅事件与快照，不拥有任务 Job；因此切页、退回桌面和 Activity
 * 重建都不会取消正在执行的模型/工具链。前台服务负责运行期保活，快照负责进程被杀后的恢复提示。
 */
class ChatTaskRuntime(
    private val context: Context,
    private val chat: ChatRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val snapshotFile = File(context.filesDir, "chat-task.json")
    private var job: Job? = null

    private val _events = MutableSharedFlow<StreamEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<StreamEvent> = _events.asSharedFlow()

    private val _snapshot = MutableStateFlow(loadSnapshot())
    val snapshot: StateFlow<ChatTaskSnapshot> = _snapshot.asStateFlow()

    init {
        val saved = _snapshot.value
        if (saved.running) {
            updateSnapshot(
                saved.copy(
                    running = false,
                    status = "interrupted",
                    updatedAt = System.currentTimeMillis(),
                    pendingConfirm = null,
                    message = "上次任务在进程退出时中断，可在消息中重试。"
                )
            )
        }
    }

    fun send(conversationId: Long, text: String, attachments: List<ChatAttachment>) {
        start(conversationId) { emit ->
            chat.send(conversationId, text, attachments, emit)
        }
    }

    fun retry(conversationId: Long) {
        start(conversationId) { emit ->
            chat.retry(conversationId, emit)
        }
    }

    private fun start(conversationId: Long, block: suspend ((StreamEvent) -> Unit) -> SendResult) {
        if (job?.isActive == true) return
        val now = System.currentTimeMillis()
        updateSnapshot(
            ChatTaskSnapshot(
                conversationId = conversationId,
                running = true,
                status = "running",
                startedAt = now,
                updatedAt = now
            )
        )
        runCatching { ChatTaskService.start(context) }
        job = scope.launch {
            var failed: StreamEvent.Failed? = null
            var failureEmitted = false
            try {
                val result = block { event ->
                    onEvent(event)
                    _events.tryEmit(event)
                    if (event is StreamEvent.Failed) {
                        failed = event
                        failureEmitted = true
                    }
                }
                failed = result.failed ?: failed
                if (result.failed != null && !failureEmitted) {
                    _events.tryEmit(result.failed)
                }
                updateSnapshot(
                    _snapshot.value.copy(
                        running = false,
                        status = if (failed == null) "completed" else "failed",
                        updatedAt = System.currentTimeMillis(),
                        pendingConfirm = null,
                        message = failed?.message
                    )
                )
                _events.tryEmit(StreamEvent.Done)
            } catch (e: CancellationException) {
                updateSnapshot(
                    _snapshot.value.copy(
                        running = false,
                        status = "cancelled",
                        updatedAt = System.currentTimeMillis(),
                        pendingConfirm = null,
                        message = "任务已停止"
                    )
                )
                _events.tryEmit(StreamEvent.Done)
                throw e
            } catch (e: Throwable) {
                val failure = StreamEvent.Failed(
                    -1,
                    "任务执行失败：${e.javaClass.simpleName}: ${e.message?.take(160)}"
                )
                _events.tryEmit(failure)
                updateSnapshot(
                    _snapshot.value.copy(
                        running = false,
                        status = "failed",
                        updatedAt = System.currentTimeMillis(),
                        pendingConfirm = null,
                        message = failure.message
                    )
                )
                _events.tryEmit(StreamEvent.Done)
            } finally {
                job = null
            }
        }
    }

    fun answerConfirm(proposalId: String, decision: ConfirmDecision) {
        chat.answerConfirm(proposalId, decision)
        val current = _snapshot.value
        if (current.pendingConfirm?.proposalId == proposalId) {
            updateSnapshot(current.copy(pendingConfirm = null, updatedAt = System.currentTimeMillis()))
        }
    }

    fun stop() {
        val pending = _snapshot.value.pendingConfirm
        if (pending != null) chat.answerConfirm(pending.proposalId, ConfirmDecision.DENY)
        job?.cancel()
        job = null
        val current = _snapshot.value
        if (current.running) {
            updateSnapshot(
                current.copy(
                    running = false,
                    status = "cancelled",
                    updatedAt = System.currentTimeMillis(),
                    pendingConfirm = null,
                    message = "任务已停止"
                )
            )
        }
    }

    fun clearRecoverable(conversationId: Long? = null) {
        val current = _snapshot.value
        if (current.running) return
        if (conversationId != null && current.conversationId != conversationId) return
        updateSnapshot(ChatTaskSnapshot())
    }

    private fun onEvent(event: StreamEvent) {
        val current = _snapshot.value
        val next = when (event) {
            is StreamEvent.ConfirmRequest -> current.copy(
                pendingConfirm = event,
                updatedAt = System.currentTimeMillis()
            )
            is StreamEvent.ToolStart -> current.copy(
                steps = current.steps + PersistedToolStep(
                    index = event.stepIndex,
                    name = event.name,
                    summary = event.detail,
                    ok = true,
                    elapsedMs = 0,
                    running = true,
                    output = ""
                ),
                updatedAt = System.currentTimeMillis()
            )
            is StreamEvent.ToolOutput -> current.copy(
                steps = current.steps.map { step ->
                    if (step.index == event.stepIndex)
                        step.copy(output = (step.output + event.line + "\n").takeLast(6000))
                    else step
                },
                updatedAt = System.currentTimeMillis()
            )
            is StreamEvent.ToolResult -> current.copy(
                steps = current.steps.map { step ->
                    if (step.index == event.stepIndex)
                        step.copy(
                            ok = event.ok,
                            summary = event.summary,
                            elapsedMs = event.elapsedMs,
                            running = false
                        )
                    else step
                },
                updatedAt = System.currentTimeMillis()
            )
            is StreamEvent.Failed -> current.copy(
                status = "running",
                message = event.message,
                updatedAt = System.currentTimeMillis()
            )
            else -> current.copy(updatedAt = System.currentTimeMillis())
        }
        updateSnapshot(next)
    }

    @Synchronized
    private fun updateSnapshot(value: ChatTaskSnapshot) {
        _snapshot.value = value
        runCatching { snapshotFile.writeText(toJson(value).toString()) }
    }

    private fun loadSnapshot(): ChatTaskSnapshot {
        if (!snapshotFile.isFile) return ChatTaskSnapshot()
        return runCatching {
            val o = JSONObject(snapshotFile.readText())
            ChatTaskSnapshot(
                conversationId = o.optLong("conversationId").takeIf { it > 0 },
                running = o.optBoolean("running"),
                status = o.optString("status", "idle"),
                startedAt = o.optLong("startedAt"),
                updatedAt = o.optLong("updatedAt"),
                steps = o.optJSONArray("steps").toSteps(),
                message = o.optString("message").takeIf { it.isNotBlank() }
            )
        }.getOrDefault(ChatTaskSnapshot())
    }

    private fun toJson(value: ChatTaskSnapshot): JSONObject {
        val steps = JSONArray()
        value.steps.forEach { step ->
            steps.put(
                JSONObject()
                    .put("index", step.index)
                    .put("name", step.name)
                    .put("summary", step.summary)
                    .put("ok", step.ok)
                    .put("elapsedMs", step.elapsedMs)
                    .put("running", step.running)
                    .put("output", step.output)
            )
        }
        return JSONObject()
            .put("conversationId", value.conversationId ?: 0)
            .put("running", value.running)
            .put("status", value.status)
            .put("startedAt", value.startedAt)
            .put("updatedAt", value.updatedAt)
            .put("message", value.message.orEmpty())
            .put("steps", steps)
    }

    private fun JSONArray?.toSteps(): List<PersistedToolStep> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val o = optJSONObject(i) ?: continue
                add(
                    PersistedToolStep(
                        index = o.optInt("index"),
                        name = o.optString("name"),
                        summary = o.optString("summary"),
                        ok = o.optBoolean("ok"),
                        elapsedMs = o.optLong("elapsedMs"),
                        running = o.optBoolean("running"),
                        output = o.optString("output")
                    )
                )
            }
        }
    }
}

