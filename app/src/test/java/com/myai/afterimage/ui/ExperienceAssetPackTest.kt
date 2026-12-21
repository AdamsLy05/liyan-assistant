package com.myai.afterimage.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.data.experience.VisualMaterial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExperienceAssetPackTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `every selectable material is packaged and readable`() {
        val materials = VisualMaterial.entries.filter { it != VisualMaterial.AUTO }
        assertEquals(10, materials.size)
        materials.forEach { material ->
            val size = context.assets.open(material.asset).use { input ->
                var total = 0L
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                }
                total
            }
            assertTrue("${material.id} must be a packaged WebP texture", material.asset.endsWith(".webp"))
            assertTrue("${material.id} is unexpectedly small", size > 200_000L)
        }
    }

    @Test
    fun `semantic sound pack is packaged`() {
        val sounds = listOf("ai_complete", "success", "error")
        sounds.forEach { name ->
            val bytes = context.assets.open("experience/audio/$name.wav").use { it.readBytes() }
            assertTrue("$name.wav is empty", bytes.size > 8_000)
            assertEquals('R'.code.toByte(), bytes[0])
            assertEquals('I'.code.toByte(), bytes[1])
        }
    }
}
