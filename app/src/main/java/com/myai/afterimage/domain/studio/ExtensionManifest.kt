/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.studio

import com.myai.afterimage.provider.EndpointPolicy
import org.json.JSONArray
import org.json.JSONObject

enum class ExtensionKind {
    PLUGIN,
    CONNECTOR;

    companion object {
        fun parse(raw: String): ExtensionKind? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

data class ExtensionToolDefinition(
    val name: String,
    val description: String,
    val executor: String,
    val method: String,
    val urlTemplate: String,
    val auth: String,
    val remoteName: String? = null,
    val inputSchemaJson: String = """{"type":"object","properties":{"input":{"type":"string"}}}"""
)

data class ExtensionManifest(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val minAppVersion: String,
    val apiVersion: Int = 1,
    val legacyManifest: Boolean = false,
    val kind: ExtensionKind,
    val permissions: Set<String>,
    val dependencies: List<String>,
    val tool: ExtensionToolDefinition,
    val tools: List<ExtensionToolDefinition> = listOf(tool)
) {
    fun toJson(): String = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("version", version)
        .put("author", author)
        .put("description", description)
        .put("minAppVersion", minAppVersion)
        .put("apiVersion", apiVersion)
        .put("kind", kind.name.lowercase())
        .put("permissions", JSONArray(permissions.sorted()))
        .put("dependencies", JSONArray(dependencies))
        .put(
            "tool",
            JSONObject()
                .put("name", tool.name)
                .put("description", tool.description)
                .put("executor", tool.executor)
                .put("method", tool.method)
                .put("urlTemplate", tool.urlTemplate)
                .put("auth", tool.auth)
                .also { json ->
                    tool.remoteName?.let { json.put("remoteName", it) }
                    json.put("inputSchema", org.json.JSONObject(tool.inputSchemaJson))
                }
        )
        .put(
            "tools",
            JSONArray(
                tools.map { definition ->
                    JSONObject()
                        .put("name", definition.name)
                        .put("description", definition.description)
                        .put("executor", definition.executor)
                        .put("method", definition.method)
                        .put("urlTemplate", definition.urlTemplate)
                        .put("auth", definition.auth)
                        .also { json ->
                            definition.remoteName?.let { json.put("remoteName", it) }
                            json.put("inputSchema", org.json.JSONObject(definition.inputSchemaJson))
                        }
                }
            )
        )
        .toString(2)

    companion object {
        fun parse(raw: String): Result<ExtensionManifest> = runCatching {
            val o = JSONObject(raw)
            val tool = o.optJSONObject("tool")
                ?: error("缺少 tool 定义")
            fun parseTool(value: JSONObject) = ExtensionToolDefinition(
                name = value.optString("name").trim(),
                description = value.optString("description").trim(),
                executor = value.optString("executor", "http-json").trim().lowercase(),
                method = value.optString("method", "GET").trim().uppercase(),
                urlTemplate = value.optString("urlTemplate").trim(),
                auth = value.optString("auth", "none").trim().lowercase(),
                remoteName = value.optString("remoteName").trim().ifBlank { null },
                inputSchemaJson = value.optJSONObject("inputSchema")?.toString()
                    ?: """{"type":"object","properties":{"input":{"type":"string"}}}"""
            )
            val parsedTools = buildList {
                add(parseTool(tool))
                o.optJSONArray("tools")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parseTool(it)) }
                    }
                }
            }.distinctBy { it.name }
            val permissions = mutableSetOf<String>()
            o.optJSONArray("permissions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotBlank()) permissions += value
                }
            }
            val dependencies = mutableListOf<String>()
            o.optJSONArray("dependencies")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotBlank()) dependencies += value
                }
            }
            ExtensionManifest(
                id = o.optString("id").trim(),
                name = o.optString("name").trim(),
                version = o.optString("version").trim(),
                author = o.optString("author").trim(),
                description = o.optString("description").trim(),
                minAppVersion = o.optString("minAppVersion", "9.0.0").trim(),
                apiVersion = o.optInt("apiVersion", 1),
                legacyManifest = !o.has("apiVersion"),
                kind = ExtensionKind.parse(o.optString("kind"))
                    ?: error("kind 只能是 plugin 或 connector"),
                permissions = permissions,
                dependencies = dependencies.distinct(),
                tool = parsedTools.first(),
                tools = parsedTools
            )
        }
    }
}

