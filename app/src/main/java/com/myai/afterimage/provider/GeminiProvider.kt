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
 * Gemini 适配器（原生 API，不走它的 OpenAI 兼容层）。
 *
 * 差异点：
 *  1. 路径把模型名写进 URL：`/v1beta/models/{model}:streamGenerateContent?alt=sse`；
 *  2. 角色只有 `user` / `model`（没有 assistant）；
 *  3. 系统提示走 `systemInstruction`，不在 contents 里；
 *  4. 每一行 data 是一个完整的 JSON 对象，文字在 `candidates[0].content.parts[*].text`。
 */
class GeminiProvider(
    private val baseUrl: String,
    private val apiKey: String
) : Provider {

    override val preset = Presets.GEMINI

    override suspend fun stream(request: ChatRequest): Flow<StreamEvent> = flow {
        if (apiKey.isBlank()) {
            emit(StreamEvent.Failed(Net.ERR_NO_KEY, Net.messageOf(Net.ERR_NO_KEY)))
            return@flow
        }

        val url = baseUrl.trimEnd('/') +
            "/v1beta/models/${request.model}:streamGenerateContent?alt=sse"

        val httpRequest = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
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
                val seenTools = mutableSetOf<String>()
                body.source().use { src ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val line = src.readUtf8Line() ?: break
                        val frame = parser.feed(line) ?: continue
                        handleChunk(frame.data.trim(), seenTools).forEach { emit(it) }
                    }
                    parser.flush()?.let { f ->
                        handleChunk(f.data.trim(), seenTools).forEach { emit(it) }
                    }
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

        val contents = JSONArray()
        request.messages.filter { it.role != "system" }.forEach { m ->
            when (m.role) {
                "assistant" -> {
                    val parts = JSONArray()
                    if (m.content.isNotBlank()) parts.put(JSONObject().put("text", m.content))
                    parseOpenAiToolCalls(m.toolCallsJson).forEach { call ->
                        parts.put(
                            JSONObject().put(
                                "functionCall",
                                JSONObject()
                                    .put("name", call.name)
                                    .put("args", runCatching { JSONObject(call.argumentsJson) }
                                        .getOrDefault(JSONObject()))
                            )
                        )
                    }
                    contents.put(JSONObject().put("role", "model").put("parts", parts))
                }
                "tool" -> {
                    contents.put(
                        JSONObject()
                            .put("role", "user")
                            .put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put(
                                        "functionResponse",
                                        JSONObject()
                                            .put("name", m.toolName.orEmpty())
                                            .put("response", JSONObject().put("content", m.content))
                                    )
                                )
                            )
                    )
                }
                else -> {
                    val parts = JSONArray()
                    if (m.content.isNotBlank()) parts.put(JSONObject().put("text", m.content))
                    m.attachments.forEach { attachment ->
                        when {
                            !attachment.base64.isNullOrBlank() -> parts.put(
                                JSONObject().put(
                                    "inlineData",
                                    JSONObject()
                                        .put("mimeType", attachment.mimeType)
                                        .put("data", attachment.base64)
                                )
                            )
                            !attachment.textContent.isNullOrBlank() -> parts.put(
                                JSONObject().put(
                                    "text",
                                    "附件《${attachment.name}》内容：\n${attachment.textContent.take(120_000)}"
                                )
                            )
                        }
                    }
                    if (parts.length() == 0) {
                        parts.put(
                            JSONObject().put(
                                "text",
                                "用户附加了文件：" +
                                    m.attachments.joinToString("；") { "${it.name}（${it.mimeType}）" }
                            )
                        )
                    }
                    contents.put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", parts)
                    )
                }
            }
        }
        root.put("contents", contents)

        val system = request.messages.filter { it.role == "system" }
            .joinToString("\n\n") { it.content }
        if (system.isNotBlank()) {
            root.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))
            )
        }

        root.put(
            "generationConfig",
            JSONObject()
                .put("temperature", request.temperature)
                .put("maxOutputTokens", request.maxTokens)
        )
        if (request.tools.isNotEmpty()) {
            val declarations = JSONArray()
            request.tools.forEach { spec ->
                declarations.put(
                    JSONObject()
                        .put("name", spec.name)
                        .put("description", spec.description)
                        .put("parameters", runCatching { JSONObject(spec.parametersJson) }
                            .getOrDefault(JSONObject().put("type", "object")))
                )
            }
            root.put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
        }
        return root.toString()
    }

    private fun handleChunk(data: String, seenTools: MutableSet<String>): List<StreamEvent> {
        if (data.isEmpty() || data == "[DONE]") return emptyList()
        val out = mutableListOf<StreamEvent>()
        val obj = runCatching { JSONObject(data) }.getOrNull() ?: return out

        obj.optJSONObject("error")?.let { err ->
            out += StreamEvent.Failed(err.optInt("code", 0), err.optString("message", "服务端返回错误"))
            return out
        }

        val candidates = obj.optJSONArray("candidates")
        if (candidates != null && candidates.length() > 0) {
            val parts = candidates.getJSONObject(0)
                .optJSONObject("content")?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    parts.optJSONObject(i)?.optString("text")?.takeIf { it.isNotEmpty() }?.let {
                        out += StreamEvent.Delta(it)
                    }
                    val functionCall = parts.optJSONObject(i)?.optJSONObject("functionCall")
                    if (functionCall != null) {
                        val name = functionCall.optString("name")
                        val args = functionCall.optJSONObject("args") ?: JSONObject()
                        val signature = "$name:${args}"
                        if (name.isNotBlank() && seenTools.add(signature)) {
                            out += StreamEvent.ToolCalls(
                                listOf(
                                    ToolCall(
                                        id = "gemini_${java.util.UUID.randomUUID()}",
                                        name = name,
                                        argumentsJson = args.toString()
                                    )
                                )
                            )
                        }
                    }
                }
            }
        }

        obj.optJSONObject("usageMetadata")?.let { u ->
            val p = u.optInt("promptTokenCount", 0)
            val c = u.optInt("candidatesTokenCount", 0)
            if (p > 0 || c > 0) out += StreamEvent.Usage(p, c)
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
                id = call.optString("id").ifBlank { "gemini_${java.util.UUID.randomUUID()}" },
                name = name,
                argumentsJson = fn.optString("arguments").ifBlank { "{}" }
            )
        }
    }

    override suspend fun listModels(): List<String> {
        if (apiKey.isBlank()) return emptyList()
        val req = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/v1beta/models")
            .addHeader("x-goog-api-key", apiKey)
            .get()
            .build()
        return runCatching {
            Net.client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use emptyList()
                val arr = JSONObject(r.body?.string() ?: return@use emptyList()).optJSONArray("models")
                    ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.optString("name")?.removePrefix("models/")
                        ?.takeIf { it.isNotBlank() }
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
