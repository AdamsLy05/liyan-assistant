/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.linux

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** 解包结果，给界面报一句人话用 */
data class ExtractResult(
    val files: Int,
    val dirs: Int,
    val links: Int,
    val skipped: Int,
    val bytes: Long,
    /** L/K/x/g 这些"元数据块"：不是文件、也不算跳过，单独记一笔便于排查 */
    val meta: Int = 0
) {
    fun describe(): String =
        "解出 $files 个文件、$dirs 个目录、$links 个符号链接" +
            if (skipped > 0) "，跳过 $skipped 项" else ""
}

/**
 * 纯 Kotlin 的 tar.gz 解包器。
 *
 * 【为什么不用系统 tar/toybox】在 App 私有目录里 toybox `tar` 建符号链接会
 * `Permission denied`，`bin -> usr/bin`、`lib -> usr/lib`、`lib64` 这几条一缺，
 * rootfs 里所有 ELF 都"找不到解释器"，症状像文件没解全，其实是链接没建。
 * 所以自己读 512 字节头：typeflag 0/5/2/1 全支持，GNU 长名（'L'/'K'）与 PAX（'x'）也认。
 *
 * 【安全】入口路径一律做穿越校验：含 `..` 段、或 canonical 路径跑出 dest 之外，
 * 直接跳过并计数。链接的**目标**不校验 —— rootfs 里的绝对链接（/usr/bin/…）
 * 是相对 chroot 的，本来就该指向外面看不到的地方。
 *
 * 依赖注入 [makeLink] / [chmod]：Android 侧用 `android.system.Os`，单元测试用假的。
 */
