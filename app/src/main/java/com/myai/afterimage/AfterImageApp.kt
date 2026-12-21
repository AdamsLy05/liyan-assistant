/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage

import android.app.Application

/**
 * 应用级单例。
 *
 * onCreate 只做三件事，且都不在主线程做重活：
 *  1. 初始化依赖容器；
 *  2. 后台建工作区目录（外置存储首次访问可能几十毫秒，别拖首帧）；
 *  3. **自动下载内置 Linux**（用户要求"打开软件自行开始下载"，不必再去设置里点）。
 *     只在没装、且机型是 arm64 时触发；设置里可以关掉。
 */
class AfterImageApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)

        Thread {
            runCatching { com.myai.afterimage.domain.Workspace.ensure() }
        }.apply { isDaemon = true; name = "workspace-init" }.start()

        Thread {
            runCatching { kotlinx.coroutines.runBlocking { AppGraph.studio.ensureBuiltins() } }
        }.apply { isDaemon = true; name = "studio-builtins" }.start()

        Thread {
            runCatching {
                kotlinx.coroutines.runBlocking {
                    AppGraph.journals.ensureExamples()
                    AppGraph.assistants.ensureBuiltins()
                }
            }
        }.apply { isDaemon = true; name = "studio-content-seed" }.start()

        // 自动装 Linux：后台下载 + 解包，用户能照常用聊天，装好后工具自然可用
        runCatching {
            val linux = AppGraph.linux
            if (!linux.installed() &&
                AppGraph.prefs.autoInstallLinux() &&
                com.myai.afterimage.linux.LinuxRuntime.archSupported()
            ) {
                linux.installInBackground()
            }
        }

        // 重装/重启后把提醒闹钟重新排上（否则设置还在，闹钟已经丢了）
        runCatching { if (AppGraph.prefs.reminderEnabled()) com.myai.afterimage.system.Reminder.schedule(this) }
    }
}
