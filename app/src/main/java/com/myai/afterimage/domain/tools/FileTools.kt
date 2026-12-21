/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.tools

import android.content.Context
import android.os.Environment
import com.myai.afterimage.provider.RiskLevel
import com.myai.afterimage.provider.ToolCall
import com.myai.afterimage.provider.ToolSpec
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * 手机文件能力（P4）。
 *
 * 【安全边界是刻意收窄的】
 *  - 提供列目录 / 读文本 / 写文本 / 复制 / 移动 / 删除 / 回收恢复；
 *  - 删除不可直接抹除：先移动到 Documents/理砚/.trash，旧目标被覆盖前也先回收；
 *  - 写入、复制、移动与恢复必须用户确认，覆盖参数必须显式；
 *  - 路径白名单排除系统目录（/system、/data 等），越界直接拒绝而不是"尽力而为"；
 *  - 单次读写有上限（读 200KB、写 500KB），避免一句"读这个文件"把内存撑爆。
 *
 * 需要的权限是「所有文件访问」，用户必须在系统设置里手动打开；未打开时所有工具
 * 都返回一句明确的中文说明，而不是抛异常。
 */
class FileTools(
    private val context: Context,
    private val permissionOverride: Boolean? = null
) {

    val specs: List<ToolSpec> = listOf(LIST, READ, WRITE, COPY, DELETE, MOVE, RESTORE)

    private val storageRoot: File
        get() = Environment.getExternalStorageDirectory()

    private val trashRoot: File
        get() = File(storageRoot, "Documents/理砚/.trash")

    /**
     * 文件权限判断（两套模型）。
     *
     * targetSdk ≥ 30 用 `MANAGE_EXTERNAL_STORAGE`（系统设置页手动开）；
     * targetSdk ≤ 28 用旧的 `WRITE_EXTERNAL_STORAGE` 运行时权限 + legacy 存储模式，
     * 此时 `isExternalStorageManager()` 永远返回 false —— 拿它判断会一直报"没权限"。
     */
    fun allowed(): Boolean {
        permissionOverride?.let { return it }
        val legacy = context.applicationInfo.targetSdkVersion < 30
        return if (legacy) {
            context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            // API 30 才有；minSdk 26，低版本走上面的 legacy 分支（lint NewApi 抓到的真实缺陷）
            Environment.isExternalStorageManager()
        } else {
            false
        }
    }

    suspend fun execute(call: ToolCall): ToolOutcome? {
        val spec = specs.firstOrNull { it.name == call.name } ?: return null
        if (!allowed()) {
            return ToolOutcome(
                false,
                "没有全盘文件权限",
                "错误：用户还没有授予「所有文件访问」权限，请提示他去设置里打开。"
            )
        }
        return when (spec.name) {
            "file_list" -> list(call.argumentsJson)
            "file_read" -> read(call.argumentsJson)
            "file_write" -> write(call.argumentsJson)
            "file_copy" -> copy(call.argumentsJson)
            "file_delete" -> delete(call.argumentsJson)
            "file_move" -> move(call.argumentsJson)
            "file_restore" -> restore(call.argumentsJson)
            else -> null
        }
    }

    private fun list(args: String): ToolOutcome {
        val path = runCatching { JSONObject(args).optString("path") }.getOrDefault("")
        val guard = guardPath(path) ?: return denied(path)
        if (!guard.exists() || !guard.isDirectory) {
            return ToolOutcome(false, "目录不存在", "错误：$path 不是可访问的目录")
        }
        val items = guard.listFiles()?.sortedBy { it.name }?.take(200) ?: emptyList()
        val text = items.joinToString("\n") { f ->
            if (f.isDirectory) "[目录] ${f.name}" else "[文件] ${f.name}  ${f.length()} 字节"
        }.ifBlank { "（空目录）" }
        return ToolOutcome(true, "列了 ${items.size} 项", "目录 $path 内容：\n$text")
    }

    private fun read(args: String): ToolOutcome {
        val o = runCatching { JSONObject(args) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")
        val path = o.optString("path")
        val limit = o.optInt("max_chars", 4000).coerceIn(200, 60_000)
        val f = guardPath(path) ?: return denied(path)
        if (!f.isFile) return ToolOutcome(false, "不是文件", "错误：$path 不是文件")
        if (f.length() > MAX_READ_BYTES) {
            return ToolOutcome(false, "文件太大", "错误：文件超过 ${MAX_READ_BYTES / 1024}KB，拒绝整读")
        }
        val text = runCatching { f.readText() }.getOrElse {
            return ToolOutcome(false, "读不出来", "错误：${it.message?.take(60)}")
        }
        val clipped = if (text.length > limit) text.take(limit) + "\n…（已截断）" else text
        return ToolOutcome(true, "读了 ${f.name}", "文件 $path 内容：\n$clipped")
    }

    private fun write(args: String): ToolOutcome {
        val o = runCatching { JSONObject(args) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")
        val path = o.optString("path")
        val content = o.optString("content")
        if (content.length > MAX_WRITE_CHARS) {
            return ToolOutcome(false, "内容过长", "错误：单次写入不超过 ${MAX_WRITE_CHARS / 1000}K 字符")
        }
        val f = guardPath(path) ?: return denied(path)
        val existed = f.exists()
        /**
         * 覆盖必须显式：工具是模型调的，静默覆盖等于"模型一次写错就把用户文件擦掉"（09 §7.3）。
         * 已存在且未带 `overwrite=true` 时只返回说明，让模型自己决定是否加这个参数重试。
         */
        if (existed && !o.optBoolean("overwrite", false)) {
            return ToolOutcome(
                false,
                "目标已存在",
                "错误：${f.name} 已存在。覆盖必须显式传入 \"overwrite\": true，并会先备份旧文件到回收目录。"
            )
        }
        return runCatching {
            f.parentFile?.mkdirs()
            if (existed) backupForOverwrite(f, "覆盖写入")
            f.writeText(content)
            ToolOutcome(
                true,
                if (existed) "覆盖了 ${f.name}" else "新建了 ${f.name}",
                "写入成功：$path（${content.length} 字符）"
            )
        }.getOrElse { ToolOutcome(false, "写不进去", "错误：${it.message?.take(60)}") }
    }

    private fun copy(args: String): ToolOutcome {
        val o = runCatching { JSONObject(args) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")
        val from = guardPath(o.optString("from")) ?: return denied(o.optString("from"))
        val to = guardPath(o.optString("to")) ?: return denied(o.optString("to"))
        if (!from.isFile) return ToolOutcome(false, "源文件不存在", "错误：${from.path} 不是文件")
        if (to.exists() && !o.optBoolean("overwrite", false)) {
            return ToolOutcome(
                false,
                "目标已存在",
                "错误：${to.path} 已存在。覆盖必须显式传入 \"overwrite\": true，并会先备份旧目标。"
            )
        }
        if (from.length() > MAX_COPY_BYTES) {
            return ToolOutcome(false, "文件太大", "错误：超过 ${MAX_COPY_BYTES / 1024 / 1024}MB 不复制")
        }
        return runCatching {
            to.parentFile?.mkdirs()
            if (to.exists()) backupForOverwrite(to, "复制覆盖")
            from.copyTo(to, overwrite = true)
            ToolOutcome(true, "复制到 ${to.name}", "已复制：${from.path} → ${to.path}")
        }.getOrElse { ToolOutcome(false, "复制失败", "错误：${it.message?.take(60)}") }
    }

    private fun move(args: String): ToolOutcome {
        val o = runCatching { JSONObject(args) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")
        val from = guardPath(o.optString("from")) ?: return denied(o.optString("from"))
        val to = guardPath(o.optString("to")) ?: return denied(o.optString("to"))
        if (!from.exists()) return ToolOutcome(false, "源不存在", "错误：${from.path} 不存在")
        if (protectedRoot(from) != null) {
            return ToolOutcome(false, "拒绝移动根目录", "错误：不能移动文件工具的公共根目录")
        }
        if (from.canonicalFile == to.canonicalFile) {
            return ToolOutcome(false, "路径相同", "错误：源路径和目标路径相同")
        }
        if (to.exists() && !o.optBoolean("overwrite", false)) {
            return ToolOutcome(
                false,
                "目标已存在",
                "错误：${to.path} 已存在。移动覆盖必须显式传入 \"overwrite\": true。"
            )
        }
        if (to.exists() && o.optBoolean("overwrite", false)) {
            return runCatching {
                backupForOverwrite(to, "移动覆盖")
                relocate(from, to)
                ToolOutcome(true, "移动到 ${to.name}", "已移动：${from.path} → ${to.path}\n旧目标已备份到回收目录。")
            }.getOrElse { ToolOutcome(false, "移动失败", "错误：${it.message?.take(80)}") }
        }
        return runCatching {
            relocate(from, to)
            ToolOutcome(true, "移动到 ${to.name}", "已移动：${from.path} → ${to.path}")
        }.getOrElse { ToolOutcome(false, "移动失败", "错误：${it.message?.take(80)}") }
    }

    private fun delete(args: String): ToolOutcome {
        val o = runCatching { JSONObject(args) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")
        val path = o.optString("path")
        val target = guardPath(path) ?: return denied(path)
        if (!target.exists()) return ToolOutcome(false, "不存在", "错误：$path 不存在")
        if (protectedRoot(target) != null) {
            return ToolOutcome(false, "拒绝删除根目录", "错误：不能删除文件工具的公共根目录")
        }
        if (isInTrash(target)) {
            return ToolOutcome(false, "回收目录内不重复删除", "错误：该路径已在回收目录中")
        }
        val count = impactCount(target)
        return runCatching {
            val record = moveToTrash(target, "删除")
            ToolOutcome(
                true,
                "已移入回收目录",
                "已删除到回收目录：$path\n回收路径：${record.trash}\n影响条目：$count\n可用 file_restore 恢复。"
            )
        }.getOrElse { ToolOutcome(false, "删除失败", "错误：${it.message?.take(80)}") }
    }

    private fun restore(args: String): ToolOutcome {
        val o = runCatching { JSONObject(args) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")
        val rawTrash = o.optString("trash_path")
        val trash = guardPath(rawTrash) ?: return denied(rawTrash)
        if (!isInTrash(trash)) {
            return ToolOutcome(false, "不是回收路径", "错误：trash_path 必须位于 Documents/理砚/.trash")
        }
        if (!trash.exists()) return ToolOutcome(false, "回收项不存在", "错误：$rawTrash 不存在")

        val meta = File(trash.parentFile, META_NAME)
        val original = o.optString("to").ifBlank {
            runCatching { JSONObject(meta.readText()).optString("original") }.getOrNull().orEmpty()
        }
        if (original.isBlank()) {
            return ToolOutcome(false, "缺少恢复目标", "错误：找不到原路径记录，请用 to 明确指定恢复位置")
        }
        val destination = guardPath(original) ?: return denied(original)
        if (destination.exists() && !o.optBoolean("overwrite", false)) {
            return ToolOutcome(
                false,
                "原位置已有文件",
                "错误：${destination.path} 已存在。恢复覆盖需显式 \"overwrite\": true。"
            )
        }
        return runCatching {
            destination.parentFile?.mkdirs()
            if (destination.exists()) backupForOverwrite(destination, "恢复覆盖")
            relocate(trash, destination)
            runCatching { meta.delete() }
            ToolOutcome(true, "已恢复 ${destination.name}", "已恢复：${trash.path} → ${destination.path}")
        }.getOrElse { ToolOutcome(false, "恢复失败", "错误：${it.message?.take(80)}") }
    }

    /** 在确认弹窗执行前计算影响范围，不移动任何文件。 */
    fun requestDetail(name: String, argsJson: String): String? {
        val o = runCatching { JSONObject(argsJson) }.getOrNull() ?: return null
        fun fileOf(key: String): File? = guardPath(o.optString(key))
        return when (name) {
            "file_delete" -> fileOf("path")?.let {
                "操作：删除到回收目录\n路径：${it.path}\n影响条目：${impactCount(it)}"
            }
            "file_move" -> {
                val from = fileOf("from")
                val to = fileOf("to")
                if (from == null || to == null) null else
                    "操作：移动文件\n源：${from.path}\n目标：${to.path}\n影响条目：${impactCount(from)}"
            }
            "file_restore" -> fileOf("trash_path")?.let {
                "操作：从回收目录恢复\n回收路径：${it.path}\n目标：${o.optString("to").ifBlank { "读取原路径记录" }}"
            }
            "file_write", "file_copy" -> {
                val to = fileOf(if (name == "file_write") "path" else "to")
                to?.let {
                    val overwrite = o.optBoolean("overwrite", false) && it.exists()
                    "操作：${if (overwrite) "覆盖" else if (name == "file_write") "写入" else "复制"}文件\n" +
                        "目标：${it.path}\n" +
                        if (overwrite) "影响：旧目标会先备份到回收目录" else "影响：新增或写入 1 个文件"
                }
            }
            else -> null
        }
    }

    // ---------------------------------------------------------------- 校验

    /**
     * 路径守卫：**正向白名单**（见 [com.myai.afterimage.domain.PathGuard]）。
     *
     * 5.0.0 之前是"`/sdcard`、`/storage` 前缀放行 + 7 条黑名单"，等于整盘可达；
     * 现在只放行 工作区/Documents/Download/Pictures/DCIM/Movies/Music，
     * 并显式拒绝 `Android/data|obb|media`，边界判断带分隔符、解析符号链接。
     */
    private fun guardPath(raw: String): File? =
        com.myai.afterimage.domain.PathGuard.resolveSafe(Environment.getExternalStorageDirectory(), raw)

    private fun protectedRoot(file: File): String? {
        val base = runCatching { storageRoot.canonicalFile }.getOrNull() ?: return null
        val target = runCatching { file.canonicalFile }.getOrNull() ?: return null
        val rel = runCatching {
            target.relativeTo(base).path.replace('\\', '/')
        }.getOrNull().orEmpty()
        return listOf(
            "Documents",
            "Documents/理砚",
            "Documents/理砚/workspace",
            "Download",
            "Pictures",
            "DCIM",
            "Movies",
            "Music"
        ).firstOrNull { it == rel }
    }

    private fun isInTrash(file: File): Boolean = runCatching {
        val root = trashRoot.canonicalFile
        val target = file.canonicalFile
        target.path == root.path || target.path.startsWith(root.path + File.separator)
    }.getOrDefault(false)

    private data class TrashRecord(val trash: File)

    private fun backupForOverwrite(target: File, operation: String): File =
        moveToTrash(target, operation).trash

    private fun moveToTrash(target: File, operation: String): TrashRecord {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val dir = File(trashRoot, "$stamp-${UUID.randomUUID().toString().take(8)}")
        if (!dir.mkdirs()) error("无法创建回收目录")
        val dest = File(dir, target.name.ifBlank { "item" })
        relocate(target, dest)
        val meta = JSONObject()
            .put("original", target.absolutePath)
            .put("operation", operation)
            .put("createdAt", System.currentTimeMillis())
        File(dir, META_NAME).writeText(meta.toString())
        return TrashRecord(dest)
    }

    /**
     * Robolectric 和部分挂载点会让 `File.renameTo()` 假失败；NIO 在同一文件系统内
     * 通常仍可原子移动。跨卷时才退回复制：先完整复制，确认目标存在，再删源。
     */
    private fun relocate(source: File, target: File) {
        target.parentFile?.mkdirs()
        if (source.renameTo(target)) return
        if (runCatching {
                Files.move(
                    source.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
                true
            }.getOrDefault(false)
        ) return

        if (source.isDirectory) {
            if (!source.copyRecursively(target, overwrite = true)) {
                target.deleteRecursively()
                error("目录复制不完整，已清理未完成的目标副本")
            }
        } else {
            source.copyTo(target, overwrite = true)
        }
        if (!target.exists() || (source.isFile && target.length() != source.length())) {
            target.deleteRecursively()
            error("复制校验失败，未删除源")
        }
        if (!source.deleteRecursively()) {
            target.deleteRecursively()
            error("已复制但无法删除源，未改动原文件")
        }
    }

    private fun impactCount(root: File, max: Int = 2000): Int {
        if (!root.exists()) return 0
        var count = 0
        val queue = ArrayDeque<File>()
        queue.add(root)
        while (queue.isNotEmpty() && count < max) {
            val f = queue.removeFirst()
            count++
            if (f.isDirectory && !f.isSymbolicLinkSafe()) {
                f.listFiles()?.forEach(queue::addLast)
            }
        }
        return count
    }

    private fun File.isSymbolicLinkSafe(): Boolean =
        runCatching { java.nio.file.Files.isSymbolicLink(toPath()) }.getOrDefault(false)

    private fun denied(path: String) = ToolOutcome(
        false,
        "路径不允许",
        "错误：$path 不在允许范围内。只允许：Documents/理砚/workspace、Documents、Download、Pictures、DCIM、Movies、Music；" +
            "Android/data、Android/obb、Android/media 与其它存储卷一律拒绝。"
    )

    private companion object {
        const val MAX_READ_BYTES = 200 * 1024L
        const val MAX_COPY_BYTES = 20 * 1024 * 1024L
        const val MAX_WRITE_CHARS = 500_000
        const val META_NAME = "liyan-trash.json"

        val LIST = ToolSpec(
            name = "file_list",
            description = "列出某个目录下的文件与子目录。路径不写则默认 /sdcard。",
            parametersJson = """{"type":"object","properties":{"path":{"type":"string","description":"绝对路径，如 /sdcard/Documents"}}}""",
            risk = RiskLevel.READ
        )
        val READ = ToolSpec(
            name = "file_read",
            description = "读取一个文本文件的内容（不超过 200KB）。",
            parametersJson = """{"type":"object","properties":{"path":{"type":"string"},"max_chars":{"type":"integer","description":"最多返回多少字，默认 4000"}},"required":["path"]}""",
            risk = RiskLevel.READ
        )
        val WRITE = ToolSpec(
            name = "file_write",
            description = "把文本写入/覆盖到指定文件。会改动手机文件，必须用户确认。",
            parametersJson = """{"type":"object","properties":{"path":{"type":"string"},"content":{"type":"string"}},"required":["path","content"]}""",
            risk = RiskLevel.WRITE
        )
        val COPY = ToolSpec(
            name = "file_copy",
            description = "复制一个文件到另一个路径。目标存在时必须显式 overwrite=true，旧目标先备份到回收目录。",
            parametersJson = """{"type":"object","properties":{"from":{"type":"string"},"to":{"type":"string"},"overwrite":{"type":"boolean"}},"required":["from","to"]}""",
            risk = RiskLevel.WRITE
        )
        val DELETE = ToolSpec(
            name = "file_delete",
            description = "删除文件或目录，但不会直接抹除：默认移动到 /sdcard/Documents/理砚/.trash/，可用 file_restore 恢复。",
            parametersJson = """{"type":"object","properties":{"path":{"type":"string"}},"required":["path"]}""",
            risk = RiskLevel.DANGER
        )
        val MOVE = ToolSpec(
            name = "file_move",
            description = "移动文件或目录。目标已存在时必须显式 overwrite=true，旧目标先备份到回收目录。",
            parametersJson = """{"type":"object","properties":{"from":{"type":"string"},"to":{"type":"string"},"overwrite":{"type":"boolean"}},"required":["from","to"]}""",
            risk = RiskLevel.WRITE
        )
        val RESTORE = ToolSpec(
            name = "file_restore",
            description = "把回收目录中的文件恢复到原路径；可传 to 指定新路径。原位置存在时需显式 overwrite=true。",
            parametersJson = """{"type":"object","properties":{"trash_path":{"type":"string"},"to":{"type":"string"},"overwrite":{"type":"boolean"}},"required":["trash_path"]}""",
            risk = RiskLevel.WRITE
        )
    }
}
