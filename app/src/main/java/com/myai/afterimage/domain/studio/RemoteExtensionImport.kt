/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.studio

import com.myai.afterimage.provider.Net
import com.myai.afterimage.provider.EndpointPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

/**
 * GitHub Raw / Blob 与普通 HTTPS 声明式清单导入。
 *
 * 只下载文本 Manifest，不下载或执行仓库代码。
 */
object RemoteExtensionImport {
    private const val MAX_BYTES = 512 * 1024

    suspend fun fetch(rawUrl: String, token: String? = null): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            githubRepositoryUrl(rawUrl)?.let { repository ->
                return@runCatching discoverRepository(repository, token)
            }
            val url = normalize(rawUrl)
            download(url, token, "application/json, text/markdown, text/plain")
        }
    }

    fun normalize(raw: String): String {
        val value = raw.trim()
        val uri = runCatching { URI(value) }.getOrNull() ?: error("链接格式不正确")
        if (!uri.scheme.equals("https", ignoreCase = true)) error("外部导入只允许 HTTPS")
        if (!uri.userInfo.isNullOrBlank()) error("链接不能包含账号密码")
        val host = uri.host?.lowercase() ?: error("链接缺少主机名")
        if (host == "github.com") {
            val parts = uri.path.trim('/').split('/')
            if (parts.size >= 5 && parts[2] == "blob") {
                val owner = parts[0]
                val repo = parts[1]
                val branch = parts[3]
                val path = parts.drop(4).joinToString("/")
                return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
            }
            error("请使用 GitHub 仓库、Raw 或 Blob 文件链接")
        }
        EndpointPolicy.checkBaseUrl(value)?.let { error(it) }
        return value
    }

    private data class GitHubRepository(
        val owner: String,
        val repo: String,
        val branch: String?,
        val path: String?
    )

    private fun githubRepositoryUrl(raw: String): GitHubRepository? {
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", true) || !uri.host.equals("github.com", true)) return null
        val parts = uri.path.trim('/').split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        if (parts.size >= 3 && parts[2] != "tree") return null
        return GitHubRepository(
            owner = parts[0],
            repo = parts[1],
            branch = if (parts.size >= 4) parts[3] else null,
            path = if (parts.size > 4) parts.drop(4).joinToString("/") else null
        )
    }

    private fun discoverRepository(repository: GitHubRepository, token: String?): String {
        val apiRoot = "https://api.github.com/repos/${repository.owner}/${repository.repo}"
        val repoMeta = JSONObject(download("$apiRoot", token, "application/vnd.github+json"))
        val branch = repository.branch ?: repoMeta.optString("default_branch").ifBlank { "main" }
        val branchPath = URLEncoder.encode(branch, Charsets.UTF_8.name())
        val tree = JSONObject(
            download(
                "$apiRoot/git/trees/$branchPath?recursive=1",
                token,
                "application/vnd.github+json"
            )
        )
        val entries = tree.optJSONArray("tree") ?: error("GitHub 仓库目录为空")
        if (entries.length() > 5_000) error("仓库文件过多，已停止自动扫描")
        val paths = buildList {
            for (i in 0 until entries.length()) {
                val item = entries.optJSONObject(i) ?: continue
                if (item.optString("type") != "blob") continue
                val path = item.optString("path")
                if (repository.path == null || path.startsWith(repository.path.trimEnd('/') + "/") ||
                    path == repository.path
                ) {
                    add(path)
                }
            }
        }
        val manifest = paths.firstOrNull {
            it.substringAfterLast('/').lowercase() in
                setOf("liyan-extension.json", "extension.json", "manifest.json", ".liyan/manifest.json")
        }
        val skill = paths.firstOrNull {
            it.substringAfterLast('/').equals("SKILL.md", true) ||
                it.endsWith(".md", true) && it.contains("skill", ignoreCase = true)
        }
        val selected = manifest ?: skill
            ?: error("仓库里没有找到扩展 Manifest 或 SKILL.md")
        val rawUrl = "https://raw.githubusercontent.com/${repository.owner}/${repository.repo}/" +
            "$branch/${selected.split('/').joinToString("/") { URLEncoder.encode(it, Charsets.UTF_8.name()) }}"
        return download(rawUrl, token, "application/json, text/markdown, text/plain")
    }

    private fun download(url: String, token: String?, accept: String): String {
        EndpointPolicy.checkBaseUrl(url)?.let { error(it) }
        val request = Request.Builder()
            .url(url)
            .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
            .header("Accept", accept)
            .header("User-Agent", "Liyan-Extension-Importer/1.0")
            .build()
        return Net.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("下载失败：HTTP ${response.code}")
            val stream = response.body?.byteStream() ?: error("响应为空")
            val bytes = readLimited(stream)
            val text = bytes.toString(Charsets.UTF_8)
            if (text.isBlank()) error("文件内容为空")
            text
        }
    }

    private fun readLimited(stream: java.io.InputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total < MAX_BYTES) {
            val read = stream.read(buffer, 0, minOf(buffer.size, MAX_BYTES - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        if (total >= MAX_BYTES) error("文件超过 512KB 限制")
        return out.toByteArray()
    }
}
