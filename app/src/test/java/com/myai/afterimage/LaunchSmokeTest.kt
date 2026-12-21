/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage

import android.os.Looper
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/**
 * 启动冒烟测试（JVM 里真跑一次 Activity + Compose 组合）。
 *
 * 为什么要有它：用户装 5.0.0 一启动就闪退，而项目约定不做真机验收。
 * 于是把"启动"这件事搬到 JVM：Robolectric 启动真实 [MainActivity]，
 * 走完 onCreate → setContent → 首帧组合，任何崩溃都会在这里抛出真实堆栈（08 §3.3）。
 *
 * 它**不能**替代真机（系统栏、权限、厂商 ROM 差异都不覆盖），
 * 但能覆盖"组合期崩溃 / 资源缺失 / 类初始化失败"这一类最致命的启动问题。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class LaunchSmokeTest {

    @Test
    fun `MainActivity 能启动并完成首帧组合`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // 把主线程排队的消息与 Choreographer 帧全部跑掉：组合、布局、绘制都会在这发生
            repeat(6) { shadowOf(Looper.getMainLooper()).idle() }
            scenario.onActivity { activity ->
                assertNotNull(activity)
                assertNotNull("Compose 根视图应已挂载", activity.window?.decorView)
            }
        }
    }
}
