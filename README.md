# 理砚助手

> 理砚集 · 作品 03 / [个人网站项目记录](https://adamsly05.github.io/blog/work/liyan-assistant/)

理砚助手是一套独立的 Android AI 工作台：它把多模型对话、受控工具调用、文件工作区、记录、手记、本地备份和内置 Linux 运行环境放在同一个 App 中。

> 这是独立包名 `com.myai.afterimage` 的工程，不是 `com.myai.daily` 记录工具「理砚」的下一版本。两套 App 可以同时安装。

## 能力边界

- 多服务商配置：API Key 和 Token 进入 AndroidKeyStore
- 工具可见性随启用的能力动态变化
- 写入和高风险操作在执行前要求明确确认
- 工具调用进入只追加的审计记录
- 备份包含数据与清单，但不导出 API Key、OAuth Token 或 SSH 密码
- 记录、手记、收件箱、扩展、连接器和助手配置均在本机组织

## 技术栈

- Kotlin + Jetpack Compose + Material 3
- Room 数据库及版本迁移
- Robolectric / Roborazzi 相关测试与截图基线
- 面向旧存储模型的 `targetSdk = 28`，用于兼容内置 PRoot/Linux 执行能力

## 构建

环境要求：JDK 17、Android SDK Platform 35、Android Build-Tools 35.0.1。

```powershell
cd 理砚助手
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

如需构建已签名 release，通过环境变量或本机 Gradle 属性提供：

```powershell
$env:LIYAN_KEYSTORE = "C:\secure\release.keystore"
$env:LIYAN_KEYSTORE_PASSWORD = "由密码管理器注入"
$env:LIYAN_KEY_ALIAS = "release"
$env:LIYAN_KEY_PASSWORD = "由密码管理器注入"
.\gradlew.bat assembleRelease
```

缺少签名参数时，工程不读取仓库内或固定路径中的证书，Gradle 不会得到带签名的 release 产物。不要把真实证书、口令或 Token 提交到源码。

## 当前状态

归档版本为 `2.2.0`，源码保留 142 个主代码文件、52 个测试代码文件、Room 迁移结构和 51 份测试基线资源。本轮完成结构审计与签名配置去硬编码；由于环境未安装 Android SDK/JDK，编译、单测和真机链路由具备工具链的环境复验。

## 开源协议与参与

- 原创源码、测试与项目文档采用 [MIT License](LICENSE)。
- Android 依赖、生成资源和内置 Linux 二进制的许可边界见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
- 涉及工具授权、路径、备份或密钥的改动请先阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。
- 安全问题按 [SECURITY.md](SECURITY.md) 私下报告，不要在公开 Issue 中粘贴真实凭证。
- 版本记录见 [CHANGELOG.md](CHANGELOG.md)。