class TarGzExtractor(
    private val makeLink: (link: File, target: String) -> Boolean = { _, _ -> false },
    private val chmod: (File, Int) -> Unit = { _, _ -> },
    private val progress: (done: Int, name: String) -> Unit = { _, _ -> },
    /** 跳过某项时的回调：排查"rootfs 解完却少文件"用得上 */
    private val onSkip: (type: Char, name: String) -> Unit = { _, _ -> }
) {

    fun extract(input: InputStream, dest: File): ExtractResult {
        if (!dest.exists() && !dest.mkdirs()) throw IOException("建不出目录 ${dest.path}")
        val root = dest.canonicalFile

        var files = 0
        var dirs = 0
        var links = 0
        var skipped = 0
        var meta = 0
        var bytes = 0L
        var done = 0

        var longName: String? = null
        var longLink: String? = null

        GZIPInputStream(input, 64 * 1024).use { gz ->
            val header = ByteArray(BLOCK)
            while (true) {
                if (!readFully(gz, header, BLOCK)) break
                if (isAllZero(header)) break

                val size = parseSize(header)
                val type = header[156].toInt().and(0xFF).toChar()
                var name = cString(header, 0, 100)
                val prefix = cString(header, 345, 155)
                if (prefix.isNotEmpty()) name = "$prefix/$name"
                var linkName = cString(header, 157, 100)
                val mode = parseInt(header, 100, 8, 0x1A4)   // 0x1A4 = 0644
                val mtime = parseInt(header, 136, 12, 0)

                // 校验和不匹配说明流已经错位，继续解只会解出一堆垃圾
                if (!checksumOk(header)) throw IOException("tar 头校验失败（$name）")

                // GNU 长文件名 / 长链接名 / PAX 扩展头：它们的数据块是"下一个条目的说明"
                if (type == 'L') {
                    longName = readTextBlock(gz, size)
                    consumePadding(gz, size)
                    meta++
                    continue
                }
                if (type == 'K') {
                    longLink = readTextBlock(gz, size)
                    consumePadding(gz, size)
                    meta++
                    continue
                }
                if (type == 'x' || type == 'g') {
                    val pax = readTextBlock(gz, size)
                    paxPath(pax, "path")?.let { longName = it }
                    paxPath(pax, "linkpath")?.let { longLink = it }
                    consumePadding(gz, size)
                    meta++
                    continue
                }

                longName?.let { name = it; longName = null }
                longLink?.let { linkName = it; longLink = null }

                val target = safePath(root, name)
                if (target == null) {
                    skipped++
                    onSkip(type, "路径被拒: $name")
                    skipExactly(gz, size)
                    consumePadding(gz, size)
                    done++
                    progress(done, name)
                    continue
                }

                when (type) {
                    '5', 'D' -> {
                        target.mkdirs()
                        chmod(target, mode and 0x1FF)
                        dirs++
                    }
                    '2' -> {
                        target.parentFile?.mkdirs()
                        if (target.exists()) target.delete()
                        if (makeLink(target, linkName)) links++ else skipped++
                    }
                    '1' -> {
                        // 硬链接：Java 没有 link(2) 的公开入口，用复制顶上（rootfs 里硬链接很少）
                        val source = safePath(root, linkName)
                        target.parentFile?.mkdirs()
                        if (source != null && source.isFile) {
                            source.copyTo(target, overwrite = true)
                            files++
                        } else {
                            skipped++
                            onSkip(type, "硬链接目标不在: $linkName -> $name")
                        }
                    }
                    '0', '\u0000', '7' -> {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { out -> copyExactly(gz, out, size) }
                        if (mtime > 0) target.setLastModified(mtime * 1000L)
                        chmod(target, mode and 0x1FF)
                        files++
                        bytes += size
                    }
                    else -> {
                        skipped++   // 字符/块设备/FIFO：手机 rootfs 用不上
                        onSkip(type, "类型 $type 不可解: $name")
                    }
                }

                if (type != '0' && type != '\u0000' && type != '7') skipExactly(gz, size)
                consumePadding(gz, size)
                done++
                if (done % 64 == 0) progress(done, name)
            }
        }
        progress(done, "")
        return ExtractResult(files, dirs, links, skipped, bytes, meta)
    }

    // ------------------------------------------------------------ 路径

    /**
     * 入口路径守卫。
     *
     * 【为什么不用 canonicalPath】它是**跟操作系统语义**走的：Windows 上 `:` 是非法字符，
     * `var/lib/dpkg/info/libc6:arm64.list`（Ubuntu rootfs 里真实存在几百个这种名字）
     * 会被 canonical 掉、然后被误判成"越界"而丢弃 —— 我在真包上就是这么发现的：
     * 274 个 dpkg 文件全部"路径被拒"。Android 是 Linux 语义，`:` 合法，但没必要为平台差异留坑。
     *
     * 所以改成纯词法判断：
     *  1. 去掉前导 `/` 与 `./`；
     *  2. 任何一段是 `..` 直接拒绝（不做"尽力而为"的拼接）；
     *  3. 再沿父链检查有没有符号链接 —— 挡住"先解出一条指向外面的链接、后面的条目借它写到外面"
     *     这一手；这条比 canonical 更准，也不会误伤合法文件名。
     */
    private fun safePath(root: File, raw: String): File? {
        val cleaned = raw.replace('\\', '/').trimStart('/').removePrefix("./").trim()
        if (cleaned.isEmpty() || cleaned == ".") return null
        val parts = cleaned.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return null

        var f = root
        for (p in parts) f = File(f, p)

        var cursor = f.parentFile
        var depth = 0
        while (cursor != null && cursor != root && depth < 16) {
            if (isSymlink(cursor)) return null
            cursor = cursor.parentFile
            depth++
        }
        return f
    }

    private fun isSymlink(file: File): Boolean =
        runCatching { java.nio.file.Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    // ------------------------------------------------------------ 头解析

    private fun parseSize(h: ByteArray): Long {
        // GNU base-256：首字节最高位为 1，其余字节是大端整数
        if (h[124].toInt() and 0x80 != 0) {
            var v = (h[124].toInt() and 0x7F).toLong()
            for (i in 125 until 136) v = (v shl 8) or (h[i].toInt() and 0xFF).toLong()
            return v
        }
        return parseInt(h, 124, 12, 0).toLong()
    }

    private fun parseInt(h: ByteArray, off: Int, len: Int, default: Int): Int {
        var v = 0
        var seen = false
        for (i in off until off + len) {
            val c = h[i].toInt() and 0xFF
            if (c == 0 || c == 0x20) {
                if (seen) break else continue
            }
            val d = when (c) {
                in 0x30..0x37 -> c - 0x30
                else -> return default
            }
            v = v * 8 + d
            seen = true
        }
        return if (seen) v else default
    }

    private fun cString(h: ByteArray, off: Int, len: Int): String {
        var end = off
        val limit = (off + len).coerceAtMost(h.size)
        while (end < limit && h[end].toInt() != 0) end++
        return String(h, off, end - off, Charsets.UTF_8)
    }

    private fun checksumOk(h: ByteArray): Boolean {
        val stored = parseInt(h, 148, 8, -1)
        if (stored < 0) return true          // 没写校验和的老包：放过
        var sum = 0L
        for (i in 0 until BLOCK) {
            sum += if (i in 148..155) 0x20 else (h[i].toInt() and 0xFF)
        }
        return stored.toLong() == sum
    }

    private fun readTextBlock(input: InputStream, size: Long): String {
        if (size <= 0) return ""
        // 先按 Long 夹住再转 Int：超大条目直接 toInt() 会溢出成负数，ByteArray 当场抛
        val raw = ByteArray(size.coerceAtMost(64L * 1024).toInt())
        var read = 0
        while (read < raw.size) {
            val n = input.read(raw, read, raw.size - read)
            if (n < 0) break
            read += n
        }
        skipExactly(input, size - read)
        val end = raw.indexOfFirst { it.toInt() == 0 }.let { if (it < 0) raw.size else it }
        return String(raw, 0, end, Charsets.UTF_8)
    }

    /** PAX 记录格式：`"<len> key=value\n"` 重复；只取我们要的两个键 */
    private fun paxPath(pax: String, key: String): String? {
        var i = 0
        while (i < pax.length) {
            val sp = pax.indexOf(' ', i)
            if (sp < 0) break
            val len = pax.substring(i, sp).trim().toIntOrNull() ?: break
            if (len <= 0 || i + len > pax.length) break
            val record = pax.substring(sp + 1, i + len).trimEnd('\n')
            val eq = record.indexOf('=')
            if (eq > 0 && record.substring(0, eq) == key) return record.substring(eq + 1)
            i += len
        }
        return null
    }

    // ------------------------------------------------------------ 流工具

    private fun readFully(input: InputStream, buf: ByteArray, n: Int): Boolean {
        var read = 0
        while (read < n) {
            val r = input.read(buf, read, n - read)
            if (r < 0) return false
            read += r
        }
        return true
    }

    private fun copyExactly(input: InputStream, out: java.io.OutputStream, size: Long) {
        val buf = ByteArray(32 * 1024)
        var left = size
        while (left > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (n < 0) throw IOException("tar 数据提前结束")
            out.write(buf, 0, n)
            left -= n
        }
    }

    private fun skipExactly(input: InputStream, size: Long) {
        var left = size
        val buf = ByteArray(8 * 1024)
        while (left > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (n < 0) return
            left -= n
        }
    }

    private fun consumePadding(input: InputStream, size: Long) {
        val pad = ((BLOCK - (size % BLOCK)) % BLOCK)
        if (pad > 0) skipExactly(input, pad)
    }

    private fun isAllZero(b: ByteArray): Boolean {
        for (x in b) if (x.toInt() != 0) return false
        return true
    }

    companion object {
        private const val BLOCK = 512
    }
}
