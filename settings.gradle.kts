// ============================================================
// Uno — settings.gradle.kts
// 作用：声明插件仓库、依赖仓库，以及项目包含哪些模块
//
// 仓库顺序：官方源优先，国内镜像兜底。
// androidx / media3 等来自 Google Maven，Compose Multiplatform 等来自 Maven Central；
// 官方源偶发 429 限流或 TLS 抖动时，Gradle 会自动继续尝试后面的镜像，
// 避免镜像异常（5xx / 超时）直接禁用仓库并中断整条 releaseCompileClasspath 解析。
// ============================================================

pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/google")
    }
}

dependencyResolutionManagement {
    // 强制所有依赖只在 settings 里声明的仓库中查找，子模块不得重复声明
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // 官方源不可用时回落镜像
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
    }
}

rootProject.name = "Uno"
include(":app")
