// ============================================================
// Uno — app 模块 build.gradle.kts
// 包名：com.uno.yhchat
// ============================================================
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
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
    compileSdk = 34

    defaultConfig {
        applicationId = "com.uno.yhchat"   // 用户指定包名
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.0.1"   // CI 会拼成 0.0.1-<提交哈希>

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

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
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // JDK 17：符合任务要求，AGP 8.1.x 原生支持
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Kotlin 1.9.x 需要通过 composeOptions 指定 Compose Compiler 版本
    composeOptions {
        kotlinCompilerExtensionVersion = libs.versions.composeCompiler.get()
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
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
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // ---- Jetpack Compose ----
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.animation)   // 登录页 Tab 指示器 / 表单切换动画
    implementation(libs.androidx.compose.material.icons.extended)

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

    // ---- 调试工具 ----
    debugImplementation(libs.androidx.compose.ui.tooling)

    // ---- 测试 ----
    testImplementation(libs.junit)
}
