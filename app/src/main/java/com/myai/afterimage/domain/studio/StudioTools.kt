/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.studio

import com.myai.afterimage.data.StudioRepository
import com.myai.afterimage.domain.tools.ToolOutcome
import com.myai.afterimage.provider.Net
import com.myai.afterimage.provider.RiskLevel
import com.myai.afterimage.provider.ToolCall
import com.myai.afterimage.provider.ToolSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder

/**
 * 将已启用的声明式扩展接入统一 Tool Registry。
 *
 * 外部 HTTP 调用始终标记为 DANGER：即使只是 GET，也可能把用户输入带出设备，
 * 因此必须逐次确认，不进入“本会话免询问”的授权缓存。
 */
class StudioTools(private val repository: StudioRepository) {

    suspend fun specs(): List<ToolSpec> = repository.enabledExtensions().flatMap { entity ->
        runCatching {
            val manifest = ExtensionManifest.parse(entity.manifestJson).getOrThrow()
            manifest.tools.map { it.toSpec() }
        }.getOrDefault(emptyList())
    }

    suspend fun execute(call: ToolCall): ToolOutcome? = withContext(Dispatchers.IO) {
        val match = repository.enabledExtensions().firstNotNullOfOrNull { entity ->
            val manifest = runCatching { ExtensionManifest.parse(entity.manifestJson).getOrThrow() }.getOrNull()
                ?: return@firstNotNullOfOrNull null
            val tool = manifest.tools.firstOrNull { it.name == call.name } ?: return@firstNotNullOfOrNull null
            Triple(entity, manifest, tool)
        } ?: return@withContext null
        val (entity, manifest, selectedTool) = match
        when (selectedTool.executor) {
            "builtin.inbox_digest" -> inboxDigest()
            "builtin.activity_digest" -> activityDigest()
            "http-json" -> httpJson(manifest, selectedTool, call.argumentsJson, entity.id)
            "mcp-http" -> mcpHttp(manifest, selectedTool, call.argumentsJson, entity.id)
            else -> ToolOutcome(false, "执行器不可用", "错误：未知执行器 ${selectedTool.executor}")
        }
    }

    suspend fun test(extensionId: String): ToolOutcome = withContext(Dispatchers.IO) {
        val entity = repository.extensions().firstOrNull { it.id == extensionId }
            ?: return@withContext ToolOutcome(false, "扩展不存在", "错误：找不到扩展")
        val manifest = ExtensionManifest.parse(entity.manifestJson).getOrElse {
            return@withContext ToolOutcome(false, "清单损坏", "错误：${it.message?.take(120)}")
        }
        when (manifest.tool.executor) {
            "builtin.inbox_digest" -> ToolOutcome(true, "内建能力可用", "收件箱摘要执行器可用。")
            "builtin.activity_digest" -> ToolOutcome(true, "内建能力可用", "活动回顾执行器可用。")
            "mcp-http" -> McpClient.call(
                url = manifest.tool.urlTemplate,
                token = repository.credential(extensionId),
                remoteToolName = manifest.tool.remoteName.orEmpty(),
                argumentsJson = "{}"
            ).fold(
                onSuccess = {
                    ToolOutcome(
                        ok = !it.isError,
                        summary = if (it.isError) "MCP 工具返回错误" else "MCP 连接与调用成功",
                        modelText = it.text
                    )
                },
                onFailure = {
                    repository.setExtensionError(extensionId, it.message)
                    ToolOutcome(false, "MCP 连接失败", "错误：${it.message?.take(180)}")
                }
            )
            else -> httpJson(manifest, manifest.tool, """{"input":"test"}""", extensionId)
        }
    }

    private suspend fun inboxDigest(): ToolOutcome {
        val items = repository.inbox(20)
        if (items.isEmpty()) return ToolOutcome(true, "收件箱为空", "统一收件箱目前没有条目。")
        val text = items.joinToString("\n") { item ->
            "- [${item.kind}] ${item.title}：${item.content.replace('\n', ' ').take(90)}"
        }
        return ToolOutcome(true, "读取了 ${items.size} 条收件箱内容", "最近收件箱条目：\n$text")
    }

