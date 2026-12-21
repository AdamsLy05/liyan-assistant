// 顶层构建文件 —— 插件版本与旧工程保持一致，直接复用已下载的依赖缓存。
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    // Room 的注解处理走 KSP（与旧工程同一版本，缓存里已有）
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
}
