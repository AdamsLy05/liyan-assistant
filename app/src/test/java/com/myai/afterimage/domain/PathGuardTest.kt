/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 路径白名单测试（09 §3.2 / §8）。
 *
 * 每条用例都对应一种真实攻击面：前缀绕过、`..` 逃逸、其它应用私有目录、外置存储卷。
 * 纯 JVM 测试（临时目录当主存储），不依赖 Android 环境。
 */
class PathGuardTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun base(): File = tmp.root.canonicalFile

    @Test
    fun `工作区与常用目录放行`() {
        listOf(
            "Documents/理砚/workspace/a.txt",
            "Documents/note.md",
            "Download/x.zip",
            "Pictures/1.jpg",
            "DCIM/Camera/a.jpg",
            "Movies/v.mp4",
            "Music/song.mp3",
            "/sdcard/Download/a.apk",
            "/storage/emulated/0/DCIM/Camera/b.jpg",
            File(base(), "Documents/理砚/workspace/absolute.txt").absolutePath
        ).forEach { p ->
            assertNotNull("应放行：$p", PathGuard.resolveSafe(base(), p))
        }
    }

    @Test
    fun `空路径落到工作区`() {
        val f = PathGuard.resolveSafe(base(), "  ")
        assertNotNull(f)
        assertTrue(f!!.path.replace('\\', '/').endsWith("Documents/理砚/workspace"))
    }

    @Test
    fun `前缀相似目录不能绕过`() {
        // 旧实现 startsWith("/sdcard") 会放过这类路径
        listOf("/sdcardXX/a.txt", "DownloadXX/a.txt", "DocumentsX/a.txt").forEach { p ->
            assertNull("应拒绝：$p", PathGuard.resolveSafe(base(), p))
        }
    }

    @Test
    fun `其它应用的私有目录被拒绝`() {
        listOf(
            "Android/data/com.other/files/a.txt",
            "Android/obb/com.other/x.obb",
            "Android/media/com.other/a.jpg",
            "/sdcard/Android/data/com.other/files/a.txt"
        ).forEach { p ->
            assertNull("应拒绝：$p", PathGuard.resolveSafe(base(), p))
        }
    }

    @Test
    fun `目录穿越被规范化后拒绝`() {
        val escaped = PathGuard.resolveSafe(base(), "Download/../../etc/passwd")
        assertNull(".. 逃逸应被拒绝", escaped)
    }

    @Test
    fun `系统目录与非主存储卷被拒绝`() {
        listOf("/system/build.prop", "/data/data/x", "/proc/self/environ", "/storage/1234-5678/DCIM/a.jpg").forEach { p ->
            assertNull("应拒绝：$p", PathGuard.resolveSafe(base(), p))
        }
    }

    @Test
    fun `工作区判定只认工作区`() {
        val ws = PathGuard.resolveSafe(base(), "Documents/理砚/workspace/a.txt")!!
        val dl = PathGuard.resolveSafe(base(), "Download/a.txt")!!
        assertTrue(PathGuard.isInWorkspace(base(), ws))
        assertFalse("Download 不属于工作区", PathGuard.isInWorkspace(base(), dl))
    }

    @Test
    fun `允许根列表是正向列举且不含整盘`() {
        assertFalse("不允许把 Android 目录当根", PathGuard.allowedRoots.any { it.startsWith("Android") })
        assertFalse("不允许整盘放行", PathGuard.allowedRoots.contains("."))
        assertEquals("Documents/理砚/workspace", PathGuard.DEFAULT_RELATIVE)
    }
}
