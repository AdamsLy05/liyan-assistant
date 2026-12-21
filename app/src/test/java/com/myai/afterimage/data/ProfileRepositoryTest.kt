package com.myai.afterimage.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProfileRepositoryTest {
    @Test
    fun `profile save emits one global snapshot and keeps stable id`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ProfileRepository(PrefsStore(context))
        val originalId = repository.profile.value.accountId

        repository.save(
            nickname = "AdamsLy",
            accountId = originalId,
            avatarUri = "content://avatar/new",
            completed = true
        )

        assertEquals("AdamsLy", repository.profile.value.nickname)
        assertEquals(originalId, repository.profile.value.accountId)
        assertEquals("content://avatar/new", repository.profile.value.avatarUri)
        assertTrue(repository.profile.value.completed)
        assertEquals("A", repository.profile.value.initial)

        repository.save("理砚", originalId, null, completed = true)
        assertEquals(originalId, repository.profile.value.accountId)
        assertEquals("理", repository.profile.value.initial)
        assertNotEquals("", originalId)

        val afterRestart = ProfileRepository(PrefsStore(context))
        assertEquals("理砚", afterRestart.profile.value.nickname)
        assertEquals(originalId, afterRestart.profile.value.accountId)
    }
}
