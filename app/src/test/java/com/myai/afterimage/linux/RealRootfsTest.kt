/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.linux

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 拿**真的** Ubuntu base 包跑一遍解包器。
 *
 * 这不是可有可无的补充测试：真机上解包失败的症状是"bash 找不到解释器"，
 * 排查成本极高（要 adb 进去一条条看链接）。这一步在开发机上就能证伪：
 * 只要 `usr/bin/bash` 解出来了、`bin -> usr/bin` 的链接也建了，rootfs 就是完整的。
 *
 * 机器上没有这个包时自动跳过（CI 或换机后不会红）。
 */
class RealRootfsTest {

    private val candidates = listOf(
        "E:\\AndroidDev\\_linux\\ubuntu.tar.gz",
        "E:\\AndroidDev\\_linux\\ubuntu-base-24.04.5-base-arm64.tar.gz"
    )

    @Test
    fun `真包解出 bash 与关键符号链接`() {
        val tarball = candidates.map(::File).firstOrNull { it.isFile }
        assumeTrue("本机没有 ubuntu.tar.gz，跳过真包解包", tarball != null)

        val dest = File(System.getProperty("java.io.tmpdir"), "liyan-rootfs-test")
        dest.deleteRecursively()
        dest.mkdirs()

        val links = mutableMapOf<String, String>()
        val skips = mutableListOf<String>()
        val result = tarball!!.inputStream().use { input ->
            TarGzExtractor(
                makeLink = { link, target ->
                    links[link.name] = target
                    true
                },
                onSkip = { type, name -> skips += "$type $name" }
            ).extract(input, dest)
        }

        println(
            "解包结果：files=${result.files} dirs=${result.dirs} links=${result.links} " +
                "meta=${result.meta} skipped=${result.skipped} bytes=${result.bytes}"
        )
        // 跳过明细：只打前 40 条，够判断是哪一类
        skips.take(40).forEach { println("SKIP  $it") }
        println("按类型统计： " + skips.groupingBy { it.substringBefore(' ') }.eachCount())

        val bash = File(dest, "usr/bin/bash")
        assertTrue("usr/bin/bash 必须解出来", bash.isFile)
        assertTrue("bash 不能是空文件", bash.length() > 100_000)

        assertTrue("必须建出 bin -> usr/bin 这类链接", links.containsKey("bin"))
        assertTrue("bin 应指向 usr/bin，实际是 ${links["bin"]}", links["bin"] == "usr/bin")

        assertTrue("rootfs 要有 /etc", File(dest, "etc").isDirectory)
        assertTrue("rootfs 要有 /usr/lib", File(dest, "usr/lib").isDirectory)

        // 真实 rootfs 是两千多个文件；数量太少说明大量条目被误判成非法路径
        assertTrue("文件数太少，实际 ${result.files}", result.files > 2000)
        // 设备节点/FIFO 之类会被跳过，但绝不该有上千个
        assertTrue("跳过项不该超过 20，实际 ${result.skipped}", result.skipped < 20)
        // dpkg 数据库要完整：曾经因为 canonicalPath 把 274 个带冒号的 dpkg 文件全丢了，
        // 文件数会掉到 2290。这里用 status 这个真实文件兜底（Windows 上带冒号的名字会变成
        // NTFS 数据流，没法用文件名断言，所以不直接查 `libc6:arm64.list`）。
        assertTrue("dpkg 数据库要解出来", File(dest, "var/lib/dpkg/status").isFile)
        assertTrue("dpkg 的 info 目录要有一堆文件", (File(dest, "var/lib/dpkg/info").listFiles()?.size ?: 0) > 50)

        dest.deleteRecursively()
    }
}
