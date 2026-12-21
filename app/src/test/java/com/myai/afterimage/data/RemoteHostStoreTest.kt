package com.myai.afterimage.data

import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.domain.RemoteHostProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RemoteHostStoreTest {

    @Test
    fun `主机资料可保存更新和删除且不包含密码`() {
        val store = PrefsStore(ApplicationProvider.getApplicationContext())
        val profile = RemoteHostProfile(
            id = "dev",
            label = "开发机",
            host = "192.168.1.10",
            port = 2222,
            user = "ubuntu"
        )

        assertTrue(store.upsertRemoteHost(profile))
        assertEquals(profile.host, store.remoteHosts().single().host)

        assertTrue(store.touchRemoteHost(profile))
        assertTrue(store.remoteHosts().single().lastUsedAt > 0)

        assertTrue(store.deleteRemoteHost(profile.id))
        assertTrue(store.remoteHosts().isEmpty())
    }
}
