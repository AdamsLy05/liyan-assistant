package com.myai.afterimage.data

import com.myai.afterimage.data.db.ProviderConfigEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderStatusTest {

    private val config = ProviderConfigEntity(
        id = "cfg_1",
        preset = "deepseek",
        label = "DeepSeek",
        baseUrl = "https://api.deepseek.com",
        model = "deepseek-chat",
        keyRef = "cfg_1"
    )

    @Test
    fun `没有配置是未配置状态`() {
        assertEquals(
            ProviderReadiness.NOT_CONFIGURED,
            ProviderConfigStore.assess(null, null).readiness
        )
    }

    @Test
    fun `有模型但缺 Key 不能发送`() {
        val status = ProviderConfigStore.assess(config, null)
        assertEquals(ProviderReadiness.KEY_MISSING, status.readiness)
        assertFalse(status.canSend)
    }

    @Test
    fun `地址或模型为空是配置不完整`() {
        val status = ProviderConfigStore.assess(config.copy(baseUrl = ""), "sk-test")
        assertEquals(ProviderReadiness.INCOMPLETE, status.readiness)
    }

    @Test
    fun `停用的配置显示为停用而不是可用`() {
        val status = ProviderConfigStore.assess(config.copy(enabled = false), "sk-test")
        assertEquals(ProviderReadiness.DISABLED, status.readiness)
        assertFalse(status.canSend)
    }

    @Test
    fun `配置和 Key 齐全才算可用`() {
        val status = ProviderConfigStore.assess(config, "sk-test")
        assertEquals(ProviderReadiness.READY, status.readiness)
        assertTrue(status.canSend)
        assertEquals("deepseek-chat", status.displayModel)
    }
}
