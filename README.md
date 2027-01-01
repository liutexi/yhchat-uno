# Uno

一个基于 **Jetpack Compose + Material 3** 的云湖（Yhchat）第三方 Android 客户端。用 Kotlin 编写，追求顺滑的动效、通透的液态玻璃质感与克制的 Material You 设计语言。

<p align="center">
  <a href="https://github.com/liutexi/yhchat-uno/actions/workflows/build.yml"><img src="https://github.com/liutexi/yhchat-uno/actions/workflows/build.yml/badge.svg" alt="Build Status"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-A97BFF?logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Compose-BOM%202026.09-4285F4?logo=android&logoColor=white" alt="Compose">
  <img src="https://img.shields.io/badge/License-MIT-green.svg" alt="License">
</p>

## 功能特性

**账号与消息**
- 邮箱密码 / Token 两种登录方式，登录信息本地安全存储
- 会话列表、实时聊天，基于 WebSocket 的实时消息收发
- 消息编辑与**编辑历史**（点击「已编辑」查看各次修改前的内容与时间）
- 消息撤回提示，居中浅色展示，克制不打扰
- 图片消息发送，支持云端聊天背景（全局或单会话）

**表情与富文本**
- 云湖内联表情 `[.表情名]` 收发与渲染，内置 111 个 SVG 表情
- Markdown 富文本消息渲染（Material 3 主题）

**外观与个性化**
- 深浅 / 跟随系统三档主题，气泡风格与加载圈样式可切换
- **液态玻璃**：折射玻璃（Backdrop）+ 毛玻璃（Haze）双方案，开关与模糊强度可调，带实时预览
- **MD3 Expressive 动效**：弹簧回弹、方向感知的页面推进动画，动效强度三档可调（含关闭）
- 悬浮底栏、大屏模式（底部导航自动变侧边栏）
- 会话列表与我-设置等页面的状态在切换后完整保留

**设置**
- 分类式设置：外观 / 消息 / 存储 / 关于，支持搜索
- WebSocket 连接状态查看与连接测试
- 图片缓存清理、版本信息、项目主页

**头像**：支持静态图与动态头像（GIF / 视频首帧 / Animated WebP），基于 Coil 加载。

## 技术栈

| 类别 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.4.21 |
| UI | Jetpack Compose（BOM 2026.09.00）、Material 3 |
| 架构 | Compose Navigation、ViewModel、Kotlin Coroutines / Flow |
| 网络 | Retrofit + OkHttp + kotlinx.serialization |
| 实时消息 | WebSocket + Protocol Buffers Lite |
| 本地存储 | DataStore Preferences |
| 图片加载 | Coil（compose / gif / video / svg） |
| 液态玻璃 | Kyant0 Backdrop + Kyant Shapes + Chrisbanes Haze |
| 富文本 | Multiplatform Markdown Renderer (M3) |
| 构建 | AGP 9.4.1 / Gradle 9.9.2 / compileSdk 37.2，Release 启用 R8 压缩 |

依赖版本统一在 `gradle/libs.versions.toml` 中管理。

## 构建

需要 **JDK 17** 与 **Android SDK Platform 37.2**。

```bash
# Debug 包
./gradlew assembleDebug

# Release 包（未签名；签名需配置 keystore.properties 或环境变量）
./gradlew assembleRelease
```

产物位于 `app/build/outputs/apk/`。

### 自定义服务端

默认连接云湖官方服务，可通过 Gradle 属性或环境变量覆盖：

| 用途 | Gradle 属性 | 环境变量 |
| --- | --- | --- |
| HTTP API | `YHCHAT_API_BASE` | `YHCHAT_API_BASE` |
| WebSocket | — | `YHCHAT_WS_BASE` |

```bash
./gradlew assembleRelease -PYHCHAT_API_BASE="https://your-server/"
```

### 本地签名（可选）

在项目根目录创建 `keystore.properties`：

```properties
KEYSTORE_BASE64=<Base64 编码的 jks>
KEYSTORE_PASSWORD=<store 密码>
KEY_ALIAS=<别名>
KEY_PASSWORD=<key 密码>
```

留空时 Release 会退化为未签名包，不影响本地调试。

## CI / CD

`.github/workflows/build.yml` 在每次推送到 `main` / `master` 时自动构建签名 Release APK，并通过云湖 Bot 把构建结果与安装包发送到指定会话/群聊。仓库需配置以下 Secrets / Variables：

- **签名（必填）**：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`
- **云湖通知（可选）**：`YHCHAT_BOT_SEND_TOKEN`、`YHCHAT_BOT_RECV_ID`、`YHCHAT_BOT_RECV_TYPE`（`user` 私聊 / `group` 群聊）

缺少通知凭据只会跳过消息推送，不影响构建。

## 致谢

Uno 的界面设计与交互体验从以下两个优秀项目汲取了大量灵感，在此深表感谢：

- **[Murexide](https://github.com/murexide-project/Murexide)**（mx）——液态玻璃体系、MD3 Expressive 动效与推进动画的重要参考，本项目沿用了其双库玻璃方案与工具链配置思路。
- **[Yhchat_MD3](https://github.com/Kauid323/Yhchat_MD3)**（md3）——Material Design 3 视觉风格与部分页面版式（登录页、整体主题）的参考来源。

同时感谢 Jetpack Compose、Material 3、Kyant0、Chrisbanes 等开源社区提供的优秀组件库。

## 许可证

[MIT](LICENSE) © 2026 LogicTneXus
