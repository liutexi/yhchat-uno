// ============================================================
// Uno — settings.gradle.kts
// 作用：声明插件仓库、依赖仓库，以及项目包含哪些模块
//
// 仓库顺序：先走镜像，再回落官方。
// GitHub Actions 的出口 IP 经常被 Maven Central 限流（429 Too Many Requests），
// 直接打中央仓库会让整个构建在「配置阶段」就失败，所以镜像排在最前。
// 镜像里不存在的构件会返回 404，Gradle 会自动继续尝试后面的官方仓库。
// ============================================================

pluginManagement {
    repositories {
        // Android Gradle Plugin 走 google 官方，最稳
        google()
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/google")
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    // 强制所有依赖只在 settings 里声明的仓库中查找，子模块不得重复声明
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 镜像优先：google() 偶发 TLS 握手失败时会中断解析而非干净回落，
        // 把阿里镜像排前面，media3 等 google 构件也能稳定下载。
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        google()
        mavenCentral()
    }
}

rootProject.name = "Uno"
include(":app")