/**
 * Manifest 校验没有任何“先装上再说”的宽松分支。
 *
 * Android 端不执行外部 DEX/Kotlin，扩展只能使用内建执行器或受控 HTTPS JSON 执行器。
 * 因此这里的校验既保护数据，也明确告诉用户“装了什么、能做什么”。
 */
object ExtensionManifestValidator {
    private val idPattern = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$")
    private val semverPattern = Regex("^\\d+\\.\\d+\\.\\d+$")
    private val toolNamePattern = Regex("^ext_[a-z0-9_]{3,55}$")
    private val allowedPermissions = setOf("inbox.read", "activity.read", "network.read", "network.write")
    private val builtinExecutors = setOf("builtin.inbox_digest", "builtin.activity_digest")

    const val CURRENT_EXTENSION_API = 1

    fun validate(manifest: ExtensionManifest, currentAppVersion: String = "1.0.0"): String? {
        if (!idPattern.matches(manifest.id)) return "扩展 ID 需要 3–64 位字母、数字、点、横线或下划线"
        if (manifest.name.length !in 2..48) return "名称需要 2–48 个字符"
        if (manifest.author.length > 64) return "作者信息过长"
        if (manifest.description.length !in 4..280) return "描述需要 4–280 个字符"
        if (!semverPattern.matches(manifest.version)) return "版本号必须形如 1.0.0"
        if (!semverPattern.matches(manifest.minAppVersion)) return "最低兼容版本必须形如 9.0.0"
        if (manifest.apiVersion !in 1..CURRENT_EXTENSION_API) {
            return "该扩展使用 API ${manifest.apiVersion}，当前支持到 $CURRENT_EXTENSION_API"
        }
        // 版本名重置不能被旧扩展误读：无 apiVersion 的 v1 清单沿用 9.0.0 兼容上限。
        val compatibilityCeiling = if (manifest.legacyManifest) "9.0.0" else currentAppVersion
        if (compareVersion(manifest.minAppVersion, compatibilityCeiling) > 0) {
            return "该扩展要求理砚 ${manifest.minAppVersion}，当前兼容级别为 $compatibilityCeiling"
        }
        if (manifest.dependencies.size > 16) return "依赖过多"
        if (manifest.dependencies.any { !idPattern.matches(it) }) return "依赖 ID 格式不正确"
        if (manifest.dependencies.contains(manifest.id)) return "扩展不能依赖自身"
        val unknownPermission = manifest.permissions - allowedPermissions
        if (unknownPermission.isNotEmpty()) {
            return "未识别的权限：${unknownPermission.sorted().joinToString("、")}"
        }
        val tool = manifest.tool
        if (!toolNamePattern.matches(tool.name)) return "工具名必须使用 ext_ 前缀，且只含小写字母、数字和下划线"
        if (tool.description.length !in 4..220) return "工具描述需要 4–220 个字符"
        if (tool.auth !in setOf("none", "bearer")) return "auth 只支持 none 或 bearer"
        if (manifest.tools.size > 24) return "单个扩展最多 24 个工具"
        manifest.tools.forEach {
            if (!toolNamePattern.matches(it.name)) return "工具名必须使用 ext_ 前缀：${it.name}"
            if (it.description.length !in 4..220) return "工具描述长度不正确：${it.name}"
            if (it.auth !in setOf("none", "bearer")) return "工具认证类型不正确：${it.name}"
        }
        if (manifest.tools.map { it.name }.distinct().size != manifest.tools.size) return "工具名不能重复"
        if (tool.executor in builtinExecutors) {
            if (manifest.permissions.isEmpty()) return "内建执行器至少需要声明一项读取权限"
            return null
        }
        if (tool.executor == "mcp-http") {
            if (tool.method != "POST") return "MCP 工具必须使用 POST"
            if (tool.remoteName.isNullOrBlank()) return "MCP 工具缺少远端工具名"
            if (tool.urlTemplate.length > 2048) return "MCP 服务地址过长"
            EndpointPolicy.checkBaseUrl(tool.urlTemplate)?.let { return it }
            if ("network.read" !in manifest.permissions) return "MCP 扩展至少需要 network.read 权限"
            return null
        }
        if (tool.executor != "http-json") return "执行器只支持 http-json、mcp-http 或受支持的内建执行器"
        if (tool.method !in setOf("GET", "POST")) return "HTTP 方法只支持 GET 或 POST"
        if (tool.urlTemplate.length > 2048) return "接口地址过长"
        val endpoint = tool.urlTemplate
            .replace("{input}", "test")
            .replace("{query}", "test")
        EndpointPolicy.checkBaseUrl(endpoint)?.let { return it }
        val requiredPermission = if (tool.method == "POST") "network.write" else "network.read"
        if (requiredPermission !in manifest.permissions) return "缺少 $requiredPermission 权限"
        if (tool.method == "GET" && !tool.urlTemplate.contains("{input}") &&
            !tool.urlTemplate.contains("{query}")
        ) {
            return "GET 地址需要包含 {input} 或 {query} 占位符"
        }
        return null
    }

