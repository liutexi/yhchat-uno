// ============================================================
// Uno — app 模块 build.gradle.kts
// 包名：com.uno.yhchat
// ============================================================
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    // AGP 9.0+ 内置 Kotlin 支持，不再需要 kotlin-android 插件
    alias(libs.plugins.kotlin.compose)         // Kotlin 2.x 的 Compose 编译器插件
    alias(libs.plugins.kotlin.serialization)   // Kotlinx Serialization：登录等 JSON 接口
    alias(libs.plugins.protobuf)               // Protobuf 插件：编译 .proto 生成 Kotlin/Java 类
}

// 读取本地签名配置（仅 Release 用；CI 中通过环境变量注入，不硬编码密码）
val signingProps = Properties()
val signingPropsFile = rootProject.file("keystore.properties")
if (signingPropsFile.exists()) {
    signingPropsFile.inputStream().use { signingProps.load(it) }
}
fun signingValue(key: String): String? =
    signingProps.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: System.getenv(key)?.takeIf { it.isNotBlank() }

// GitHub Secrets 占位：CI 注入 Base64 密钥库，本地无签名时 Release 退化为未签名
val releaseStoreBase64 = signingValue("KEYSTORE_BASE64")
val releaseStorePassword = signingValue("KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("KEY_ALIAS")
val releaseKeyPassword = signingValue("KEY_PASSWORD")
val hasReleaseSigning = releaseStoreBase64 != null && releaseStorePassword != null &&
        releaseKeyAlias != null && releaseKeyPassword != null

android {
    namespace = "com.uno.yhchat"
    // backdrop 2.0.2 要求 API 37.2、Compose 1.13.0 要求 37.1，
    // 用 AGP 9 新语法显式指定 minorApiLevel=2，否则 int 37 只解析到 37.0 会 AAR 元数据校验失败。
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        // 本地编译（无签名）统一用 com.uno.debug，避免覆盖正式版；CI 注入签名时仍为 com.uno.yhchat
        applicationId = if (hasReleaseSigning) "com.uno.yhchat" else "com.uno.debug"
        minSdk = 24
        targetSdk = 37
        versionCode = 4
        versionName = "0.0.4"   // 基础版本号；CI 构建时拼成 0.0.4-<提交哈希>

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 只保留主流 ABI：真机 arm64/armv7，剔除 x86/x86_64 模拟器 so
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        // ----------------------------------------------------
        // API Base URL 占位：
        // 1) 优先读 gradle.properties / -P 传入的 YHCHAT_API_BASE
        // 2) 其次读同名环境变量（GitHub Actions 可注入）
        // 3) 都没有时用云湖官方域名作为默认值，保证本地可运行
        // ----------------------------------------------------
        val apiBase = providers.gradleProperty("YHCHAT_API_BASE").orNull
            ?: System.getenv("YHCHAT_API_BASE")
            ?: "https://chat-go.jwzhd.com/"
        buildConfigField("String", "YHCHAT_API_BASE", "\"$apiBase\"")

        // WebSocket 地址同理，占位符 + 默认值
        val wsBase = System.getenv("YHCHAT_WS_BASE") ?: "wss://chat-ws-go.jwzhd.com/ws"
        buildConfigField("String", "YHCHAT_WS_BASE", "\"$wsBase\"")

        // 副标题统一常量，UI 层直接引用
        buildConfigField("String", "APP_SUBTITLE", "\"for Yhchat\"")
    }

    // Release 签名：CI 把 Base64 密钥库解码成文件后再签名
    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                val keystoreFile = rootProject.file("release.jks")
                // 说明：实际解码由 CI Workflow 在构建前完成（base64 -d > release.jks）
                storeFile = keystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // debug 包也做 R8 代码/资源裁剪：剔除 material-icons-extended 等库中未引用的类与资源，
            // 体积可显著下降；用 proguard-debug-rules.pro 关闭混淆，保留类名与行号便于调试。
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "proguard-debug-rules.pro"
            )
            // applicationId 已在 defaultConfig 按「有无签名」区分，本地统一 com.uno.debug，不再叠加后缀
            versionNameSuffix = "-debug"
        }
        release {
            // 开启 R8 代码压缩 + 资源缩减，剔除未引用的类/资源，显著减小 APK 体积
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // JDK 17：符合任务要求
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    // 只保留中英文资源，剔除依赖库附带的几十种语言翻译
    androidResources {
        localeFilters.clear()
        localeFilters.addAll(listOf("zh", "en"))
    }

    packaging {
        // DataStore 1.1.x 与传递依赖会各自带入 libdatastore_shared_counter.so，
        // 多个来源的同一 ABI 会在 mergeReleaseNativeLibs 阶段冲突。
        // 采用 pickFirst：保留第一个即可（该文件只是多进程计数器，功能不受影响）。
        jniLibs {
            // 多来源重复时保留第一个
            pickFirsts += listOf("**/libdatastore_shared_counter.so")
            // 这些库无法被 strip（AGP 会报 "Unable to strip"），显式跳过 strip，避免 merge 阶段失败
            keepDebugSymbols += listOf(
                "**/libdatastore_shared_counter.so",
                "**/libandroidx.graphics.path.so"
            )
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Kotlin 2.x 用 compilerOptions 取代旧的 kotlinOptions
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// ------------------------------------------------------------
// Protobuf 配置：使用 protoc 生成 Java Lite + Kotlin Lite 代码
// Lite 版本避免与 Android 依赖冲突，且显著减小方法数与包体
// ------------------------------------------------------------
protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:${libs.versions.protobuf.get()}"
    }
    generateProtoTasks {
        all().forEach { task ->
            task.builtins {
                create("java") { option("lite") }
                create("kotlin") { option("lite") }
            }
        }
    }
}

dependencies {
    // ---- AndroidX 基础 ----
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.biometric)   // 指纹/生物识别解锁
    implementation(libs.androidx.fragment.ktx) // BiometricPrompt 需要 FragmentActivity
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // ---- Jetpack Compose ----
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)   // HorizontalPager：表情面板统一分页
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.animation)   // 登录页表单切换动画
    implementation(libs.androidx.compose.material.icons.core) // 登录页输入框/错误条图标
    implementation(libs.androidx.compose.material.icons.extended) // 设置入口等语义化图标（R8 裁剪，体积影响小）

    // ---- Navigation ----
    implementation(libs.androidx.navigation.compose)

    // ---- 网络：Retrofit + OkHttp + Kotlinx Serialization ----
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    // ---- Protocol Buffers Lite ----
    implementation(libs.protobuf.javalite)
    implementation(libs.protobuf.kotlin.lite)

    // ---- DataStore：本地存储 Token ----
    implementation(libs.androidx.datastore.preferences)

    // ---- Coil：会话头像 + 动态头像（GIF / 视频首帧 / Animated WebP）+ 表情 SVG ----
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.coil.video)
    implementation(libs.coil.svg)

    // ---- HTML 消息解析（ksoup）：htmltext 渲染引擎 ----
    implementation(libs.ksoup.html)

    // ---- Markdown 渲染：富文本消息（m3 主题，0.46.0 匹配 Kotlin 2.4.21）----
    implementation(libs.markdown.renderer.m3)
    implementation(libs.latex.renderer)
    implementation(libs.core.splashscreen)

    // ---- 视频播放：media3 ExoPlayer（全屏播放视频消息）----
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    implementation(libs.media3.session)

    // ---- 液态玻璃双库 ----
    // Kyant0 Backdrop：折射玻璃；Kyant Shapes：轮廓形状
    implementation(libs.backdrop)
    implementation(libs.kyant.shapes)
    // Chrisbanes Haze：关闭液态玻璃时的毛玻璃降级（materialBlur / HazeMaterials）
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.haze.blur.materials)

    // ---- Expressive 图形变换加载动画（形状 morph）----
    implementation(libs.graphics.shapes)

    // ---- Mochi Compose：iOS 风格弹簧开关 ----
    implementation(libs.mochi.compose)

    // ---- ZXing：图片二维码自动识别（对齐 Murexide QrCodeDecoder）----
    implementation("com.google.zxing:core:3.5.3")

    // ---- 调试工具 ----
    debugImplementation(libs.androidx.compose.ui.tooling)

    // ---- 测试 ----
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.19")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// AGP 9.4.1 在开启 R8 时会向 APK 写入大量约 64KB 的全零 ZIP 对齐占位记录（约 20MB）。
// 构建完成后自动移除这些占位，重新做标准 zipalign 与 debug 签名，不影响安装与运行。
val optimizeDebugApk by tasks.registering {
    group = "build"
    description = "Strip zero-filled APK padding entries, re-align and re-sign debug APK"
    doLast {
        val apk = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk").get().asFile
        if (apk.exists()) {
            val script = rootProject.file("tools/strip_apk_padding.py").absolutePath
            val process = ProcessBuilder("python3", script, apk.absolutePath)
                .inheritIO()
                .start()
            if (process.waitFor() != 0) {
                throw GradleException("APK 去填充失败")
            }
        }
    }
}
// AGP 9 延迟注册任务，用 configureEach 挂接，避免配置期找不到任务
tasks.configureEach {
    if (name == "assembleDebug") finalizedBy(optimizeDebugApk)
}

