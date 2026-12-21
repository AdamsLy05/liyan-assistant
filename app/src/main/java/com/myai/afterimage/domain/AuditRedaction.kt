/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import org.json.JSONObject

/**
 * 工具审计的脱敏规则。
 *
 * 规范依据：09 §2.1（数据清单）、§6（日志与审计不得含隐私正文）、§7.1（备份边界）。
 *
 * 问题背景：审计表原样落库 `file_write` 的正文前 2000 字、完整 shell 命令与绝对路径，
 * 而这张表既会被备份带走，也会在「工具审计」页原样展示 —— 等于给每个用户的聊天内容
 * 与文件内容建了一份长期副本。
 *
 * 现在只保留"能还原它做了什么"的最小信息：
 *  - 正文类字段 → 只留字数，不留内容；
 *  - 命令类字段 → 留前 60 字（便于辨认是哪类命令），其余折叠；
 *  - 路径/地址 → 留前 160 字（路径本身就是审计对象）；
 *  - 结果摘要 → 单行、200 字上限。
 *
 * 为什么命令不只存哈希：审计的用途是"我能不能看懂它当时干了什么"，
 * 纯哈希对用户没有可读性；保留命令前缀是**可读性与隐私的折中**，并在文档中写明。
 */
object AuditRedaction {

    private const val COMMAND_PREFIX = 60
    private const val PATH_LIMIT = 160
    private const val TEXT_FIELD_LIMIT = 80
    private const val MAX_KEYS = 8

    /** 正文类字段：只在审计里保留长度 */
    private val bodyKeys = setOf("content", "text", "body", "data", "base64", "html", "markdown")

    /** 命令类字段：保留可辨认的前缀 */
    private val commandKeys = setOf("command", "cmd", "script", "shell")

    /** 结构敏感字段：只记"存在" */
    private val secretKeys = setOf("apikey", "api_key", "token", "password", "secret", "authorization")
    private val fullPathTools = setOf("file_delete", "file_move", "file_restore", "file_write", "file_copy")

    fun redactArgs(toolName: String, argsJson: String): String {
        val trimmed = argsJson.trim()
        if (trimmed.isEmpty()) return "{}"
        val obj = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return "{\"note\":\"非 JSON 参数，已省略（共 ${trimmed.length} 字）\"}"

        val out = JSONObject()
        val keys = obj.keys().asSequence().toList()
        for (key in keys.take(MAX_KEYS)) {
            val lower = key.lowercase()
            val value = obj.opt(key)
            when {
                lower in secretKeys -> out.put(key, "<已省略>")
                lower in bodyKeys -> out.put(key, "<正文 ${(value as? String)?.length ?: 0} 字，已省略>")
                lower in commandKeys -> out.put(key, foldCommand(value?.toString().orEmpty()))
                value is String && (lower.contains("path") || lower.contains("url") || lower.contains("dir")) ->
                    out.put(key, value.take(if (toolName in fullPathTools) 4096 else PATH_LIMIT))
                value is String -> out.put(key, value.take(TEXT_FIELD_LIMIT))
                else -> out.put(key, value)
            }
        }
        if (keys.size > MAX_KEYS) out.put("_more", "另有 ${keys.size - MAX_KEYS} 个参数已省略")
        out.put("_tool", toolName)
        return out.toString()
    }

    fun redactResult(summary: String): String =
        summary.replace('\n', ' ').trim().take(200)

    private fun foldCommand(command: String): String =
        if (command.length <= COMMAND_PREFIX) command
        else command.take(COMMAND_PREFIX) + "…（共 ${command.length} 字，其余已省略）"
}
