plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.myai.afterimage"
    compileSdk = 35

    defaultConfig {
        // 与旧版 com.myai.daily 不同，因此两个 App 可以同时装在一台手机上。
        // 【不可逆】装到手机后再改就等于又一个新的 App，改之前想清楚。
        applicationId = "com.myai.afterimage"
        minSdk = 26
        /**
         * 【28 是硬门槛，不是保守】
         * Android 16 在 targetSdk ≥ 29 时禁止 App 从自己的可写目录 exec 自带的 ELF
         * （真机实测 error=13）。内置 Ubuntu 的 proot / loader 正是这种情况，
         * 所以 shell_exec 能不能用，只取决于这一行。
         * 与它配套的改动见 AndroidManifest（存储权限退回旧模型）与 FileTools/PhotosScreen
         * 里按 targetSdk 分流的判断 —— 三处必须一起，单独改这行会让文件权限先坏。
         */
        targetSdk = 28
        versionCode = 64
        versionName = "2.2.0"
        vectorDrawables { useSupportLibrary = true }
    }

    /**
     * 长期自用签名：不使用“当前构建机自动生成的 debug.keystore”。
     * 后者每次换云电脑都会变，导致覆盖安装被系统拒绝。
     */
    signingConfigs {
        val signingStorePath =
            providers.gradleProperty("LIYAN_KEYSTORE")
                .orElse(providers.environmentVariable("LIYAN_KEYSTORE"))
                .orNull
        val signingStorePassword =
            providers.gradleProperty("LIYAN_KEYSTORE_PASSWORD")
                .orElse(providers.environmentVariable("LIYAN_KEYSTORE_PASSWORD"))
                .orNull
        val signingKeyAlias =
            providers.gradleProperty("LIYAN_KEY_ALIAS")
                .orElse(providers.environmentVariable("LIYAN_KEY_ALIAS"))
                .orNull
        val signingKeyPassword =
            providers.gradleProperty("LIYAN_KEY_PASSWORD")
                .orElse(providers.environmentVariable("LIYAN_KEY_PASSWORD"))
                .orNull

        if (
            signingStorePath != null &&
            signingStorePassword != null &&
            signingKeyAlias != null &&
            signingKeyPassword != null
        ) {
            create("liyanSelfUse") {
                storeFile = rootProject.file(signingStorePath)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // 沿用 debug 签名：与旧版同一个 keystore，少一层麻烦；
            // 包名不同，所以与旧版并存不冲突。
            signingConfig = signingConfigs.findByName("liyanSelfUse")
        }
    }


    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    /**
     * targetSdk 28 会踩两条"上架规范"类 lint：
     *  - ExpiredTargetSdkVersion（Google Play 要求 33+）：这个 App 不上架，28 是跑 proot 的前提；
     *  - ScopedStorage（建议用分区存储）：正是要靠旧模型才能读写 /sdcard。
     * 只关这两条，别的照样拦 —— 全关等于把 lint 变成摆设。
     */
    lint {
        disable += setOf("ExpiredTargetSdkVersion", "ScopedStorage")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            // Robolectric 需要真实资源（layout/xml/strings）
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            /**
             * 截图回归（Roborazzi）在 JVM 里必须"真画"：
             *  - `robolectric.graphicsMode=NATIVE`：走 Robolectric 的原生图形后端，
             *    LEGACY 模式下 Canvas 是空实现，截出来的 PNG 会是全透明/0x0；
             *  - `roborazzi.test.record=true`：没接 Roborazzi 的 Gradle 插件时它默认只校验不落盘，
             *    没有这个开关 captureRoboImage 什么都不会写。
             * 两个属性对普通单测无影响（只有截图/图形相关代码读它们）。
             */
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("roborazzi.test.record", "true")
                /**
                 * Robolectric 第一次跑某个 SDK 时要去 Maven 拉 `android-all-instrumented`（约 100–200MB）。
                 * 默认走 Maven Central，本机直连会卡在 502 / 超时（与 winget、GitHub 同一类问题）。
                 * 这里指向阿里云公共仓（项目其余依赖也走它）；也可以把 jar 预先放进
                 * `~/.m2/repository/org/robolectric/android-all-instrumented/<版本>/`，做到完全离线。
                 *
                 * 注意：这是**测试基础设施**的属性，不进 APK、不影响运行时行为。
                 */
                it.systemProperty("robolectric.dependency.repo.url", "https://maven.aliyun.com/repository/public")
                it.systemProperty("robolectric.dependency.repo.id", "aliyun")
            }
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            /**
             * SSHJ 通过 BouncyCastle 提供 SSH 所需的经典/EdDSA 密码学能力；
             * Picnic（后量子签名候选）不会被本项目调用，却会带入约 1.2MB 的参数资源。
             * 只移除这些“不会被加载的可选算法资源”，不删 BC 的 SSH/X.509 依赖。
             */
            excludes += "org/bouncycastle/pqc/crypto/picnic/*.bin.properties"
            excludes += "org/bouncycastle/**/CertPathReviewerMessages_de.properties"
        }
    }
}

