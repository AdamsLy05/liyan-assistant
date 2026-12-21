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
 * OpenAI 兼容适配器。
 *
 * 覆盖：DeepSeek / OpenAI / Moonshot(Kimi) / 通义(DashScope 兼容模式) / 智谱 /
 * OpenRouter / Ollama / 任意自建 vLLM 或 OneAPI 网关。
 *
 * 流式形状：`data: {"choices":[{"delta":{"content":"…"}}]}`，以 `data: [DONE]` 收尾。
 */
class OpenAiCompatProvider(
    presetRef: ProviderPreset,
    private val baseUrl: String,
    private val apiKey: String
) : Provider {

    // 构造函数参数不能与接口的 preset 同名，否则要额外的 override 修饰且易混淆
    override val preset: ProviderPreset = presetRef

    private val endpoint: String
        get() = baseUrl.trimEnd('/') + "/chat/completions"

    override suspend fun stream(request: ChatRequest): Flow<StreamEvent> = flow {
        if (apiKey.isBlank()) {
            emit(StreamEvent.Failed(Net.ERR_NO_KEY, Net.messageOf(Net.ERR_NO_KEY)))
            return@flow
        }

        val payload = buildPayload(request)
        val httpRequest = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toRequestBody(JSON))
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
                var sawDone = false
                val toolAcc = LinkedHashMap<Int, JSONObject>()

                body.source().use { src ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val line = src.readUtf8Line() ?: break
                        val frame = parser.feed(line) ?: continue
                        val data = frame.data.trim()
                        if (data.isEmpty()) continue
                        if (data == "[DONE]") {
                            sawDone = true
                            break
                        }
                        accumulateTools(data, toolAcc)
                        handleChunk(data).forEach { emit(it) }
                    }
                    if (!sawDone) parser.flush()?.let { f ->
                        if (f.data.isNotBlank()) handleChunk(f.data.trim()).forEach { emit(it) }
                    }
                }
                if (toolAcc.isNotEmpty()) {
                    val calls = toolAcc.values.map { o ->
                        ToolCall(
                            id = o.optString("id"),
                            name = o.optJSONObject("function")?.optString("name").orEmpty(),
                            argumentsJson = o.optJSONObject("function")?.optString("arguments").orEmpty()
                        )
                    }.filter { it.name.isNotBlank() }
                    if (calls.isNotEmpty()) emit(StreamEvent.ToolCalls(calls))
                }
                emit(StreamEvent.Done)
            }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            emit(Net.mapThrowable(e))
        }
        // 【必须切到 IO】flow 默认跑在 collect 的上下文里，而调用方是
        // ViewModel 的 Main —— 不切的话 execute() 直接抛 NetworkOnMainThreadException，
        // 表现就是"每次请求都失败、还都说是网络问题"。
    }.flowOn(kotlinx.coroutines.Dispatchers.IO)

    internal fun buildPayload(request: ChatRequest): String {
        val root = JSONObject()
        root.put("model", request.model)
        root.put("stream", true)
        root.put("temperature", request.temperature)
        root.put("max_tokens", request.maxTokens)

        val arr = JSONArray()
        request.messages.forEach { m ->
            val content: Any = if (m.attachments.isEmpty()) {
                m.content
            } else {
                JSONArray().apply {
                    if (m.content.isNotBlank()) {
                        put(JSONObject().put("type", "text").put("text", m.content))
                    }
                    m.attachments.forEach { attachment ->
                        when {
                            attachment.isImage && !attachment.base64.isNullOrBlank() -> put(
                                JSONObject()
                                    .put("type", "image_url")
                                    .put(
                                        "image_url",
                                        JSONObject().put(
                                            "url",
                                            "data:${attachment.mimeType};base64,${attachment.base64}"
                                        )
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
                            JSONObject()
                                .put("type", "text")
                                .put(
                                    "text",
                                    "用户附加了文件：" +
                                        m.attachments.joinToString("；") { "${it.name}（${it.mimeType}）" }
                                )
                        )
                    }
                }
            }
            val o = JSONObject().put("role", m.role).put("content", content)
            if (m.role == "tool") {
                o.put("tool_call_id", m.toolCallId ?: "")
            }
            // 带 tool_calls 的 assistant 消息必须原样回传，否则模型会重复调工具
            m.toolCallsJson?.let { o.put("tool_calls", JSONArray(it)) }
            arr.put(o)
        }
        root.put("messages", arr)

        if (request.tools.isNotEmpty()) {
            val tools = JSONArray()
            request.tools.forEach { spec ->
                tools.put(
                    JSONObject().put("type", "function").put(
                        "function",
                        JSONObject()
                            .put("name", spec.name)
                            .put("description", spec.description)
                            .put("parameters", runCatching { JSONObject(spec.parametersJson) }
                                .getOrDefault(JSONObject().put("type", "object")))
                    )
                )
            }
            root.put("tools", tools)
            root.put("tool_choice", "auto")
        }

        // DeepSeek 的思考开关是顶层 thinking 对象；其它兼容厂商多不认识 → 只在 deepseek 下发
        if (preset.id == Presets.DEEPSEEK.id) {
            root.put("thinking", JSONObject().put("type", if (request.thinking) "enabled" else "disabled"))
        }
        return root.toString()
    }

    /**
     * 累积 tool_calls 增量。
     *
     * OpenAI 的流式工具调用是**碎片**：index 定位是哪一次调用，id/name 只在第一片出现，
     * arguments 是拼起来的 JSON 字符串。必须按 index 合并，不能逐片当独立事件用。
     */
    private fun accumulateTools(json: String, acc: MutableMap<Int, JSONObject>) {
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return
        val choices = obj.optJSONArray("choices") ?: return
        if (choices.length() == 0) return
        val delta = choices.getJSONObject(0).optJSONObject("delta") ?: return
        val calls = delta.optJSONArray("tool_calls") ?: return

        for (i in 0 until calls.length()) {
            val c = calls.optJSONObject(i) ?: continue
            val index = c.optInt("index", i)
            val slot = acc.getOrPut(index) {
                JSONObject().put("id", "").put("function", JSONObject().put("name", "").put("arguments", ""))
            }
            c.optString("id").takeIf { it.isNotBlank() }?.let { slot.put("id", it) }
            val fn = c.optJSONObject("function") ?: continue
            val fnSlot = slot.getJSONObject("function")
            fn.optString("name").takeIf { it.isNotBlank() }?.let { fnSlot.put("name", it) }
            fn.optString("arguments").takeIf { it.isNotEmpty() }?.let { piece ->
                fnSlot.put("arguments", fnSlot.optString("arguments") + piece)
            }
        }
    }

    private fun handleChunk(json: String): List<StreamEvent> {
        val out = mutableListOf<StreamEvent>()
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return out

        // 有些网关在流中返回错误对象
        obj.optJSONObject("error")?.let { err ->
            val msg = err.optString("message", "服务端返回错误")
            out += StreamEvent.Failed(err.optInt("code", 0), msg)
            return out
        }

        val choices = obj.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
            val delta = choices.getJSONObject(0).optJSONObject("delta")
            delta?.optString("reasoning_content")?.takeIf { it.isNotEmpty() }?.let {
                out += StreamEvent.Reasoning(it)
            }
            delta?.optString("content")?.takeIf { it.isNotEmpty() }?.let {
                out += StreamEvent.Delta(it)
            }
        }

        obj.optJSONObject("usage")?.let { u ->
            val p = u.optInt("prompt_tokens", 0)
            val c = u.optInt("completion_tokens", 0)
            if (p > 0 || c > 0) out += StreamEvent.Usage(p, c)
        }
        return out
    }

    override suspend fun listModels(): List<String> {
        if (apiKey.isBlank()) return emptyList()
        val req = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/models")
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        return runCatching {
            Net.client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use emptyList()
                val text = r.body?.string() ?: return@use emptyList()
                val arr = JSONObject(text).optJSONArray("data") ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }
                }
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun balance(): BalanceInfo? {
        // 目前只有 DeepSeek 提供公开的余额接口，其余厂商返回 null（设置页不显示）
        if (preset.id != Presets.DEEPSEEK.id || apiKey.isBlank()) return null
        val req = Request.Builder()
            .url("https://api.deepseek.com/user/balance")
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        return runCatching {
            Net.client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val obj = JSONObject(r.body?.string() ?: return@use null)
                // 不用 !!：数组不存在时直接走 null 分支（06 §12.5）
                val infos = obj.optJSONArray("balance_infos") ?: return@use null
                val first = (0 until infos.length())
                    .mapNotNull { infos.optJSONObject(it) }
                    .firstOrNull() ?: return@use null
                BalanceInfo(
                    currency = first.optString("currency", "CNY"),
                    total = first.optString("total_balance", "0").toDoubleOrNull() ?: 0.0,
                    available = first.optString("available", "0").toDoubleOrNull() ?: 0.0
                )
            }
        }.getOrNull()
    }

    private fun readErrorMessage(code: Int, raw: String?): String {
        val detail = runCatching {
            val obj = JSONObject(raw ?: return@runCatching null)
            obj.optJSONObject("error")?.optString("message")
                ?: obj.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
        return detail?.take(160) ?: Net.messageOf(code)
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
