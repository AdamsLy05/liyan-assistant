package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.myai.afterimage.domain.RemoteHostProfile
import com.myai.afterimage.ui.theme.AfterImageTheme
import com.myai.afterimage.ui.theme.LocalLiyanColors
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
class RemoteScreenshotTest {

    @Test
    fun `远程终端暗色`() {
        render("remote_terminal_dark.png", dark = true)
    }

    @Test
    fun `远程终端亮色`() {
        render("remote_terminal_light.png", dark = false)
    }

    private fun render(name: String, dark: Boolean) {
        Palette.apply(if (dark) ThemeMode.NIGHT else ThemeMode.DAY, systemDark = dark)
        RenderPng.render(name) {
            AfterImageTheme(reduceMotionOverride = true) { TerminalSample() }
        }
    }

    @Composable
    private fun TerminalSample() {
        val colors = LocalLiyanColors.current
        Box(Modifier.fillMaxSize().background(colors.bg)) {
            TerminalWorkspace(
                profile = host,
                fingerprint = "SHA256:9vY3…8Qm1",
                lines = sampleLines,
                command = "git status --short",
                commandHistory = listOf("ls -la", "git status", "gradle test"),
                running = false,
                terminalState = rememberLazyListState(),
                onCommandChange = {},
                onRun = {},
                onStop = {},
                onUseHistory = {},
                onClear = {},
                onCopy = {}
            )
        }
    }

    private companion object {
        val host = RemoteHostProfile(
            id = "dev",
            label = "开发服务器",
            host = "192.168.1.100",
            port = 22,
            user = "ubuntu",
            lastUsedAt = 1_764_000_000_000L
        )

        val sampleLines = listOf(
            TerminalLine(
                id = 1,
                command = "ls -la",
                output = "total 24\ndrwxr-xr-x  6 ubuntu ubuntu 4096 Dec  9 00:18 .\ndrwxr-xr-x 18 ubuntu ubuntu 4096 Dec  8 23:40 ..\ndrwxr-xr-x  5 ubuntu ubuntu 4096 Dec  9 00:20 app",
                error = false,
                exitStatus = 0,
                elapsedMs = 184
            ),
            TerminalLine(
                id = 2,
                command = "git status",
                output = "On branch main\nYour branch is up to date with 'origin/main'.\n\nnothing to commit, working tree clean",
                error = false,
                exitStatus = 0,
                elapsedMs = 262
            )
        )
    }
}
