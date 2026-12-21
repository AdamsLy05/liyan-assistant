package com.myai.afterimage.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.myai.afterimage.data.db.MessageEntity
import com.myai.afterimage.provider.ChatAttachment
import com.myai.afterimage.ui.theme.AfterImageTheme
import com.myai.afterimage.ui.theme.Palette
import com.myai.afterimage.ui.theme.ThemeMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "zh-rCN-w411dp-h891dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@Suppress("DEPRECATION")
class Beyond3ScreenshotTest {
    @Test
    fun `附件与语义贴纸消息`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        val attachment = ChatAttachment(
            name = "旅行分镜.md",
            mimeType = "text/markdown",
            sizeBytes = 2048,
            textContent = "第一幕：清晨出发\n第二幕：穿过隧道"
        )
        RenderPng.render("beyond3_semantic_attachment_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                Box(Modifier.fillMaxSize()) {
                    MessageRow(
                        m = MessageEntity(
                            id = 1,
                            conversationId = 1,
                            role = "user",
                            content = "根据这个分镜帮我生成一段视频",
                            attachmentsJson = ChatAttachment.listToJson(listOf(attachment)),
                            createdAt = 1
                        ),
                        liveStreaming = "",
                        liveReasoning = "",
                        busy = false,
                        model = "deepseek-chat",
                        onLongPress = {}
                    )
                }
            }
        }
    }

    @Test
    fun `法律与声明中心`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("beyond3_legal_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                LegalCenterScreen(onBack = {})
            }
        }
    }
}
