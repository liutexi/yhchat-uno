// ============================================================
// Uno — 顶层 build.gradle.kts
// 所有插件只在此声明版本（apply false），由 app 模块按需应用，
// 这样多模块项目可以共享同一份插件版本配置。
// ============================================================
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    // Kotlin 2.x 起 Compose 编译器由独立插件提供，不再用 composeOptions 指定版本
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.protobuf) apply false
}

// 注册一个清理任务，方便 CI 在构建前清空旧产物
tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}
