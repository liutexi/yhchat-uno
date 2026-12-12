# ============================================================
# Uno — Proguard / R8 规则（Release 混淆时保留必要类）
# Compose / Serialization / Retrofit / OkHttp 的 consumer rules
# 已由各自 AAR 自动合并，这里只补充本项目特有的反射依赖。
# ============================================================

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# Kotlin 元数据（R8 处理 Kotlin 反射/数据类需要）
-keep class kotlin.Metadata { *; }

# Kotlinx Serialization 编译器生成的 serializer 类
-keepclasseswithmembers class **$$serializer { *; }
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}

# 数据模型：@Serializable 字段按名映射，且 Retrofit 响应用到，保留整个 model 包
-keep class com.uno.yhchat.data.model.** { *; }

# Retrofit 接口（方法/参数注解反射）
-keep interface com.uno.yhchat.data.network.** { *; }

# Protobuf Lite 生成类（字段表反射）
-keep class com.google.protobuf.** { *; }
-keep class com.uno.yhchat.proto.** { *; }

# 抑制已知无害警告，避免 R8 因第三方库 optional 依赖报错
-dontwarn kotlinx.coroutines.**
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn androidx.compose.**
-dontwarn dev.chrisbanes.haze.**
-dontwarn io.github.kyant0.**
