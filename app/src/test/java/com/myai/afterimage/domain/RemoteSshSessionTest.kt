package com.myai.afterimage.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSshSessionTest {

    @Test
    fun `blank host is rejected before any network call`() = runBlocking {
        var remembered = false
        val session = RemoteSshSession({ null }, { _, _ -> remembered = true })
        val error = runCatching {
            session.connect(RemoteTarget("", 22, "me", "secret"))
        }.exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("主机"))
        assertFalse(remembered)
    }

    @Test
    fun `invalid port and empty credentials are rejected`() = runBlocking {
        val session = RemoteSshSession({ null }, { _, _ -> })
        assertTrue(runCatching {
            session.connect(RemoteTarget("host", 0, "me", "secret"))
        }.exceptionOrNull()?.message.orEmpty().contains("端口"))
        assertTrue(runCatching {
            session.connect(RemoteTarget("host", 22, "", "secret"))
        }.exceptionOrNull()?.message.orEmpty().contains("用户名"))
        assertTrue(runCatching {
            session.connect(RemoteTarget("host", 22, "me", ""))
        }.exceptionOrNull()?.message.orEmpty().contains("密码"))
    }
}
