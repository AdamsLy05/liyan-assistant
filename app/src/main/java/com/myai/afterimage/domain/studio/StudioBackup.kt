/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.studio

import android.util.JsonWriter
import com.myai.afterimage.data.db.ActivityEventEntity
import com.myai.afterimage.data.db.AssistantProfileEntity
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.data.db.InboxItemEntity
import com.myai.afterimage.data.db.JournalAttachmentEntity
import com.myai.afterimage.data.db.JournalEntryEntity
import com.myai.afterimage.data.db.StudioExtensionEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class StudioBackupPackage(
    val records: List<DailyRecordEntity>,
    val inbox: List<InboxItemEntity>,
    val extensions: List<StudioExtensionEntity>,
    val activity: List<ActivityEventEntity>,
    val journalEntries: List<JournalEntryEntity>,
    val journalAttachments: List<JournalAttachmentEntity>,
    val assistants: List<AssistantProfileEntity>,
    val preferences: JSONObject?,
    val createdAt: Long,
    val version: Int
)

/**
 * 完整本地备份 v2。
 *
 * 凭证默认排除：扩展 Manifest 会恢复，但 Bearer Token/API Key 必须重新填写。
 * 这是有意的安全边界，不能为了让“恢复后立刻可用”而导出明文秘密。
 */
object StudioBackup {
    private const val MAX_ENTRY_BYTES = 50 * 1024 * 1024
    private const val VERSION = 3

    fun exportTo(
        out: OutputStream,
        records: List<DailyRecordEntity>,
        inbox: List<InboxItemEntity>,
        extensions: List<StudioExtensionEntity>,
        activity: List<ActivityEventEntity>,
        journalEntries: List<JournalEntryEntity>,
        journalAttachments: List<JournalAttachmentEntity>,
        assistants: List<AssistantProfileEntity>,
        preferences: JSONObject
    ) {
        val zip = ZipOutputStream(out)
        zip.putNextEntry(ZipEntry("backup.json"))
        val digest = MessageDigest.getInstance("SHA-256")
        val writer = JsonWriter(OutputStreamWriter(DigestOutputStream(zip, digest), Charsets.UTF_8))
        writer.setIndent("  ")
        writer.beginObject()
        writer.name("app").value("liyan-studio")
        writer.name("version").value(VERSION.toLong())
        writer.name("exported").value(System.currentTimeMillis())
        writer.name("credentialsIncluded").value(false)
        writer.name("records").beginArray()
        records.sortedBy { it.date }.forEach { record -> writeRecord(writer, record) }
        writer.endArray()
        writer.name("studio").beginObject()
        writer.name("inbox").beginArray()
        inbox.forEach { item -> writeInbox(writer, item) }
        writer.endArray()
        writer.name("extensions").beginArray()
        extensions.forEach { ext -> writeExtension(writer, ext) }
        writer.endArray()
        writer.name("activity").beginArray()
        activity.forEach { event -> writeActivity(writer, event) }
        writer.endArray()
        writer.name("journalEntries").beginArray()
        journalEntries.forEach { entry -> writeJournalEntry(writer, entry) }
        writer.endArray()
        writer.name("journalAttachments").beginArray()
        journalAttachments.forEach { attachment -> writeJournalAttachment(writer, attachment) }
        writer.endArray()
        writer.name("assistants").beginArray()
        assistants.forEach { assistant -> writeAssistant(writer, assistant) }
        writer.endArray()
        writer.endObject()
        writer.name("preferencesJson").value(preferences.toString())
        writer.endObject()
        writer.flush()
        zip.closeEntry()

        writeText(
            zip,
            "README.txt",
            "理砚 LY Studio 完整本地备份\n\n" +
                "• 记录、收件箱、扩展清单、活动日志和外观偏好已导出。\n" +
                "• API Key、OAuth Token、SSH 密码不会进入备份。\n" +
                "• 恢复扩展后，需要重新填写凭证。\n"
        )
        writeText(
            zip,
            "manifest.json",
            JSONObject()
                .put("format", "liyan-studio-backup")
                .put("version", VERSION)
                .put("createdAt", System.currentTimeMillis())
                .put("backupSha256", digest.digest().joinToString("") { "%02x".format(it) })
                .put("entryLimitBytes", MAX_ENTRY_BYTES)
                .toString(2)
        )
        zip.finish()
        zip.flush()
    }

