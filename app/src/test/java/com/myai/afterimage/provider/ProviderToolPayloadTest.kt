package com.myai.afterimage.provider

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderToolPayloadTest {

    private val tool = ToolSpec(
        name = "liyan_add_record",
        description = "add a record",
        parametersJson = """{"type":"object","properties":{"note":{"type":"string"}}}""",
        risk = RiskLevel.WRITE
    )

    private val toolHistory = listOf(
        ChatMsg.user("record this"),
        ChatMsg(
            role = "assistant",
            content = "",
            toolCallsJson = """[{"id":"call-1","type":"function","function":{"name":"liyan_add_record","arguments":"{\"note\":\"tea\"}"}}]"""
        ),
        ChatMsg.tool("call-1", "liyan_add_record", "ok")
    )

    @Test
    fun `openai payload keeps native tool definitions and history`() {
        val json = JSONObject(
            OpenAiCompatProvider(Presets.DEEPSEEK, "https://example.com", "key")
                .buildPayload(ChatRequest("model", toolHistory, tools = listOf(tool)))
        )
        assertEquals("liyan_add_record", json.getJSONArray("tools").getJSONObject(0)
            .getJSONObject("function").getString("name"))
        assertTrue(json.getJSONArray("messages").toString().contains("tool_calls"))
        assertTrue(json.getJSONArray("messages").toString().contains("tool_call_id"))
    }

    @Test
    fun `anthropic payload converts definitions and tool history`() {
        val json = JSONObject(
            AnthropicProvider("https://example.com", "key")
                .buildPayload(ChatRequest("claude", toolHistory, tools = listOf(tool)))
        )
        assertEquals("liyan_add_record", json.getJSONArray("tools").getJSONObject(0).getString("name"))
        val messages = json.getJSONArray("messages")
        assertTrue(messages.toString().contains("tool_use"))
        assertTrue(messages.toString().contains("tool_result"))
        assertTrue(messages.toString().contains("call-1"))
    }

    @Test
    fun `gemini payload converts definitions and function responses`() {
        val json = JSONObject(
            GeminiProvider("https://example.com", "key")
                .buildPayload(ChatRequest("gemini", toolHistory, tools = listOf(tool)))
        )
        val declarations = json.getJSONArray("tools").getJSONObject(0)
            .getJSONArray("functionDeclarations")
        assertEquals("liyan_add_record", declarations.getJSONObject(0).getString("name"))
        val contents = json.getJSONArray("contents").toString()
        assertTrue(contents.contains("functionCall"))
        assertTrue(contents.contains("functionResponse"))
    }
}
