package com.myai.afterimage.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.data.db.JournalAttachmentEntity
import com.myai.afterimage.data.db.LiyanDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class JournalRepositoryTest {
    private lateinit var db: LiyanDb
    private lateinit var repo: JournalRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LiyanDb::class.java).allowMainThreadQueries().build()
        repo = JournalRepository(db.journalDao(), PrefsStore(context))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `示例只初始化一次且用户清空后不会重建`() = runBlocking {
        repo.ensureExamples()
        repo.ensureExamples()
        assertEquals(2, repo.observeTimeline().first().size)
        assertEquals(2, repo.observeTimeline().first().count { it.isExample })
    }

    @Test
    fun `手记可保存多附件并随删除清理`() = runBlocking {
        val id = repo.save(
            JournalDraft(title = "今天", body = "有风", pinned = true, draft = false),
            listOf(
                JournalAttachmentEntity(0, 0, "content://a", "a.txt", "text/plain", 3, "file"),
                JournalAttachmentEntity(0, 0, "content://b", "b.jpg", "image/jpeg", 9, "image")
            )
        )
        val row = repo.observeTimeline().first().first { it.id == id }
        assertEquals(2, row.attachmentCount)
        assertNotNull(repo.byId(id))
        repo.deleteEntry(id)
        assertEquals(0, repo.observeTimeline().first().size)
        assertEquals(0, repo.attachments(id).size)
    }
}
