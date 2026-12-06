// ============================================================
// Uno — settings.gradle.kts
// 作用：声明插件仓库、依赖仓库，以及项目包含哪些模块
// ============================================================

pluginManagement {
    repositories {
        // Gradle 官方插件门户（protobuf 插件在这里）
        gradlePluginPortal()
        // Android Gradle Plugin 在 google() 仓库
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    // 强制所有依赖只在 settings 里声明的仓库中查找，子模块不得重复声明
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Uno"
include(":app")
