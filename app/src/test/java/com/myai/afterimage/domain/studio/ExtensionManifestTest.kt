package com.myai.afterimage.domain.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionManifestTest {

    @Test
    fun `合法 GET 连接器通过校验`() {
        val json = manifestJson(
            method = "GET",
            endpoint = "https://example.com/search?q={input}",
            permission = "network.read"
        )
        val manifest = ExtensionManifest.parse(json).getOrThrow()
        assertNull(ExtensionManifestValidator.validate(manifest))
        assertEquals(ExtensionKind.CONNECTOR, manifest.kind)
        assertEquals("ext_example_search", manifest.tool.name)
    }

    @Test
    fun `公网明文与缺权限被拒绝`() {
        val plainHttp = ExtensionManifest.parse(
            manifestJson("GET", "http://example.com?q={input}", "network.read")
        ).getOrThrow()
        assertNotNull(ExtensionManifestValidator.validate(plainHttp))

        val missingPermission = ExtensionManifest.parse(
            manifestJson("POST", "https://example.com/hook", "network.read")
        ).getOrThrow()
        assertNotNull(ExtensionManifestValidator.validate(missingPermission))
    }

    @Test
    fun `最低版本过高与未知权限被拒绝`() {
        val tooNew = ExtensionManifest.parse(
            manifestJson("GET", "https://example.com?q={input}", "network.read")
                .replace("\"minAppVersion\":\"9.0.0\"", "\"minAppVersion\":\"99.0.0\"")
        ).getOrThrow()
        assertNotNull(ExtensionManifestValidator.validate(tooNew))

        val unknownPermission = ExtensionManifest.parse(
            manifestJson("GET", "https://example.com?q={input}", "files.all")
        ).getOrThrow()
        assertNotNull(ExtensionManifestValidator.validate(unknownPermission))
    }

    @Test
    fun `内建插件清单可解析并具备读取权限`() {
        val parsed = BuiltinExtensions.all.map { ExtensionManifest.parse(it.toJson()).getOrThrow() }
        assertTrue(parsed.all { it.permissions.isNotEmpty() })
        assertTrue(parsed.all { ExtensionManifestValidator.validate(it) == null })
    }

    @Test
    fun `应用版本重置为 1 后旧 minAppVersion 清单仍兼容`() {
        val manifest = ExtensionManifest.parse(
            manifestJson("GET", "https://example.com?q={input}", "network.read")
        ).getOrThrow()
        assertNull(ExtensionManifestValidator.validate(manifest, currentAppVersion = "1.0.0"))
    }

    private fun manifestJson(method: String, endpoint: String, permission: String): String = """
        {
          "id":"com.example.search",
          "name":"Example Search",
          "version":"1.0.0",
          "author":"Tester",
          "description":"A test extension",
          "minAppVersion":"9.0.0",
          "kind":"connector",
          "permissions":["$permission"],
          "dependencies":[],
          "tool":{
            "name":"ext_example_search",
            "description":"Search an example endpoint",
            "executor":"http-json",
            "method":"$method",
            "urlTemplate":"$endpoint",
            "auth":"none"
          }
        }
    """.trimIndent()
}
