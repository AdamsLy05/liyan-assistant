/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import com.myai.afterimage.provider.sse.SseParser
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.coroutineContext

/**
 * Anthropic Messages 适配器。
 *
 * 与 OpenAI 的三处硬差异（踩过就知道，不能照抄）：
 *  1. `system` 是**顶层字段**，不能塞进 messages 里当一条 role=system；
 *  2. 鉴权是 `x-api-key` + 必带的 `anthropic-version`，不是 Bearer；
 *  3. 流式事件有类型，文字在 `event: content_block_delta` 的 `delta.text` 里。
 */
class AnthropicProvider(
    private val baseUrl: String,
    private val apiKey: String
) : Provider {

    override val preset = Presets.ANTHROPIC

    private val endpoint: String
        get() = baseUrl.trimEnd('/') + "/v1/messages"

    override suspend fun stream(request: ChatRequest): Flow<StreamEvent> = flow {
        if (apiKey.isBlank()) {
            emit(StreamEvent.Failed(Net.ERR_NO_KEY, Net.messageOf(Net.ERR_NO_KEY)))
            return@flow
        }

        val httpRequest = Request.Builder()
            .url(endpoint)
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(buildPayload(request).toRequestBody(JSON))
            .build()

        try {
            Net.client.newCall(httpRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    val raw = runCatching { response.body?.string() }.getOrNull()
                    emit(StreamEvent.Failed(response.code, readErrorMessage(response.code, raw)))
                    return@flow
                }
                val body = response.body
                if (body == null) {
                    emit(StreamEvent.Failed(Net.ERR_EMPTY, Net.messageOf(Net.ERR_EMPTY)))
                    return@flow
                }

                val parser = SseParser()
                val toolAcc = LinkedHashMap<Int, JSONObject>()
                body.source().use { src ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val line = src.readUtf8Line() ?: break
                        val frame = parser.feed(line) ?: continue
                        handleFrame(frame.event, frame.data.trim(), toolAcc).forEach { emit(it) }
                    }
                    parser.flush()?.let { f ->
                        handleFrame(f.event, f.data.trim(), toolAcc).forEach { emit(it) }
                    }
                }
                if (toolAcc.isNotEmpty()) {
                    val calls = toolAcc.values.mapNotNull { o ->
                        val name = o.optString("name")
                        if (name.isBlank()) null else ToolCall(
                            id = o.optString("id").ifBlank {
                                "anthropic_${java.util.UUID.randomUUID()}"
                            },
                            name = name,
                            argumentsJson = o.optString("input").ifBlank { "{}" }
                        )
                    }
                    if (calls.isNotEmpty()) emit(StreamEvent.ToolCalls(calls))
                }
                emit(StreamEvent.Done)
            }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            emit(Net.mapThrowable(e))
        }
        // flow 默认继承 collect 的上下文（ViewModel 的 Main），不切 IO 会抛
        // NetworkOnMainThreadException —— 见 OpenAiCompatProvider 里的同一处注释
    }.flowOn(kotlinx.coroutines.Dispatchers.IO)

    internal fun buildPayload(request: ChatRequest): String {
        val root = JSONObject()
        root.put("model", request.model)
        root.put("max_tokens", request.maxTokens)
        root.put("stream", true)
        root.put("temperature", request.temperature)

        val system = request.messages.filter { it.role == "system" }
            .joinToString("\n\n") { it.content }
        if (system.isNotBlank()) root.put("system", system)

        val arr = JSONArray()
        val messages = request.messages.filter { it.role != "system" }
        var index = 0
        while (index < messages.size) {
            val m = messages[index]
            when (m.role) {
                "assistant" -> {
                    val blocks = JSONArray()
                    if (m.content.isNotBlank()) {
                        blocks.put(JSONObject().put("type", "text").put("text", m.content))
                    }
                    parseOpenAiToolCalls(m.toolCallsJson).forEach { call ->
                        blocks.put(
                            JSONObject()
                                .put("type", "tool_use")
                                .put("id", call.id)
                                .put("name", call.name)
                                .put("input", runCatching { JSONObject(call.argumentsJson) }
                                    .getOrDefault(JSONObject()))
                        )
                    }
                    arr.put(JSONObject().put("role", "assistant").put("content", blocks))
                    index++
                }
                "tool" -> {
                    val blocks = JSONArray()
                    while (index < messages.size && messages[index].role == "tool") {
                        val tool = messages[index]
                        blocks.put(
                            JSONObject()
                                .put("type", "tool_result")
                                .put("tool_use_id", tool.toolCallId.orEmpty())
                                .put("content", tool.content)
                        )
                        index++
                    }
                    arr.put(JSONObject().put("role", "user").put("content", blocks))
                }
                else -> {
                    val content: Any = if (m.role == "user" && m.attachments.isNotEmpty()) {
                        JSONArray().apply {
                            if (m.content.isNotBlank()) {
                                put(JSONObject().put("type", "text").put("text", m.content))
                            }
                            m.attachments.forEach { attachment ->
                                when {
                                    attachment.isImage && !attachment.base64.isNullOrBlank() -> put(
                                        JSONObject()
                                            .put("type", "image")
                                            .put(
                                                "source",
                                                JSONObject()
                                                    .put("type", "base64")
                                                    .put("media_type", attachment.mimeType)
                                                    .put("data", attachment.base64)
                                            )
                                    )
                                    !attachment.textContent.isNullOrBlank() -> put(
                                        JSONObject()
                                            .put("type", "text")
                                            .put(
                                                "text",
                                                "附件《${attachment.name}》内容：\n${attachment.textContent.take(120_000)}"
                                            )
                                    )
                                }
                            }
                            if (length() == 0) {
                                put(
                                    JSONObject().put("type", "text").put(
                                        "text",
                                        "用户附加了文件：" +
                                            m.attachments.joinToString("；") { "${it.name}（${it.mimeType}）" }
                                    )
                                )
                            }
                        }
                    } else {
                        m.content
                    }
                    arr.put(JSONObject().put("role", m.role).put("content", content))
                    index++
                }
            }
        }
        root.put("messages", arr)
        if (request.tools.isNotEmpty()) {
            val tools = JSONArray()
            request.tools.forEach { spec ->
                tools.put(
                    JSONObject()
                        .put("name", spec.name)
                        .put("description", spec.description)
                        .put("input_schema", runCatching { JSONObject(spec.parametersJson) }
                            .getOrDefault(JSONObject().put("type", "object")))
                )
            }
            root.put("tools", tools)
        }
        return root.toString()
    }

    private fun handleFrame(
        event: String?,
        data: String,
        toolAcc: MutableMap<Int, JSONObject>
    ): List<StreamEvent> {
        if (data.isEmpty() || data == "[DONE]") return emptyList()
        val out = mutableListOf<StreamEvent>()
        val obj = runCatching { JSONObject(data) }.getOrNull() ?: return out

        when (event) {
            "content_block_start" -> {
                val block = obj.optJSONObject("content_block")
                if (block?.optString("type") == "tool_use") {
                    val index = obj.optInt("index")
                    toolAcc[index] = JSONObject()
                        .put("id", block.optString("id"))
                        .put("name", block.optString("name"))
                        .put("input", "")
                }
            }
            "content_block_delta" -> {
                val delta = obj.optJSONObject("delta") ?: return out
                when (delta.optString("type")) {
                    "text_delta" -> delta.optString("text").takeIf { it.isNotEmpty() }
                        ?.let { out += StreamEvent.Delta(it) }
                    "thinking_delta" -> delta.optString("thinking").takeIf { it.isNotEmpty() }
                        ?.let { out += StreamEvent.Reasoning(it) }
                    "input_json_delta" -> {
                        val index = obj.optInt("index")
                        val slot = toolAcc.getOrPut(index) { JSONObject().put("input", "") }
                        slot.put("input", slot.optString("input") + delta.optString("partial_json"))
                    }
                }
            }
            "message_start" -> {
                val usage = obj.optJSONObject("message")?.optJSONObject("usage")
                val p = usage?.optInt("input_tokens", 0) ?: 0
                if (p > 0) out += StreamEvent.Usage(p, 0)
            }
            "message_delta" -> {
                val usage = obj.optJSONObject("usage")
                val c = usage?.optInt("output_tokens", 0) ?: 0
                if (c > 0) out += StreamEvent.Usage(0, c)
            }
            "error" -> {
                val err = obj.optJSONObject("error")
                out += StreamEvent.Failed(0, err?.optString("message") ?: "服务端返回错误")
            }
            else -> Unit
        }
        return out
    }

    private fun parseOpenAiToolCalls(raw: String?): List<ToolCall> {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { index ->
            val call = arr.optJSONObject(index) ?: return@mapNotNull null
            val fn = call.optJSONObject("function") ?: return@mapNotNull null
            val name = fn.optString("name")
            if (name.isBlank()) null else ToolCall(
                id = call.optString("id").ifBlank { "anthropic_${java.util.UUID.randomUUID()}" },
                name = name,
                argumentsJson = fn.optString("arguments").ifBlank { "{}" }
            )
        }
    }

    override suspend fun listModels(): List<String> {
        if (apiKey.isBlank()) return emptyList()
        val req = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/v1/models")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .get()
            .build()
        return runCatching {
            Net.client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use emptyList()
                val arr = JSONObject(r.body?.string() ?: return@use emptyList()).optJSONArray("data")
                    ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun readErrorMessage(code: Int, raw: String?): String {
        val detail = runCatching {
            val obj = JSONObject(raw ?: return@runCatching null)
            obj.optJSONObject("error")?.optString("message")
        }.getOrNull()
        return detail?.take(160) ?: Net.messageOf(code)
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