    private suspend fun activityDigest(): ToolOutcome {
        val events = repository.activity(30)
        if (events.isEmpty()) return ToolOutcome(true, "暂无活动", "活动日志目前为空。")
        val text = events.joinToString("\n") { event ->
            "- ${event.module}/${event.action}：${event.summary}${if (event.ok) "" else "（失败）"}"
        }
        return ToolOutcome(true, "读取了 ${events.size} 条活动", "最近活动：\n$text")
    }

    private suspend fun httpJson(
        manifest: ExtensionManifest,
        tool: ExtensionToolDefinition,
        argumentsJson: String,
        extensionId: String
    ): ToolOutcome {
        val input = runCatching {
            JSONObject(argumentsJson).optString("input").trim()
        }.getOrDefault("")
        if (input.length > MAX_INPUT_CHARS) {
            return ToolOutcome(false, "输入过长", "错误：单次输入不能超过 $MAX_INPUT_CHARS 字符")
        }
        val encoded = URLEncoder.encode(input, Charsets.UTF_8.name())
        val url = tool.urlTemplate
            .replace("{input}", encoded)
            .replace("{query}", encoded)
        val token = if (tool.auth == "bearer") repository.credential(extensionId) else null
        if (tool.auth == "bearer" && token.isNullOrBlank()) {
            return ToolOutcome(false, "缺少凭证", "错误：Token 缺失，请重新保存扩展凭证")
        }

        val body = if (tool.method == "POST") {
            JSONObject().put("input", input).toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
        } else null
        val request = Request.Builder()
            .url(url)
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .header("Accept", "application/json, text/plain")
            .method(tool.method, body)
            .build()

        return runCatching {
            Net.client.newCall(request).execute().use { response ->
                val stream = response.body?.byteStream()
                    ?: return@use ToolOutcome(false, "空响应", "错误：服务端没有返回内容")
                val bytes = readLimited(stream, MAX_RESPONSE_BYTES)
                val text = bytes.toString(Charsets.UTF_8).trim()
                if (!response.isSuccessful) {
                    repository.setExtensionError(extensionId, "HTTP ${response.code}")
                    ToolOutcome(
                        false,
                        "连接器返回 HTTP ${response.code}",
                        "错误：HTTP ${response.code} ${text.take(300)}"
                    )
                } else {
                    repository.setExtensionError(extensionId, null)
                    ToolOutcome(
                        true,
                        "${manifest.name} 已响应",
                        text.take(MAX_MODEL_CHARS).ifBlank { "成功，但响应为空。" }
                    )
                }
            }
        }.getOrElse {
            repository.setExtensionError(extensionId, it.message)
            ToolOutcome(false, "扩展请求失败", "错误：${it.javaClass.simpleName}: ${it.message?.take(120)}")
        }
    }

    private suspend fun mcpHttp(
        manifest: ExtensionManifest,
        tool: ExtensionToolDefinition,
        argumentsJson: String,
        extensionId: String
    ): ToolOutcome = McpClient.call(
        url = tool.urlTemplate,
        token = if (tool.auth == "bearer") repository.credential(extensionId) else null,
        remoteToolName = tool.remoteName.orEmpty(),
        argumentsJson = argumentsJson
    ).fold(
        onSuccess = {
            repository.setExtensionError(extensionId, if (it.isError) "MCP tool error" else null)
            ToolOutcome(
                ok = !it.isError,
                summary = if (it.isError) "${manifest.name} 返回工具错误" else "${manifest.name} 已响应",
                modelText = it.text.take(MAX_MODEL_CHARS)
            )
        },
        onFailure = {
            repository.setExtensionError(extensionId, it.message)
            ToolOutcome(false, "MCP 请求失败", "错误：${it.javaClass.simpleName}: ${it.message?.take(180)}")
        }
    )

    private fun readLimited(stream: java.io.InputStream, limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val read = stream.read(buffer, 0, minOf(buffer.size, limit - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun ExtensionToolDefinition.toSpec(): ToolSpec = ToolSpec(
        name = name,
        description = description + "（外部扩展；执行前需要用户确认，响应会被限制大小）",
        parametersJson = inputSchemaJson,
        risk = if (executor.startsWith("builtin.")) RiskLevel.READ else RiskLevel.DANGER
    )

    private companion object {
        const val MAX_INPUT_CHARS = 20_000
        const val MAX_RESPONSE_BYTES = 1_048_576
        const val MAX_MODEL_CHARS = 16_000
    }
}