/**
 * Room schema 导出目录。
 *
 * 【为什么现在才开】`LiyanDb` 从 v1 起就是 `exportSchema = false`，于是 v1–v5 的 schema JSON
 * 从来没有落过盘 —— 这直接导致 `MigrationTestHelper` 用不了（它按版本号去 assets 里读
 * `<库全名>/<版本>.json`，缺一份就建不出旧库）。
 * 打开之后：本次构建会生成 `6.json`，**以后的 v6→v7 迁移就能正常用 MigrationTestHelper 验**；
 * 历史版本（1–5）已经补不回来，所以本次迁移验证改走"用 Room 自己生成的 DDL 造旧库"的路子
 * （见 `app/src/test/java/com/myai/afterimage/data/MigrationTest.kt` 顶部注释）。
 */
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // --- P1 数据与网络 ---
    // Room：会话与消息落库。KSP 生成 DAO 实现。
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    // OkHttp：流式请求。SSE 自己解析，不引 okhttp-sse（它只认 OpenAI 一种形状）。
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // 远程电脑：SSH 只做“用户主动连接自己的机器”，不引入云中转。
    implementation("com.hierynomus:sshj:0.38.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.3")

    testImplementation("junit:junit:4.13.2")
    // JVM 里跑真实渲染/真实 Activity 启动（替代真机验收，见 MEMORY §0.4）
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation(platform("androidx.compose:compose-bom:2024.10.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    // JVM 单测里 android.jar 的 org.json 是空壳（调用即抛 "not mocked"），
    // 换真实实现，才能测审计脱敏这类纯 JSON 逻辑（08 §3.2）
    testImplementation("org.json:json:20240303")

    // --- 截图回归（Roborazzi，替代真机视觉验收）---
    // 坐标与版本已在 Maven Central 核对：roborazzi / roborazzi-compose /
    // roborazzi-junit-rule 的 1.32.2 都存在（该版本线对应 Compose 1.7.x / Robolectric 4.14.x，
    // 与本工程的 compose-bom 2024.10.01、robolectric 4.14.1 同代）。
    // 国内镜像（aliyun public）同步不到的极少数版本，官方 mavenCentral 兜底即可。
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.32.2")
    // 手动 captureRoboImage 之外还想按测试生命周期录/验时用；本次只做录制，先声明不接线。
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:1.32.2")

    // --- 迁移验证 ---
    // MigrationTestHelper 本体。注意：它需要 v1–v5 的 schema JSON，本工程历史版本没导出过，
    // 所以本次 MigrationTest 走的是"Room 生成 DDL 造旧库 + 全链迁移 + Room schema 校验"的等价路子，
    // 不直接调它（原因见 data/MigrationTest.kt）。保留依赖是为了 v7 起的迁移能立刻用标准做法。
    testImplementation("androidx.room:room-testing:2.6.1")
}
