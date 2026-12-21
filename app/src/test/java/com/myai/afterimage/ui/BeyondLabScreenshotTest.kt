package com.myai.afterimage.ui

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
class BeyondLabScreenshotTest {
    @Test
    fun `折光实验室暗色`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("beyond_lab_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                BeyondLabScreen(onBack = {})
            }
        }
    }

    @Test
    fun `折光实验室亮色`() {
        Palette.apply(ThemeMode.DAY, systemDark = false)
        RenderPng.render("beyond_lab_light.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                BeyondLabScreen(onBack = {})
            }
        }
    }
}