    fun compareVersion(a: String, b: String): Int {
        val aa = a.split('.').map(String::toInt)
        val bb = b.split('.').map(String::toInt)
        for (i in 0..2) {
            val diff = aa[i].compareTo(bb[i])
            if (diff != 0) return diff
        }
        return 0
    }
}

/** 随应用构建的声明式插件；不是外部代码，也不依赖第三方账号。 */
object BuiltinExtensions {
    val inboxDigest = ExtensionManifest(
        id = "liyan.inbox.digest",
        name = "收件箱摘要",
        version = "1.0.0",
        author = "LY Studio",
        description = "让助手读取最近收集的文字与链接，归纳成待整理清单。",
        minAppVersion = "1.0.0",
        apiVersion = 1,
        kind = ExtensionKind.PLUGIN,
        permissions = setOf("inbox.read"),
        dependencies = emptyList(),
        tool = ExtensionToolDefinition(
            name = "ext_inbox_digest",
            description = "读取统一收件箱最近条目并归纳。",
            executor = "builtin.inbox_digest",
            method = "GET",
            urlTemplate = "",
            auth = "none"
        )
    )

    val activityDigest = ExtensionManifest(
        id = "liyan.activity.digest",
        name = "活动回顾",
        version = "1.0.0",
        author = "LY Studio",
        description = "让助手读取最近活动事件，总结插件、连接器与收件箱操作。",
        minAppVersion = "1.0.0",
        apiVersion = 1,
        kind = ExtensionKind.PLUGIN,
        permissions = setOf("activity.read"),
        dependencies = emptyList(),
        tool = ExtensionToolDefinition(
            name = "ext_activity_digest",
            description = "读取最近活动日志并总结。",
            executor = "builtin.activity_digest",
            method = "GET",
            urlTemplate = "",
            auth = "none"
        )
    )

    val github = ExtensionManifest(
        id = "liyan.connector.github",
        name = "GitHub",
        version = "1.0.0",
        author = "LY Studio",
        description = "通过 GitHub 官方 API 搜索公开 Issue 与 Pull Request。需要用户提供个人访问 Token。",
        minAppVersion = "1.0.0",
        apiVersion = 1,
        kind = ExtensionKind.CONNECTOR,
        permissions = setOf("network.read"),
        dependencies = emptyList(),
        tool = ExtensionToolDefinition(
            name = "ext_github_search",
            description = "搜索 GitHub Issue 与 Pull Request。",
            executor = "http-json",
            method = "GET",
            urlTemplate = "https://api.github.com/search/issues?q={input}",
            auth = "bearer"
        )
    )

    val gitlab = ExtensionManifest(
        id = "liyan.connector.gitlab",
        name = "GitLab",
        version = "1.0.0",
        author = "LY Studio",
        description = "通过 GitLab 官方 API 搜索项目。需要用户提供访问 Token。",
        minAppVersion = "1.0.0",
        apiVersion = 1,
        kind = ExtensionKind.CONNECTOR,
        permissions = setOf("network.read"),
        dependencies = emptyList(),
        tool = ExtensionToolDefinition(
            name = "ext_gitlab_search",
            description = "搜索 GitLab 项目。",
            executor = "http-json",
            method = "GET",
            urlTemplate = "https://gitlab.com/api/v4/projects?search={input}",
            auth = "bearer"
        )
    )

    val all: List<ExtensionManifest> = listOf(inboxDigest, activityDigest, github, gitlab)
}
