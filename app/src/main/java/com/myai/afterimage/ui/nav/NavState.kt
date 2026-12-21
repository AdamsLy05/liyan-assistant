/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * 导航状态（唯一所有者）。
 *
 * 规范依据：03 §6（状态保留与恢复）、§9.2（rememberSaveable / SavedStateHandle）、
 *          §12（禁止全局布尔模拟导航历史）、§5.1（返回优先级）。
 *
 * 相对 4.4.0 的三处修正：
 *  1. **可保存**：栈旋转屏幕和进程重建后可恢复。
 *  2. **单一所有者**：路由栈只在这里改，方法名即语义。
 *  3. **返回语义集中**：覆盖层 → 路由栈 → 顶层页面。
 *
 * 1.0.1 起旧综合抽屉已移除，导航不再保存抽屉状态。
 */
@Stable
class LiyanNavState internal constructor(
    initialStack: List<String>
) {
    var stack: List<String> by mutableStateOf(initialStack.toList())
        private set

    /** 最近一次是"返回"还是"前进"：只影响转场方向，不参与业务 */
    var backNavigating: Boolean by mutableStateOf(false)
        private set

    val current: String? get() = stack.lastOrNull()
    val canGoBack: Boolean get() = stack.isNotEmpty()

    /** 进子页面。重复点同一个目标不会叠两层（03 §11.5 连续快速点击） */
    fun push(key: String) {
        if (key.isBlank()) return
        if (stack.lastOrNull() == key) return
        backNavigating = false
        stack = stack + key
    }

    /** 返回上一级。返回 false 表示已经在根（交给上层决定是否退出） */
    fun pop(): Boolean {
        if (stack.isEmpty()) return false
        backNavigating = true
        stack = stack.dropLast(1)
        return true
    }

    companion object {
        /**
         * 快照/还原拆成纯函数，便于单测（05 §9.4 状态来源明确；08 §3.2 可测试性）。
         *
         * 只存"必要的可恢复状态"，不存动画与瞬时值（03 §6.3）。
         */
        internal fun encode(nav: LiyanNavState): List<Any?> = listOf(nav.stack)

        internal fun decode(snapshot: List<Any?>): LiyanNavState {
            @Suppress("UNCHECKED_CAST")
            val stack = (snapshot.getOrNull(0) as? List<String>) ?: emptyList()
            return LiyanNavState(initialStack = stack)
        }

        val Saver: Saver<LiyanNavState, Any> = Saver(
            save = { encode(it) },
            restore = { decode(it as List<Any?>) }
        )
    }
}

@Composable
fun rememberLiyanNavState(): LiyanNavState =
    rememberSaveable(saver = LiyanNavState.Saver) { LiyanNavState(emptyList()) }

/**
 * 返回事件的**唯一**处理器（03 §5.1 / §9.3 / §12.6）。
 *
 * 优先级（自上而下，命中即止）：
 *  1. 覆盖层（自定义页面、全屏查看）→ 关闭它；
 *  2. 路由栈 → 退一级；
 *  3. 根页面 → 交给 [onExitRequested]（本项目是"再按一次退出"）。
 *
 * 以前这里有两个 `BackHandler`（ChatShell 一个、MainActivity 一个）互相抢事件，
 * 导致"一次返回关两层"或"抽屉开着却直接退到聊天"。现在只剩这一个。
 */
@Composable
fun LiyanBackHandler(
    nav: LiyanNavState,
    overlayVisible: Boolean,
    onCloseOverlay: () -> Unit,
    onRootBack: () -> Boolean = { false },
    onExitRequested: () -> Unit,
) {
    BackHandler {
        when {
            overlayVisible -> onCloseOverlay()
            nav.canGoBack -> nav.pop()
            else -> if (!onRootBack()) onExitRequested()
        }
    }
}
