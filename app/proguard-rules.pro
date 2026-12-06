# ============================================================
# Uno — Proguard 规则（Release 混淆时保留必要类）
# ============================================================

# Protobuf Lite 生成的类依赖反射/字段映射，必须保留
-keep class com.google.protobuf.** { *; }
-keep class com.uno.yhchat.proto.** { *; }

# Kotlinx Serialization 生成的 serializer
-keepclasseswithmembers class **$$serializer { *; }
-keep,allowobfuscation,includedescriptorclasses class com.uno.yhchat.data.model.**$$serializer { *; }

# Retrofit 接口与数据模型
-keep interface com.uno.yhchat.data.network.** { *; }
-keep class com.uno.yhchat.data.model.** { *; }

# Compose
-dontwarn androidx.compose.**
