/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import java.io.File

/**
 * 文件工具的正向白名单（取代 5.0.0 之前的"前缀放行 + 黑名单兜底"）。
 *
 * 规范依据：09《数据隐私与安全》§3.2（媒体/文件访问最小化）、§8（路径拼接与目录穿越）。
 *
 * 旧实现的三个问题：
 *  1. `startsWith("/sdcard")` 只判前缀、不判目录边界 —— `/sdcardXXX` 也能过；
 *  2. `/sdcard`、`/storage` 整树可达，包括别的应用的 `Android/data`；
 *  3. 写入目标已存在时静默覆盖，用户没有任何确认机会。
 *
 * 现在的规则（正向列举，越界即拒）：
 *  允许根：`Documents/理砚/workspace`、`Documents`、`Download`、`Pictures`、`DCIM`、`Movies`、`Music`
 *  显式禁止：`Android/data`、`Android/obb`、`Android/media`（其它应用私有区）与所有非主存储卷
 *  边界判断一律带分隔符，且用 `canonicalPath` 解析符号链接（防 `../../` 与软链逃逸）
 *
 * 纯函数实现（[resolveSafe] 只吃 base 目录），因此可以在 JVM 单测里用临时目录覆盖全部分支。
 */
object PathGuard {

    /** 允许的根（相对主存储挂载点，正斜杠） */
    val allowedRoots: List<String> = listOf(
        "Documents/理砚/workspace",
        "Documents",
        "Download",
        "Pictures",
        "DCIM",
        "Movies",
        "Music"
    )

    /** 即便是允许根之下也要拒绝的区段（其它应用的私有数据） */
    private val forbiddenSegments = listOf("Android/data", "Android/obb", "Android/media")

    /** 空路径落到工作区，避免模型自己拼绝对路径 */
    const val DEFAULT_RELATIVE = "Documents/理砚/workspace"

    /**
     * 把用户/模型给的路径解析成可安全读写的 File；越界返回 null。
     *
     * @param base 主存储根（生产环境是 `Environment.getExternalStorageDirectory()`；测试里是临时目录）
     */
    fun resolveSafe(base: File, raw: String): File? {
        val baseCanonical = runCatching { base.canonicalFile }.getOrNull() ?: return null
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return File(baseCanonical, DEFAULT_RELATIVE)

        val candidate = when {
            // 主存储绝对路径：/sdcard/... 或 /storage/emulated/0/...
            trimmed.startsWith("/sdcard/") || trimmed == "/sdcard" ->
                File(baseCanonical, trimmed.removePrefix("/sdcard").trimStart('/'))
            trimmed.startsWith("/storage/emulated/0/") || trimmed == "/storage/emulated/0" ->
                File(baseCanonical, trimmed.removePrefix("/storage/emulated/0").trimStart('/'))
            // 也接受环境实际返回的主存储绝对路径（不同 ROM 不一定是 /sdcard）；
            // 最终仍由 relativeTo(baseCanonical) 与正向白名单判定，系统目录和外置卷会落空。
            trimmed.startsWith("/") -> File(trimmed)
            // 相对路径：落在主存储下
            else -> File(baseCanonical, trimmed)
        }

        val canonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        val rel = relativeTo(baseCanonical, canonical) ?: return null

        val inAllowedRoot = allowedRoots.any { root -> rel == root || rel.startsWith("$root/") }
        if (!inAllowedRoot) return null
        if (forbiddenSegments.any { seg -> rel == seg || rel.startsWith("$seg/") }) return null
        return canonical
    }

    /** 目标是否在工作区内（工作区是"助手的产物"目录，覆盖它风险最低） */
    fun isInWorkspace(base: File, file: File): Boolean {
        val baseCanonical = runCatching { base.canonicalFile }.getOrNull() ?: return false
        val rel = relativeTo(baseCanonical, file) ?: return false
        val ws = DEFAULT_RELATIVE
        return rel == ws || rel.startsWith("$ws/")
    }

    private fun relativeTo(base: File, target: File): String? {
        val basePath = base.path.trimEnd(File.separatorChar)
        val targetPath = target.path
        if (!targetPath.startsWith(basePath + File.separator) && targetPath != basePath) return null
        return targetPath.removePrefix(basePath).trimStart(File.separatorChar).replace('\\', '/')
    }
}
