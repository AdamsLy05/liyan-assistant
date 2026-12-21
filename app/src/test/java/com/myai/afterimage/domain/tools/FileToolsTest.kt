package com.myai.afterimage.domain.tools

import android.Manifest
import android.app.Application
import android.os.Environment
import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.provider.ToolCall
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FileToolsTest {
    private lateinit var app: Application
    private lateinit var tools: FileTools
    private val storage: File
        get() = Environment.getExternalStorageDirectory()
    private val workspace: File
        get() = File(storage, "Documents/理砚/workspace")
    private val trash: File
        get() = File(storage, "Documents/理砚/.trash")

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        workspace.deleteRecursively()
        trash.deleteRecursively()
        workspace.mkdirs()
        tools = FileTools(app, permissionOverride = true)
    }

    @Test
    fun `文件工具注册表包含删除移动与恢复`() {
        val names = tools.specs.map { it.name }.toSet()
        assertTrue("file_delete" in names)
        assertTrue("file_move" in names)
        assertTrue("file_restore" in names)
    }

    @After
    fun tearDown() {
        workspace.deleteRecursively()
        trash.deleteRecursively()
    }

    @Test
    fun `删除默认进入回收目录并能恢复`() = runBlocking {
        val file = File(workspace, "note.txt").apply { writeText("hello") }
        val deleted = tools.execute(
            ToolCall("1", "file_delete", JSONObject().put("path", file.absolutePath).toString())
        )!!
        assertTrue("${deleted.summary}\n${deleted.modelText}", deleted.ok)
        assertFalse(file.exists())
        val trashPath = deleted.modelText.lineSequence()
            .first { it.startsWith("回收路径：") }
            .substringAfter("回收路径：")
        assertTrue(File(trashPath).exists())

        val restored = tools.execute(
            ToolCall("2", "file_restore", JSONObject().put("trash_path", trashPath).toString())
        )!!
        assertTrue("${restored.summary}\n${restored.modelText}", restored.ok)
        assertTrue(file.exists())
        assertTrue(file.readText() == "hello")
    }

    @Test
    fun `覆盖写入必须显式确认且旧文件先备份`() = runBlocking {
        val file = File(workspace, "draft.md").apply { writeText("old") }
        val denied = tools.execute(
            ToolCall(
                "1",
                "file_write",
                JSONObject().put("path", file.absolutePath).put("content", "new").toString()
            )
        )!!
        assertFalse(denied.ok)
        assertTrue(file.readText() == "old")

        val overwritten = tools.execute(
            ToolCall(
                "2",
                "file_write",
                JSONObject()
                    .put("path", file.absolutePath)
                    .put("content", "new")
                    .put("overwrite", true)
                    .toString()
            )
        )!!
        assertTrue("${overwritten.summary}\n${overwritten.modelText}", overwritten.ok)
        assertTrue(file.readText() == "new")
        val backups = trash.walkTopDown().filter { it.isFile && it.name == "draft.md" }.toList()
        assertTrue(backups.isNotEmpty())
        assertTrue(backups.first().readText() == "old")
    }

    @Test
    fun `移动目标存在时拒绝静默覆盖`() = runBlocking {
        val from = File(workspace, "from.txt").apply { writeText("from") }
        val to = File(workspace, "to.txt").apply { writeText("to") }
        val result = tools.execute(
            ToolCall(
                "1",
                "file_move",
                JSONObject().put("from", from.absolutePath).put("to", to.absolutePath).toString()
            )
        )!!
        assertFalse(result.ok)
        assertTrue(from.exists())
        assertTrue(to.readText() == "to")
    }
}

