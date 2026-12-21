/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.studio

import com.myai.afterimage.provider.EndpointPolicy
import com.myai.afterimage.provider.Net
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.atomic.AtomicLong

data class McpServerInfo(
    val name: String,
    val version: String,
    val tools: List<ExtensionToolDefinition>
)

data class McpCallResult(
    val text: String,
    val isError: Boolean
)

/**
 * 最小但真实的 MCP Streamable HTTP 客户端。
 *
 * 只连接用户明确填写的远程 HTTPS 服务；每次调用都完成 initialize →
 * notifications/initialized → tools/call，避免把“拿到工具列表”冒充“可以调用”。
 * 不启动本地 npm/Python/Shell 服务，也不执行服务器返回的代码。
 */
object McpClient {
    private const val PROTOCOL_VERSION = "2025-03-26"
    private const val MAX_RESPONSE_BYTES = 1_048_576
    private val ids = AtomicLong(1)

    suspend fun discover(url: String, token: String?): Result<McpServerInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val endpoint = requireEndpoint(url)
                val session = Session(endpoint, token?.trim()?.ifBlank { null })
                val initialized = session.request(
                    "initialize",
                    JSONObject()
                        .put("protocolVersion", PROTOCOL_VERSION)
                        .put("capabilities", JSONObject())
                        .put(
                            "clientInfo",
                            JSONObject().put("name", "理砚").put("version", "1.0.0")
                        )
                )
                session.notify("notifications/initialized", JSONObject())
                val server = initialized.optJSONObject("serverInfo")
                val result = session.request("tools/list", JSONObject())
                val tools = parseTools(result.optJSONArray("tools"), endpoint, token != null)
                McpServerInfo(
                    name = server?.optString("name")?.trim()?.ifBlank { null } ?: URI(endpoint).host,
                    version = server?.optString("version")?.trim()?.ifBlank { "unknown" } ?: "unknown",
                    tools = tools
                )
            }
        }

    suspend fun call(
        url: String,
        token: String?,
        remoteToolName: String,
        argumentsJson: String
    ): Result<McpCallResult> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = requireEndpoint(url)
            val args = runCatching { JSONObject(argumentsJson.ifBlank { "{}" }) }
                .getOrElse { error("工具参数必须是 JSON 对象") }
            val session = Session(endpoint, token?.trim()?.ifBlank { null })
            session.request(
                "initialize",
                JSONObject()
                    .put("protocolVersion", PROTOCOL_VERSION)
                    .put("capabilities", JSONObject())
                    .put("clientInfo", JSONObject().put("name", "理砚").put("version", "1.0.0"))
            )
            session.notify("notifications/initialized", JSONObject())
            val result = session.request(
                "tools/call",
                JSONObject().put("name", remoteToolName).put("arguments", args)
            )
            McpCallResult(
                text = flattenContent(result),
                isError = result.optBoolean("isError", false)
            )
        }
    }

    fun toManifest(url: String, info: McpServerInfo, usesToken: Boolean): ExtensionManifest {
        val endpoint = requireEndpoint(url)
        val host = URI(endpoint).host.lowercase()
        val idSuffix = host.replace(Regex("[^a-z0-9]+"), "-").trim('-').take(38)
        val id = "liyan.connector.mcp.$idSuffix"
        val used = mutableSetOf<String>()
        val tools = info.tools.take(24).map { tool ->
            var candidate = "ext_mcp_" + tool.remoteName.orEmpty()
                .lowercase()
                .replace(Regex("[^a-z0-9_]+"), "_")
                .trim('_')
                .take(44)
                .ifBlank { "tool" }
            var suffix = 2
            while (!used.add(candidate)) {
                candidate = candidate.take(49) + "_" + suffix++
            }
            tool.copy(name = candidate, urlTemplate = endpoint, auth = if (usesToken) "bearer" else "none")
        }
        require(tools.isNotEmpty()) { "服务没有声明任何 MCP 工具" }
        return ExtensionManifest(
            id = id,
            name = info.name.take(48),
            version = "1.0.0",
            author = "MCP · $host".take(64),
            description = "远程 MCP 服务，共发现 ${tools.size} 个工具。调用前会再次确认。",
            minAppVersion = "1.0.0",
            apiVersion = ExtensionManifestValidator.CURRENT_EXTENSION_API,
            kind = ExtensionKind.CONNECTOR,
            permissions = setOf("network.read"),
            dependencies = emptyList(),
            tool = tools.first(),
            tools = tools
        )
    }

    internal fun parseTools(
        array: JSONArray?,
        endpoint: String,
        usesToken: Boolean
    ): List<ExtensionToolDefinition> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val remoteName = item.optString("name").trim()
                if (remoteName.isBlank()) continue
                val schema = item.optJSONObject("inputSchema")
                    ?.takeIf { it.optString("type") == "object" }
                    ?.toString()
                    ?: """{"type":"object","properties":{}}"""
                add(
                    ExtensionToolDefinition(
                        name = "ext_mcp_placeholder",
                        description = item.optString("description").trim()
                            .ifBlank { "远端 MCP 工具 $remoteName" }
                            .take(220),
                        executor = "mcp-http",
                        method = "POST",
                        urlTemplate = endpoint,
                        auth = if (usesToken) "bearer" else "none",
                        remoteName = remoteName.take(128),
                        inputSchemaJson = schema
                    )
                )
            }
        }
    }

    internal fun flattenContent(result: JSONObject): String {
        val content = result.optJSONArray("content") ?: return result.toString().take(16_000)
        val parts = mutableListOf<String>()
        for (i in 0 until content.length()) {
            val block = content.optJSONObject(i) ?: continue
            when (block.optString("type")) {
                "text" -> block.optString("text").takeIf { it.isNotBlank() }?.let(parts::add)
                "resource" -> block.optJSONObject("resource")
                    ?.optString("text")
                    ?.takeIf { it.isNotBlank() }
                    ?.let(parts::add)
                else -> parts += "[${block.optString("type", "未知内容")}]"
            }
        }
        return parts.joinToString("\n").ifBlank { result.toString() }.take(16_000)
    }

    private fun requireEndpoint(raw: String): String {
        val endpoint = raw.trim()
        EndpointPolicy.checkBaseUrl(endpoint)?.let { error(it) }
        val uri = URI(endpoint)
        require(uri.scheme.equals("https", true)) { "MCP 服务必须使用 HTTPS" }
        require(!uri.host.isNullOrBlank()) { "MCP 服务地址缺少主机名" }
        return endpoint
    }

    private class Session(private val endpoint: String, private val token: String?) {
        private var sessionId: String? = null

        fun request(method: String, params: JSONObject): JSONObject {
            val id = ids.getAndIncrement()
            val payload = JSONObject()
                .put("jsonrpc", "2.0")
                .put("id", id)
                .put("method", method)
                .put("params", params)
            val response = send(payload, expectBody = true)
            val objectResponse = parseResponseObject(response)
            objectResponse.optJSONObject("error")?.let {
                error("MCP ${it.optInt("code")}: ${it.optString("message").take(160)}")
            }
            return objectResponse.optJSONObject("result") ?: JSONObject()
        }

        fun notify(method: String, params: JSONObject) {
            val payload = JSONObject()
                .put("jsonrpc", "2.0")
                .put("method", method)
                .put("params", params)
            send(payload, expectBody = false)
        }

        private fun send(payload: JSONObject, expectBody: Boolean): String {
            val body = payload.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .post(body)
                .header("Accept", "application/json, text/event-stream")
                .header("Content-Type", "application/json")
                .header("MCP-Protocol-Version", PROTOCOL_VERSION)
                .apply {
                    token?.let { header("Authorization", "Bearer $it") }
                    sessionId?.let { header("Mcp-Session-Id", it) }
                }
                .build()
            return Net.client.newCall(request).execute().use { response ->
                response.header("Mcp-Session-Id")?.takeIf { it.isNotBlank() }?.let { sessionId = it }
                val stream = response.body?.byteStream()
                val bytes = stream?.let { readLimited(it, MAX_RESPONSE_BYTES) } ?: ByteArray(0)
                val text = bytes.toString(Charsets.UTF_8).trim()
                if (!response.isSuccessful) error("MCP HTTP ${response.code}: ${text.take(180)}")
                if (!expectBody) return@use ""
                text.ifBlank { error("MCP 服务返回空响应") }
            }
        }

        private fun parseResponseObject(raw: String): JSONObject {
            if (raw.trimStart().startsWith("{")) return JSONObject(raw)
            raw.lineSequence()
                .filter { it.startsWith("data:") }
                .map { it.removePrefix("data:").trim() }
                .filter { it.startsWith("{") }
                .forEach { candidate ->
                    runCatching { JSONObject(candidate) }.getOrNull()
                        ?.takeIf { it.has("result") || it.has("error") }
                        ?.let { return it }
                }
            error("MCP 返回了无法识别的响应格式")
        }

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
    }
}
