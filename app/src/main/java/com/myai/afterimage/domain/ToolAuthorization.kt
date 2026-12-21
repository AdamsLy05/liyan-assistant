/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.provider.RiskLevel
import com.myai.afterimage.provider.ToolSpec
import org.json.JSONObject

/**
 * 授权按“行为等级”而不是只按工具名划分。
 *
 * 同一个 shell_exec 可能只是 ls，也可能是 rm -rf；如果把整个工具永久授权，
 * 后者就绕过了确认。因此每次调用都重新分类，并把等级拼进授权键。
 */
enum class AuthorizationClass(val label: String) {
    READ_ONLY("只读查询"),
    ROUTINE("常规开发"),
    FILE_CHANGE("文件修改"),
    HIGH_RISK("高风险操作");

    val canRemember: Boolean get() = this != HIGH_RISK
}

data class AuthorizationRequest(
    val key: String,
    val riskClass: AuthorizationClass,
    val actionLabel: String,
    val detail: String,
    val canRemember: Boolean = riskClass.canRemember
)

data class AuthorizationGrant(
    val key: String,
    val label: String,
    val riskClass: AuthorizationClass
)

enum class ConfirmDecision {
    DENY,
    ONCE,
    TASK,
    SESSION
}

object ToolAuthorization {

    fun classify(spec: ToolSpec, argsJson: String): AuthorizationRequest {
        if (spec.name == "shell_exec") {
            val command = runCatching { JSONObject(argsJson).optString("command") }.getOrDefault("")
            val level = ShellCommandRisk.classify(command)
            return AuthorizationRequest(
                key = "shell_exec:${level.name}",
                riskClass = level,
                actionLabel = when (level) {
                    AuthorizationClass.READ_ONLY -> "执行只读命令"
                    AuthorizationClass.ROUTINE -> "执行开发命令"
                    AuthorizationClass.FILE_CHANGE -> "执行文件修改命令"
                    AuthorizationClass.HIGH_RISK -> "执行高风险命令"
                },
                detail = command,
                canRemember = level.canRemember
            )
        }

        val overwrite = runCatching { JSONObject(argsJson).optBoolean("overwrite", false) }
            .getOrDefault(false)
        val fileHighRisk = spec.name in setOf("file_delete", "file_move", "file_restore") ||
            spec.name in setOf("file_write", "file_copy") && overwrite
        val level = if (fileHighRisk) AuthorizationClass.HIGH_RISK else when (spec.risk) {
            RiskLevel.READ -> AuthorizationClass.READ_ONLY
            RiskLevel.WRITE -> AuthorizationClass.FILE_CHANGE
            RiskLevel.DANGER -> AuthorizationClass.HIGH_RISK
        }
        return AuthorizationRequest(
            key = "${spec.name}:${level.name}",
            riskClass = level,
            actionLabel = spec.name.humanToolName(),
            detail = argsJson,
            // shell 的 HIGH_RISK 仍永不记忆；文件删除/移动/覆盖允许用户选择本轮或本对话。
            canRemember = if (fileHighRisk) true else level.canRemember
        )
    }

    private fun String.humanToolName(): String = when (this) {
        "file_write" -> "写入文件"
        "file_copy" -> "复制文件"
        "file_delete" -> "删除到回收目录"
        "file_move" -> "移动文件"
        "file_restore" -> "恢复回收文件"
        "liyan_add_record" -> "写入记录"
        "liyan_countdown_add" -> "添加倒数日"
        "ui_create_page" -> "创建自定义页面"
        else -> this
    }
}

/**
 * 命令风险分类是保守的静态规则，不是沙箱。
 *
 * 它只决定“要不要再次确认”和“能否记住授权”，不能替代命令真实执行时的超时、
 * 输出上限、审计和用户停止。遇到未知命令落入常规开发，而不是假定只读。
 */
object ShellCommandRisk {

    private val highRisk = listOf(
        Regex("""(^|[;&|]\s*)(sudo|su)\b"""),
        Regex("""(^|[;&|]\s*)rm(dir)?\b"""),
        Regex("""(^|[;&|]\s*)unlink\b"""),
        Regex("""(^|[;&|]\s*)(dd|mkfs(\.\w+)?|wipefs|shred|truncate)\b"""),
        Regex("""(^|[;&|]\s*)(chmod|chown|chgrp)\b"""),
        Regex("""(^|[;&|]\s*)(mount|umount|reboot|shutdown|poweroff)\b"""),
        Regex("""(^|[;&|]\s*)(kill|pkill|killall)\b"""),
        Regex("""(^|[;&|]\s*)(iptables|nft|ufw)\b"""),
        Regex("""(^|[;&|]\s*)(useradd|userdel|usermod|passwd)\b"""),
        Regex("""(^|[;&|]\s*)(apt|apt-get|dnf|yum|pacman|apk)\s+(install|remove|purge|upgrade|update)"""),
        Regex("""find\b.*\s-delete\b"""),
        Regex("""(^|\s)>\s*(/dev/|/system|/data|/sdcard/Android)"""),
        Regex("""(curl|wget)\b[^\n|]*\|\s*(ba)?sh\b"""),
        Regex("""(\.ssh/|/data/|/system/|authorization|api[_-]?key|password)""", RegexOption.IGNORE_CASE)
    )

    private val fileChange = listOf(
        Regex("""(^|[^>])>(?!>)\s*\S"""),
        Regex(""">>\s*\S"""),
        Regex("""(^|[;&|]\s*)(touch|mkdir|cp|mv|install|patch)\b"""),
        Regex("""sed\s+-[^\n]*i\b"""),
        Regex("""git\s+(apply|checkout|reset|clean)\b"""),
        Regex("""(^|[;&|]\s*)tee\b""")
    )

    private val readOnlyCommands = setOf(
        "ls", "cat", "pwd", "grep", "rg", "find", "df", "du", "head", "tail",
        "stat", "wc", "tree", "which", "whoami", "uname", "date", "echo", "printf",
        "python --version", "python3 --version", "node --version", "java -version",
        "git status", "git diff", "git log", "git show", "git branch"
    )

    fun classify(command: String): AuthorizationClass {
        val normalized = command.trim().lowercase()
        if (normalized.isBlank()) return AuthorizationClass.HIGH_RISK
        if (highRisk.any { it.containsMatchIn(normalized) }) return AuthorizationClass.HIGH_RISK
        if (fileChange.any { it.containsMatchIn(normalized) }) return AuthorizationClass.FILE_CHANGE

        val segments = normalized
            .split(Regex("""\s*(?:&&|\|\||;|\n)\s*"""))
            .filter { it.isNotBlank() }
        if (segments.isNotEmpty() && segments.all { segment ->
                val first = segment.substringBefore(' ').trim()
                first in readOnlyCommands || readOnlyCommands.any { segment.startsWith("$it ") }
            }) {
            return AuthorizationClass.READ_ONLY
        }
        return AuthorizationClass.ROUTINE
    }
}