    fun parse(input: InputStream): Result<StudioBackupPackage> = runCatching {
        var backupBytes: ByteArray? = null
        var manifest: JSONObject? = null
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when (entry.name) {
                    "backup.json" -> backupBytes = readLimited(zip, MAX_ENTRY_BYTES)
                    "manifest.json" -> manifest = JSONObject(readLimited(zip, 64 * 1024).toString(Charsets.UTF_8))
                }
                zip.closeEntry()
            }
        }
        val bytes = backupBytes ?: error("备份中缺少 backup.json")
        val meta = manifest ?: error("备份中缺少 manifest.json")
        val expected = meta.optString("backupSha256")
        if (expected.isNotBlank()) {
            val actual = MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it) }
            if (!actual.equals(expected, ignoreCase = true)) error("备份完整性校验失败")
        }
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        val version = root.optInt("version", 1)
        val records = mutableListOf<DailyRecordEntity>()
        root.optJSONArray("records")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { records += recordFrom(it) }
            }
        }
        val studio = root.optJSONObject("studio")
        val inbox = mutableListOf<InboxItemEntity>()
        studio?.optJSONArray("inbox")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { inbox += inboxFrom(it) }
            }
        }
        val extensions = mutableListOf<StudioExtensionEntity>()
        studio?.optJSONArray("extensions")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { extensions += extensionFrom(it) }
            }
        }
        val activity = mutableListOf<ActivityEventEntity>()
        studio?.optJSONArray("activity")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { activity += activityFrom(it) }
            }
        }
        val journalEntries = mutableListOf<JournalEntryEntity>()
        studio?.optJSONArray("journalEntries")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { journalEntries += journalEntryFrom(it) }
        }
        val journalAttachments = mutableListOf<JournalAttachmentEntity>()
        studio?.optJSONArray("journalAttachments")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { journalAttachments += journalAttachmentFrom(it) }
        }
        val assistants = mutableListOf<AssistantProfileEntity>()
        studio?.optJSONArray("assistants")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { assistants += assistantFrom(it) }
        }
        StudioBackupPackage(
            records = records,
            inbox = inbox,
            extensions = extensions,
            activity = activity,
            journalEntries = journalEntries,
            journalAttachments = journalAttachments,
            assistants = assistants,
            preferences = root.optJSONObject("preferences")
                ?: runCatching { JSONObject(root.optString("preferencesJson")) }.getOrNull(),
            createdAt = root.optLong("exported", 0),
            version = version
        )
    }

    private fun writeRecord(w: JsonWriter, r: DailyRecordEntity) {
        w.beginObject()
        w.name("date").value(r.date)
        w.nullable("sleepHours", r.sleepHours)
        w.nullable("sleepBed", r.sleepBed)
        w.nullable("sleepWake", r.sleepWake)
        w.nullable("sleepQuality", r.sleepQuality)
        w.nullable("mood", r.mood)
        w.nullable("moodWord", r.moodWord)
        w.nullable("energy", r.energy)
        w.nullable("energyBest", r.energyBest)
        w.nullable("energyWorst", r.energyWorst)
        w.nullable("body", r.body)
        w.nullable("timeline", r.timeline)
        w.nullable("done", r.done)
        w.nullable("delay", r.delay)
        w.nullable("diet", r.diet)
        w.nullable("sport", r.sport)
        w.nullable("expense", r.expense)
        w.nullable("expenseDetail", r.expenseDetail)
        w.nullable("phoneHours", r.phoneHours)
        w.nullable("phoneTop", r.phoneTop)
        w.nullable("phoneUnlock", r.phoneUnlock)
        w.nullable("steps", r.steps)
        w.nullable("sportMin", r.sportMin)
        w.nullable("interact", r.interact)
        w.nullable("info", r.info)
        w.nullable("weather", r.weather)
        w.nullable("emotionPeak", r.emotionPeak)
        w.nullable("redo", r.redo)
        w.nullable("thinkId", r.thinkId)
        w.nullable("thinkKind", r.thinkKind)
        w.nullable("thinkDim", r.thinkDim)
        w.nullable("thinkText", r.thinkText)
        w.nullable("thinkAnswer", r.thinkAnswer)
        w.nullable("note", r.note)
        w.nullable("photos", r.photos)
        w.name("status").value(r.status)
        w.name("quick").value(r.quick)
        w.nullable("quickNote", r.quickNote)
        w.name("updatedAt").value(r.updatedAt)
        w.nullable("rawJson", r.rawJson)
        w.name("importedAt").value(r.importedAt)
        w.endObject()
    }

    private fun writeInbox(w: JsonWriter, i: InboxItemEntity) {
        w.beginObject()
        w.name("kind").value(i.kind)
        w.name("title").value(i.title)
        w.name("content").value(i.content)
        w.name("source").value(i.source)
        w.name("createdAt").value(i.createdAt)
        w.name("updatedAt").value(i.updatedAt)
        w.name("archived").value(i.archived)
        w.name("pinned").value(i.pinned)
        w.endObject()
    }

    private fun writeExtension(w: JsonWriter, e: StudioExtensionEntity) {
        w.beginObject()
        w.name("id").value(e.id)
        w.name("kind").value(e.kind)
        w.name("name").value(e.name)
        w.name("version").value(e.version)
        w.name("author").value(e.author)
        w.name("description").value(e.description)
        w.name("manifestJson").value(e.manifestJson)
        w.name("enabled").value(e.enabled)
        w.name("installedAt").value(e.installedAt)
        w.name("updatedAt").value(e.updatedAt)
        w.endObject()
    }

    private fun writeActivity(w: JsonWriter, a: ActivityEventEntity) {
        w.beginObject()
        w.name("module").value(a.module)
        w.name("action").value(a.action)
        w.name("summary").value(a.summary)
        w.name("riskLevel").value(a.riskLevel)
        w.name("ok").value(a.ok)
        w.name("createdAt").value(a.createdAt)
        w.endObject()
    }

    private fun writeJournalEntry(w: JsonWriter, e: JournalEntryEntity) {
        w.beginObject()
        w.name("id").value(e.id)
        w.name("title").value(e.title)
        w.name("body").value(e.body)
        w.name("createdAt").value(e.createdAt)
        w.name("updatedAt").value(e.updatedAt)
        w.name("pinned").value(e.pinned)
        w.name("draft").value(e.draft)
        w.name("isExample").value(e.isExample)
        w.endObject()
    }

    private fun writeJournalAttachment(w: JsonWriter, a: JournalAttachmentEntity) {
        w.beginObject()
        w.name("entryId").value(a.entryId)
        w.name("uri").value(a.uri)
        w.name("name").value(a.name)
        w.name("mimeType").value(a.mimeType)
        w.name("size").value(a.size)
        w.name("kind").value(a.kind)
        w.name("createdAt").value(a.createdAt)
        w.endObject()
    }

    private fun writeAssistant(w: JsonWriter, a: AssistantProfileEntity) {
        w.beginObject()
        w.name("id").value(a.id)
        w.name("name").value(a.name)
        w.name("description").value(a.description)
        w.name("icon").value(a.icon)
        w.name("systemPrompt").value(a.systemPrompt)
        w.name("toolAllowlistJson").value(a.toolAllowlistJson)
        w.name("skillAllowlistJson").value(a.skillAllowlistJson)
        w.nullable("defaultProviderId", a.defaultProviderId)
        w.nullable("defaultModel", a.defaultModel)
        w.name("builtin").value(a.builtin)
        w.name("createdAt").value(a.createdAt)
        w.name("updatedAt").value(a.updatedAt)
        w.endObject()
    }

    private fun recordFrom(o: JSONObject): DailyRecordEntity = DailyRecordEntity(
        date = o.optString("date"),
        sleepHours = o.optNullableDouble("sleepHours"),
        sleepBed = o.optNullableString("sleepBed"),
        sleepWake = o.optNullableString("sleepWake"),
        sleepQuality = o.optNullableInt("sleepQuality"),
        mood = o.optNullableInt("mood"),
        moodWord = o.optNullableString("moodWord"),
        energy = o.optNullableInt("energy"),
        energyBest = o.optNullableString("energyBest"),
        energyWorst = o.optNullableString("energyWorst"),
        body = o.optNullableString("body"),
        timeline = o.optNullableString("timeline"),
        done = o.optNullableString("done"),
        delay = o.optNullableString("delay"),
        diet = o.optNullableString("diet"),
        sport = o.optNullableString("sport"),
        expense = o.optNullableDouble("expense"),
        expenseDetail = o.optNullableString("expenseDetail"),
        phoneHours = o.optNullableDouble("phoneHours"),
        phoneTop = o.optNullableString("phoneTop"),
        phoneUnlock = o.optNullableInt("phoneUnlock"),
        steps = o.optNullableInt("steps"),
        sportMin = o.optNullableInt("sportMin"),
        interact = o.optNullableString("interact"),
        info = o.optNullableString("info"),
        weather = o.optNullableString("weather"),
        emotionPeak = o.optNullableString("emotionPeak"),
        redo = o.optNullableString("redo"),
        thinkId = o.optNullableString("thinkId"),
        thinkKind = o.optNullableString("thinkKind"),
        thinkDim = o.optNullableString("thinkDim"),
        thinkText = o.optNullableString("thinkText"),
        thinkAnswer = o.optNullableString("thinkAnswer"),
        note = o.optNullableString("note"),
        photos = o.optNullableString("photos"),
        status = o.optString("status", "draft"),
        quick = o.optBoolean("quick", false),
        quickNote = o.optNullableString("quickNote"),
        updatedAt = o.optLong("updatedAt", 0),
        rawJson = o.optNullableString("rawJson"),
        importedAt = o.optLong("importedAt", 0)
    )

    private fun inboxFrom(o: JSONObject): InboxItemEntity = InboxItemEntity(
        kind = o.optString("kind", "text"),
        title = o.optString("title"),
        content = o.optString("content"),
        source = o.optString("source", "backup"),
        createdAt = o.optLong("createdAt"),
        updatedAt = o.optLong("updatedAt"),
        archived = o.optBoolean("archived"),
        pinned = o.optBoolean("pinned")
    )

    private fun extensionFrom(o: JSONObject): StudioExtensionEntity = StudioExtensionEntity(
        id = o.optString("id"),
        kind = o.optString("kind"),
        name = o.optString("name"),
        version = o.optString("version"),
        author = o.optString("author"),
        description = o.optString("description"),
        manifestJson = o.optString("manifestJson"),
        enabled = o.optBoolean("enabled"),
        installedAt = o.optLong("installedAt"),
        updatedAt = o.optLong("updatedAt"),
        lastError = null
    )

    private fun activityFrom(o: JSONObject): ActivityEventEntity = ActivityEventEntity(
        module = o.optString("module"),
        action = o.optString("action"),
        summary = o.optString("summary"),
        riskLevel = o.optString("riskLevel", "READ"),
        ok = o.optBoolean("ok", true),
        createdAt = o.optLong("createdAt")
    )

    private fun journalEntryFrom(o: JSONObject): JournalEntryEntity = JournalEntryEntity(
        id = o.optLong("id"),
        title = o.optString("title"),
        body = o.optString("body"),
        createdAt = o.optLong("createdAt"),
        updatedAt = o.optLong("updatedAt"),
        pinned = o.optBoolean("pinned"),
        draft = o.optBoolean("draft"),
        isExample = o.optBoolean("isExample"),
        deleted = false
    )

    private fun journalAttachmentFrom(o: JSONObject): JournalAttachmentEntity = JournalAttachmentEntity(
        entryId = o.optLong("entryId"),
        uri = o.optString("uri"),
        name = o.optString("name"),
        mimeType = o.optString("mimeType"),
        size = o.optLong("size"),
        kind = o.optString("kind"),
        createdAt = o.optLong("createdAt")
    )

    private fun assistantFrom(o: JSONObject): AssistantProfileEntity = AssistantProfileEntity(
        id = o.optString("id"),
        name = o.optString("name"),
        description = o.optString("description"),
        icon = o.optString("icon", "spark"),
        systemPrompt = o.optString("systemPrompt"),
        toolAllowlistJson = o.optString("toolAllowlistJson", "[]"),
        skillAllowlistJson = o.optString("skillAllowlistJson", "[]"),
        defaultProviderId = o.optNullableString("defaultProviderId"),
        defaultModel = o.optNullableString("defaultModel"),
        builtin = o.optBoolean("builtin"),
        createdAt = o.optLong("createdAt"),
        updatedAt = o.optLong("updatedAt")
    )

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key) else null

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key) else null

    private fun JsonWriter.nullable(key: String, value: String?) {
        if (value == null) name(key).nullValue() else name(key).value(value)
    }

    private fun JsonWriter.nullable(key: String, value: Int?) {
        if (value == null) name(key).nullValue() else name(key).value(value.toLong())
    }

    private fun JsonWriter.nullable(key: String, value: Double?) {
        if (value == null) name(key).nullValue() else name(key).value(value)
    }

    private fun writeText(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun readLimited(input: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val read = input.read(buffer, 0, minOf(buffer.size, limit - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }
}
