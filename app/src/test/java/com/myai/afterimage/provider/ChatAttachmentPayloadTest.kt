package com.myai.afterimage.provider

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatAttachmentPayloadTest {
    private val image = ChatAttachment(
        name = "photo.png",
        mimeType = "image/png",
        sizeBytes = 3,
        base64 = "YWJj"
    )
    private val text = ChatAttachment(
        name = "notes.md",
        mimeType = "text/plain",
        sizeBytes = 5,
        textContent = "hello"
    )

    @Test
    fun `openai compatible sends image and decoded text`() {
        val provider = OpenAiCompatProvider(
            Presets.OPENAI,
            "https://api.openai.com/v1",
            "test"
        )
        val payload = JSONObject(
            provider.buildPayload(
                ChatRequest(
                    model = "gpt-4o-mini",
                    messages = listOf(ChatMsg.user("看看附件", listOf(image, text)))
                )
            )
        )
        val content = payload.getJSONArray("messages").getJSONObject(0).getJSONArray("content")
        assertTrue(content.toString().contains("data:image/png;base64,YWJj"))
        assertTrue(content.toString().contains("hello"))
    }

    @Test
    fun `anthropic sends base64 image source`() {
        val provider = AnthropicProvider("https://api.anthropic.com", "test")
        val payload = JSONObject(
            provider.buildPayload(
                ChatRequest(
                    model = "claude-test",
                    messages = listOf(ChatMsg.user("看看", listOf(image)))
                )
            )
        )
        val block = payload.getJSONArray("messages").getJSONObject(0)
            .getJSONArray("content").getJSONObject(1)
        assertEquals("image", block.getString("type"))
        assertEquals("YWJj", block.getJSONObject("source").getString("data"))
    }

    @Test
    fun `gemini sends inline data parts`() {
        val provider = GeminiProvider("https://generativelanguage.googleapis.com", "test")
        val payload = JSONObject(
            provider.buildPayload(
                ChatRequest(
                    model = "gemini-test",
                    messages = listOf(ChatMsg.user("看看", listOf(image)))
                )
            )
        )
        val parts = payload.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        assertTrue(parts.toString().contains("inlineData"))
        assertTrue(parts.toString().contains("YWJj"))
    }
}
