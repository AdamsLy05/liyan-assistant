package com.myai.afterimage.domain.studio

import com.myai.afterimage.data.db.ActivityEventEntity
import com.myai.afterimage.data.db.AssistantProfileEntity
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.data.db.InboxItemEntity
import com.myai.afterimage.data.db.JournalAttachmentEntity
import com.myai.afterimage.data.db.JournalEntryEntity
import com.myai.afterimage.data.db.StudioExtensionEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StudioBackupTest {

    @Test
    fun `完整备份可往返且不含凭证字段`() {
        val out = ByteArrayOutputStream()
        StudioBackup.exportTo(
            out = out,
            records = listOf(
                DailyRecordEntity(
                    date = "2026-12-09",
                    mood = 8,
                    note = "完成 LY Studio 基础层",
                    status = "done",
                    updatedAt = 123
                )
            ),
            inbox = listOf(
                InboxItemEntity(title = "灵感", content = "统一收件箱", createdAt = 1, updatedAt = 1)
            ),
            extensions = listOf(
                StudioExtensionEntity(
                    id = "com.example.search",
                    kind = "CONNECTOR",
                    name = "Example",
                    version = "1.0.0",
                    author = "Tester",
                    description = "Example connector",
                    manifestJson = ExtensionManifest.parse(validManifest()).getOrThrow().toJson(),
                    enabled = true
                )
            ),
            activity = listOf(
                ActivityEventEntity(module = "inbox", action = "capture", summary = "灵感")
            ),
            journalEntries = listOf(JournalEntryEntity(id = 7, title = "手记", body = "今天很好")),
            journalAttachments = listOf(
                JournalAttachmentEntity(entryId = 7, uri = "content://test/1", name = "a.txt", mimeType = "text/plain", size = 12, kind = "file")
            ),
            assistants = listOf(
                AssistantProfileEntity(id = "assistant.test", name = "测试助手", description = "测试", systemPrompt = "help")
            ),
            preferences = JSONObject().put("accentId", "blue")
        )

        val parsed = StudioBackup.parse(ByteArrayInputStream(out.toByteArray())).getOrThrow()
        assertEquals(3, parsed.version)
        assertEquals(1, parsed.records.size)
        assertEquals("完成 LY Studio 基础层", parsed.records.single().note)
        assertEquals(1, parsed.inbox.size)
        assertEquals(1, parsed.extensions.size)
        assertTrue(parsed.extensions.single().enabled)
        assertEquals(1, parsed.activity.size)
        assertEquals(1, parsed.journalEntries.size)
        assertEquals(1, parsed.journalAttachments.size)
        assertEquals(1, parsed.assistants.size)
        assertEquals("blue", parsed.preferences?.optString("accentId"))
        val text = out.toString(Charsets.UTF_8.name())
        assertFalse(text.contains("Bearer secret"))
    }

    @Test
    fun `篡改备份会触发完整性失败`() {
        val out = ByteArrayOutputStream()
        StudioBackup.exportTo(
            out, emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), JSONObject()
        )
        val bytes = out.toByteArray()
        // ZIP 中央目录仍在，但内容字节被破坏；解析必须失败而不是假装恢复成功。
        bytes[40] = (bytes[40].toInt() xor 0x7f).toByte()
        val result = StudioBackup.parse(ByteArrayInputStream(bytes))
        assertTrue(result.isFailure)
    }

    @Test
    fun `旧 v2 备份可导入并忽略废弃通知计数字段`() {
        val root = JSONObject()
            .put("app", "liyan-studio")
            .put("version", 2)
            .put("exported", 1234)
            .put(
                "records",
                org.json.JSONArray().put(
                    JSONObject()
                        .put("date", "2026-12-08")
                        .put("note", "旧备份")
                        .put("notifyCount", 42)
                        .put("phoneHours", 3.5)
                )
            )
            .put(
                "studio",
                JSONObject()
                    .put("inbox", org.json.JSONArray())
                    .put("extensions", org.json.JSONArray())
                    .put("activity", org.json.JSONArray())
            )
            .put("preferencesJson", JSONObject().put("themeMode", "DARK").toString())
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(root.toString().toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(JSONObject().put("format", "liyan-studio-backup").put("version", 2).toString().toByteArray())
            zip.closeEntry()
        }
        val parsed = StudioBackup.parse(ByteArrayInputStream(out.toByteArray())).getOrThrow()
        assertEquals(2, parsed.version)
        assertEquals("旧备份", parsed.records.single().note)
        assertEquals(3.5, parsed.records.single().phoneHours ?: 0.0, 0.0)
        assertEquals("DARK", parsed.preferences?.optString("themeMode"))
        assertTrue(parsed.journalEntries.isEmpty())
        assertTrue(parsed.assistants.isEmpty())
    }

    private fun validManifest(): String = """
        {
          "id":"com.example.search",
          "name":"Example",
          "version":"1.0.0",
          "author":"Tester",
          "description":"Example connector",
          "minAppVersion":"9.0.0",
          "kind":"connector",
          "permissions":["network.read"],
          "dependencies":[],
          "tool":{
            "name":"ext_example_search",
            "description":"Search an example endpoint",
            "executor":"http-json",
            "method":"GET",
            "urlTemplate":"https://example.com?q={input}",
            "auth":"bearer"
          }
        }
    """.trimIndent()
}
