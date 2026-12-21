// 理砚助手 · 独立工程（与旧版「理砚手机端」并存，互不影响构建）
//
// 【为什么是独立工程而不是同一工程加 flavor】
// 这次不是功能迭代，是把「记录 App」改成「AI 助手」：两个 App 的 UI 层
// 不会共存，塞进同一个工程只会让两边互相拖慢构建、共享一堆用不上的依赖。
// 旧工程冻结为数据源与对照，新工程从 1.0.0 起算。
//
// 仓库配置沿用旧工程：国内镜像优先、官方源兜底，避免长时间等超时。
pluginManagement {
    repositories {
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/central")
        google()
        mavenCentral()
    }
}

rootProject.name = "LiyanAssistant"
include(":app")
