package com.myai.afterimage.domain.studio

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class McpClientTest {
    @Test
    fun `MCP tools list maps remote names and input schema without executing code`() {
        val tools = JSONArray()
            .put(
                JSONObject()
                    .put("name", "search_docs")
                    .put("description", "Search the documentation")
                    .put(
                        "inputSchema",
                        JSONObject()
                            .put("type", "object")
                            .put("properties", JSONObject().put("query", JSONObject().put("type", "string")))
                    )
            )
        val parsed = McpClient.parseTools(tools, "https://mcp.example.com/mcp", true)
        assertEquals(1, parsed.size)
        assertEquals("search_docs", parsed.single().remoteName)
        assertEquals("mcp-http", parsed.single().executor)
        assertEquals("bearer", parsed.single().auth)
        assertTrue(parsed.single().inputSchemaJson.contains("\"query\""))
    }

    @Test
    fun `MCP manifest generates valid ext names and preserves endpoint`() {
        val tool = ExtensionToolDefinition(
            name = "placeholder",
            description = "Remote search",
            executor = "mcp-http",
            method = "POST",
            urlTemplate = "https://mcp.example.com/mcp",
            auth = "none",
            remoteName = "search-docs"
        )
        val info = McpServerInfo("Docs MCP", "1.2.3", listOf(tool))
        val manifest = McpClient.toManifest("https://mcp.example.com/mcp", info, false)
        assertEquals("ext_mcp_search_docs", manifest.tool.name)
        assertEquals("search-docs", manifest.tool.remoteName)
        assertEquals(null, ExtensionManifestValidator.validate(manifest))
        assertEquals("search-docs", ExtensionManifest.parse(manifest.toJson()).getOrThrow().tool.remoteName)
    }

    @Test
    fun `MCP content flattening keeps text and marks non-text blocks`() {
        val result = JSONObject().put(
            "content",
            JSONArray()
                .put(JSONObject().put("type", "text").put("text", "hello"))
                .put(JSONObject().put("type", "image").put("data", "ignored"))
        )
        val text = McpClient.flattenContent(result)
        assertTrue(text.contains("hello"))
        assertTrue(text.contains("[image]"))
    }

    @Test
    fun `MCP discovery rejects non-https endpoints before networking`() {
        val result = kotlinx.coroutines.runBlocking {
            McpClient.discover("http://example.com/mcp", null)
        }
        assertTrue(result.isFailure)
    }
}
