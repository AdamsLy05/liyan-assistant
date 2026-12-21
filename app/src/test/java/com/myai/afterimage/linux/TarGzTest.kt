/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.linux

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * tar.gz 解包器的单测。
 *
 * 这套逻辑之所以值得测：它替代的是系统 tar，而真机上换掉的唯一原因就是
 * toybox tar 建不了符号链接。如果解包本身再有洞，rootfs 会"看着解完了但跑不起来"，
 * 而且路径穿越是安全问题 —— 一个 29MB 的外来压缩包，不能信它写哪就写哪。
 */
class TarGzTest {

    @Test
    fun `解出目录与文件`() {
        val gz = tarGz(
            entry("dir/", type = '5', mode = 493),
            entry("dir/a.txt", "hello".toByteArray()),
            entry("dir/sub/b.txt", "world!!".toByteArray())
        )
        val dest = tempDir()
        val r = TarGzExtractor().extract(gz.inputStream(), dest)

        assertEquals(File(dest, "dir/a.txt").readText(), "hello")
        assertEquals(File(dest, "dir/sub/b.txt").readText(), "world!!")
        assertEquals(2, r.files)
        assertEquals(1, r.dirs)
    }

    @Test
    fun `拒绝路径穿越`() {
        val gz = tarGz(
            entry("../escape.txt", "bad".toByteArray()),
            entry("a/../../escape2.txt", "bad".toByteArray()),
            entry("ok.txt", "fine".toByteArray())
        )
        val root = tempDir()
        val dest = File(root, "rootfs")
        val r = TarGzExtractor().extract(gz.inputStream(), dest)

        assertFalse(File(root, "escape.txt").exists())
        assertFalse(File(dest.parentFile, "escape2.txt").exists())
        assertTrue(File(dest, "ok.txt").isFile)
        assertEquals(1, r.files)
        assertTrue("穿越项要被计入跳过", r.skipped >= 2)
    }

    @Test
    fun `GNU 长文件名`() {
        val long = "usr/lib/" + "x".repeat(120) + "/libdeep.so"
        val gz = tarGz(
            entry("././@LongLink", long.toByteArray() + byteArrayOf(0), type = 'L'),
            entry("usr/lib/truncated-name", "data".toByteArray())
        )
        val dest = tempDir()
        TarGzExtractor().extract(gz.inputStream(), dest)
        assertTrue(File(dest, long).isFile)
    }

    @Test
    fun `符号链接交给回调处理`() {
        val made = mutableListOf<Pair<String, String>>()
        val gz = tarGz(
            entry("bin/", type = '5', mode = 493),
            entry("bin/sh", type = '2', link = "dash")
        )
        val dest = tempDir()
        val r = TarGzExtractor(makeLink = { link, target ->
            made += link.name to target
            true
        }).extract(gz.inputStream(), dest)

        assertEquals(1, r.links)
        assertEquals(listOf("sh" to "dash"), made)
    }

    @Test
    fun `空路径与点路径被忽略`() {
        val gz = tarGz(entry("./", type = '5', mode = 493), entry("", type = '5'))
        val dest = tempDir()
        val r = TarGzExtractor().extract(gz.inputStream(), dest)
        assertEquals(0, r.files)
        assertTrue(r.skipped >= 1)
    }

    // ------------------------------------------------------------ 造包工具

    private fun tempDir(): File =
        File.createTempFile("liyan-targz", "").let {
            it.delete()
            it.mkdirs()
            it
        }

    private fun tarGz(vararg blocks: ByteArray): ByteArray {
        val raw = ByteArrayOutputStream()
        blocks.forEach { raw.write(it) }
        raw.write(ByteArray(1024))   // 两个全零块 = 归档结束
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(raw.toByteArray()) }
        return out.toByteArray()
    }

    private fun entry(
        name: String,
        data: ByteArray = ByteArray(0),
        type: Char = '0',
        link: String = "",
        mode: Int = 420
    ): ByteArray {
        val header = ByteArray(512)
        name.toByteArray().copyInto(header, 0, 0, minOf(name.length, 100))
        octal(header, 100, 8, mode)
        octal(header, 108, 8, 0)
        octal(header, 116, 8, 0)
        octal(header, 124, 12, data.size)
        octal(header, 136, 12, 0)
        header[156] = type.code.toByte()
        link.toByteArray().copyInto(header, 157, 0, minOf(link.length, 100))
        "ustar".toByteArray().copyInto(header, 257)
        header[263] = 0x30
        header[264] = 0x30

        for (i in 148..155) header[i] = 0x20
        var sum = 0
        for (b in header) sum += b.toInt() and 0xFF
        val chk = String.format("%06o", sum) + "\u0000 "
        chk.toByteArray().copyInto(header, 148, 0, minOf(chk.length, 8))

        val out = ByteArrayOutputStream()
        out.write(header)
        out.write(data)
        val pad = (512 - data.size % 512) % 512
        if (pad > 0) out.write(ByteArray(pad))
        return out.toByteArray()
    }

    private fun octal(h: ByteArray, off: Int, len: Int, value: Int) {
        val s = String.format("%0${len - 1}o", value)
        s.toByteArray().copyInto(h, off, 0, minOf(s.length, len - 1))
        h[off + len - 1] = 0
    }
}
