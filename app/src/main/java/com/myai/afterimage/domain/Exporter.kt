/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import android.util.JsonWriter
import com.myai.afterimage.data.db.DailyRecordEntity
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 导出自己的数据。
 *
 * 格式与旧版刻意保持同一套结构（`backup.json` + `daily/` 下的 md），
 * 这样两边可以互导：新 App 的导出能被旧版读，旧版的备份也能被新 App 导入。
 * 只导出**自己有的**：花费/心情/睡眠/速记 + 原始 JSON，不含会话与 Key。
 *
 * 【为什么一定要有这个】之前只有"导入旧版"，没有"导出自己" ——
 * 那等于把数据锁死在这台手机上：换机、误删、清数据就全没了。
 *
 * 【5.0.2 起改成流式】原来是"先把整份 zip 拼进 ByteArrayOutputStream，再一次性写文件"：
 * 记录一多就是内存里同时存在 JSON 字符串 + 整包字节数组 + 目标文件的副本，
 * 在手机上很容易 OOM（09 §7.2「对大文件导出应处理取消、失败和临时文件清理」）。
 * 现在边写边落盘：每条记录序列化完立刻 [OutputStream] write，内存里只有当前一条。
 */
object Exporter {

    /**
     * 流式写盘：直接写文件，失败时**抛异常**并删掉半成品。
     *
     * 调用方必须处理异常（例如提示"导出失败"），不允许 catch 后仍提示"已导出"（09 §7.3）。
     */
    fun exportTo(file: File, records: List<DailyRecordEntity>) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        try {
            BufferedOutputStream(FileOutputStream(file)).use { out ->
                writeZip(out, records)
            }
        } catch (e: Exception) {
            // 半成品留着会让人以为"导出成功了"，先删掉；删不掉也不掩盖真正的错误
            file.delete()
            throw e
        }
    }

    /**
     * 流式写到调用方给的流（SAF 的 `ContentResolver.openOutputStream` 那种）。
     *
     * 只会 `finish()` + `flush()`，**不关闭**调用方的流 —— close 由持有者负责。
     */
    fun exportTo(out: OutputStream, records: List<DailyRecordEntity>) {
        writeZip(out, records)
    }

    fun fileName(): String {
        val d = java.time.LocalDate.now()
        return "理砚助手-backup-$d.zip"
    }

    /**
     * 兼容旧调用点：仍返回整份字节数组。
     *
     * 保留只是为了不打断还没迁移的调用方；它依旧是"全量进内存"，新代码请用上面两个流式重载。
     * 内部同样走流式实现，所以**失败会抛异常**，不会静默返回半个包。
     */
    @Deprecated(
        "会把整份备份拼在内存里；改用 exportTo(file, records) 或 exportTo(out, records)",
        ReplaceWith("exportTo(out, records)")
    )
    fun buildZip(records: List<DailyRecordEntity>): ByteArray {
        val bos = ByteArrayOutputStream()
        exportTo(bos, records)
        return bos.toByteArray()
    }

    // ---------------------------------------------------------------- 内部实现

    private fun writeZip(out: OutputStream, records: List<DailyRecordEntity>) {
        val sorted = records.sortedBy { it.date }
        val zip = ZipOutputStream(BufferedOutputStream(out))
        // 不用 use{}：这个 ZipOutputStream 包着调用方的流，close 会连带关掉别人持有的流。
        // 数据完整性由 finish() 保证（写中央目录），异常时交给上层清理。
        zip.putNextEntry(ZipEntry("backup.json"))
        writeJson(zip, sorted)
        zip.closeEntry()

        sorted.forEach { r ->
            zip.putNextEntry(ZipEntry("daily/${r.date}.md"))
            writeText(zip, buildMarkdown(r))
            zip.closeEntry()
        }

        zip.putNextEntry(ZipEntry("README.txt"))
        writeText(zip, buildReadme(sorted.size))
        zip.closeEntry()

        zip.finish()
        zip.flush()
    }

    /**
     * `backup.json`：用 [JsonWriter] 一条一条写。
     *
     * 单条记录序列化后立刻落进 zip，内存占用与"某一天写了多少字"无关，只与结构有关。
     */
    private fun writeJson(out: OutputStream, records: List<DailyRecordEntity>) {
        val w = JsonWriter(OutputStreamWriter(out, Charsets.UTF_8))
        // 与旧版一致：给人看的缩进（结构不变，只是不整份攒在内存里）
        w.setIndent("  ")
        w.beginObject()
        w.name("app").value("liyan-assistant")
        w.name("version").value(1L)
        w.name("exported").value(System.currentTimeMillis())
        w.name("count").value(records.size.toLong())
        w.name("records").beginArray()
        records.forEach { r -> writeRecord(w, r) }
        w.endArray()
        w.endObject()
        w.flush()
        // 注意：不 close。JsonWriter.close() 会关掉底层的 zip 流
    }

    /** 单条记录 → JSON 对象；字段与旧版 `buildJson` 完全一致 */
    private fun writeRecord(w: JsonWriter, r: DailyRecordEntity) {
        w.beginObject()
        w.name("date").value(r.date)
        r.mood?.let { w.name("mood").value(it.toLong()) }
        r.sleepHours?.let { w.name("sleepHours").value(it) }
        r.energy?.let { w.name("energy").value(it.toLong()) }
        r.expense?.let { w.name("expense").value(it) }
        r.expenseDetail?.let { w.name("expenseDetail").value(it) }
        r.quickNote?.let { w.name("quickNote").value(it) }
        r.weather?.let { w.name("weather").value(it) }
        r.rawJson?.let { w.name("raw").value(it) }
        w.endObject()
    }

    private fun buildMarkdown(r: DailyRecordEntity): String = buildString {
        append("# ${r.date}\n\n")
        r.mood?.let { append("- 心情：$it / 10\n") }
        r.sleepHours?.let { append("- 睡眠：$it 小时\n") }
        r.energy?.let { append("- 精力：$it / 10\n") }
        r.expense?.let { append("- 支出：$it 元\n") }
        r.expenseDetail?.let { append("- 花费明细：$it\n") }
        r.weather?.let { append("- 天气：$it\n") }
        r.note?.let { append("\n$it\n") }
    }

    private fun buildReadme(days: Int): String = buildString {
        append("理砚助手导出（$days 天）\n\n")
        append("backup.json 是权威数据，可在「理砚助手 → 设置 → 导入」里恢复；\n")
        append("daily/ 下的 md 是给人看的同日记录。\n")
    }

    /** 分块写字符串：按 8KB 切，别为一个长文本再 copy 一份大字节数组 */
    private fun writeText(out: OutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        var offset = 0
        while (offset < bytes.size) {
            val len = minOf(CHUNK, bytes.size - offset)
            out.write(bytes, offset, len)
            offset += len
        }
    }

    private const val CHUNK = 8 * 1024
}
