/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.tools

import com.myai.afterimage.linux.LinuxRuntime
import com.myai.afterimage.linux.LinuxState
import com.myai.afterimage.provider.RiskLevel
import com.myai.afterimage.provider.ToolCall
import com.myai.afterimage.provider.ToolSpec
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * 内置 Linux 的两个工具。
 *
 * `shell_exec` 是这一版真正的分水岭：它让助手从"能读写几个文件"变成"能干活"。
 * 代价是它也是唯一一个**真能删东西**的能力，所以四件套缺一不可：
 * 每次确认（[RiskLevel.DANGER]）、审计落库、输出截断 8KB、超时强杀。
 *
 * 输出逐行通过 [Channel] 送回调用方所在的协程再抛事件 —— 读进程的是另一条线程，
 * 直接在那里改 UI 状态会与主线程抢写，队列化之后顺序与线程都干净。
 */
class ShellTools(private val linux: LinuxRuntime) {

    val specs: List<ToolSpec> = listOf(STATUS, EXEC)

    suspend fun execute(call: ToolCall, onLine: (String) -> Unit = {}): ToolOutcome? = when (call.name) {
        "linux_status" -> status()
        "shell_exec" -> exec(call.argumentsJson, onLine)
        else -> null
    }

    // ---------------------------------------------------------------- status

    private fun status(): ToolOutcome {
        val st = linux.state.value
        val installed = linux.installed()
        val text = buildString {
            append("内置 Linux：").append(linux.describe()).append('\n')
            append("架构：arm64-v8a 支持=").append(LinuxRuntime.archSupported()).append('\n')
            append("rootfs 路径：").append(linux.rootfs.absolutePath).append('\n')
            append("工作区：/sdcard/Documents/理砚/workspace（rootfs 内同路径可访问）\n")
            if (!installed) {
                append("提示：还没安装环境，需要用户到「设置 → Linux 环境」点安装（下载约 29MB）。\n")
            }
            if (st is LinuxState.Failed) append("上次失败：").append(st.message).append('\n')
        }
        return ToolOutcome(
            ok = true,
            summary = if (installed) "Linux 已就绪（${linux.sizeMb()} MB）" else "Linux 未安装",
            modelText = text.trimEnd()
        )
    }

    // ---------------------------------------------------------------- exec

    private suspend fun exec(argsJson: String, onLine: (String) -> Unit): ToolOutcome {
        val o = runCatching { JSONObject(argsJson) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")

        val command = o.optString("command").trim()
        if (command.isBlank()) {
            return ToolOutcome(false, "缺少 command", "错误：command 不能为空")
        }
        if (command.length > MAX_COMMAND) {
            return ToolOutcome(false, "命令太长", "错误：单条命令不超过 $MAX_COMMAND 字符，长脚本请先写进文件再 bash 它")
        }
        val seconds = o.optInt("timeout_sec", 60).coerceIn(5, 300)

        if (!linux.installed()) {
            return ToolOutcome(
                false,
                "Linux 环境未安装",
                "错误：这台手机还没装内置 Linux。请告诉用户：到「设置 → Linux 环境」点一下安装（约 29MB），装好再让我执行。不要假装已经执行。"
            )
        }

        val r = coroutineScope {
            val channel = Channel<String>(Channel.UNLIMITED)
            /**
             * 【为什么在这里合并输出】像 `apt install` 这种命令能吐几百行，
             * 一行一次回调 = 一行一次重组，任务卡会持续掉帧。
             * 这里按 90ms / 400 字符合并成一条再往上抛，界面收到的次数降一个数量级，
             * 但看到的仍是滚动的最后几行 —— 观感一样，代价小得多。
             */
            val pump = launch {
                val batch = StringBuilder()
                var lastFlush = android.os.SystemClock.elapsedRealtime()
                for (line in channel) {
                    batch.append(line).append('\n')
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastFlush >= 90 || batch.length >= 400) {
                        onLine(batch.toString().trimEnd())
                        batch.clear()
                        lastFlush = now
                    }
                }
                if (batch.isNotEmpty()) onLine(batch.toString().trimEnd())
            }
            val result = runCatching {
                linux.run(command, seconds * 1000L) { line -> channel.trySend(line) }
            }.getOrElse { e ->
                com.myai.afterimage.linux.ExecResult(
                    exit = -1,
                    output = "执行时出错：${e.javaClass.simpleName}: ${e.message?.take(120)}",
                    elapsedMs = 0,
                    timedOut = false,
                    truncated = false
                )
            }
            // 无论正常结束还是抛异常都要关掉队列，否则 pump 会一直等着
            channel.close()
            pump.join()
            result
        }
        val head = command.lineSequence().firstOrNull()?.take(40) ?: command.take(40)
        val summary = buildString {
            append(if (r.ok) "执行成功" else if (r.timedOut) "执行超时" else "执行失败")
            append("（退出码 ${r.exit}，${r.elapsedMs}ms）：")
            append(head)
        }
        val modelText = buildString {
            append("命令：").append(command).append('\n')
            append("退出码：").append(r.exit)
            if (r.timedOut) append("（超过 ${seconds}s 被强制终止）")
            append("；耗时：").append(r.elapsedMs).append("ms\n")
            append("输出：\n")
            append(r.output.ifBlank { "(无输出)" })
        }
        return ToolOutcome(ok = r.ok, summary = summary, modelText = modelText)
    }

    private companion object {
        const val MAX_COMMAND = 4000

        val STATUS = ToolSpec(
            name = "linux_status",
            description = "查看手机内置 Linux 环境是否已安装、占多少空间、工作区在哪。执行 shell 命令前先用它确认环境可用。",
            parametersJson = """{"type":"object","properties":{}}""",
            risk = RiskLevel.READ
        )

        val EXEC = ToolSpec(
            name = "shell_exec",
            description = "在手机内置 Ubuntu 里执行一条 bash 命令（python3/pip/node/apt 都可用），返回退出码与输出（最多 8KB）。" +
                "写文件、装包、跑脚本、处理图片都用它。工作区 /sdcard/Documents/理砚/workspace 在容器里同路径可读写。",
            parametersJson = """
                {"type":"object","properties":{
                  "command":{"type":"string","description":"要执行的 bash 命令；多条用 && 或分号连接"},
                  "timeout_sec":{"type":"integer","description":"超时秒数，5~300，默认 60"}
                },"required":["command"]}
            """.trimIndent(),
            risk = RiskLevel.DANGER
        )
    }
}
