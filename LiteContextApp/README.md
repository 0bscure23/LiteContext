# LiteContext Android 应用

一款轻量级 Android 应用，灵感来自 [Glass](https://github.com/pickle-com/glass) 和 [Everywhere](https://github.com/DearVa/Everywhere)。

## 功能特性

*   **轻量上下文记忆**：使用 Android 无障碍（Accessibility）API 抓取屏幕文字内容，不做重视频录制或 OCR，尽量省电/降发热。
*   **本地数据库**：使用 Room 在本地保存最近的屏幕上下文日志。
*   **智能悬浮窗**：桌面悬浮“AI”小球（类似 Everywhere），点击展开后可基于当前上下文提问。
*   **AI 问答（ModelScope / OpenAI 兼容接口）**：将“最近少量上下文 + 你的问题”发送到云端模型，并在悬浮窗中显示回答。
*   **隐私优先**：上下文默认仅存本地；只有在你点击“Ask AI”时，才会上传最少必要信息用于回答。

## 架构说明

*   **语言**：Kotlin
*   **UI**：Jetpack Compose
*   **数据库**：Room
*   **网络**：OkHttp（调用 OpenAI 兼容 `chat/completions`）
*   **服务**：
    *   `ContextAccessibilityService`：后台无障碍服务，用于捕获屏幕文字上下文。
    *   `OverlayService`：前台服务，用于展示悬浮窗与发起 AI 请求。

## 安装与运行

1.  用 **Android Studio** 打开本项目。
2.  同步 Gradle。
3.  在 Android 设备上运行（模拟器或真机均可）。

4.  **获取 API Token（ModelScope）**：
    *   本项目当前使用 ModelScope 的 OpenAI 兼容接口：`https://api-inference.modelscope.cn/v1/chat/completions`
    *   你需要一个可用的 ModelScope Token（用于 `Authorization: Bearer <token>`）。

5.  **在应用中设置 API Key（Token）**：
    *   打开应用后，在主界面的 “API Key 设置” 区域粘贴你的 Token。
    *   点击 “保存 API Key”。
    *   说明：Token 仅保存在设备本地（SharedPreferences）。

6.  **授予权限**：
    *   点击 “Start Overlay / Grant Permission” 并授予 **显示在其他应用上层** 权限。
    *   点击 “Enable Accessibility Service” 并在系统设置中启用 **LiteContext Service**。

7.  **使用**：
    *   返回桌面，点击悬浮球展开。
    *   输入问题（例如“总结屏幕内容/翻译/写回复”），点击 “Ask AI”。
    *   如需中断请求，点击 “Stop”。

## 构建 Release APK（已签名）

项目已配置 `release` 使用 debug keystore 进行签名（便于真机安装测试）。在项目根目录执行：

```bash
./gradlew assembleRelease
```

APK 输出位置通常为：

* `app/build/outputs/apk/release/app-release.apk`

## 安全说明

*   **API Token 存储**：Token 使用 Android SharedPreferences 存储在设备本地，仅供本应用使用。
*   **不要分享**：请勿将 Token 分享给他人或提交到公共代码仓库。
*   **最小上传**：仅在你点击 “Ask AI” 时，才会把“最近少量上下文 + 你的问题”发到云端模型。

## 自定义配置

*   **模型 / 接口地址**：在 `OverlayService.kt` 中修改：
    * `openAiCompatBaseUrl`（默认 `https://api-inference.modelscope.cn/v1`）
    * `defaultModelId`（默认 `deepseek-ai/DeepSeek-V3.2`）
*   **系统提示词**：在 `OverlayService.kt` 的 `systemPrompt` 中可调整助手风格与规则。
*   **界面**：修改 `OverlayService.kt` 的 Compose 内容可改变悬浮球外观与交互。

## 常见问题排查

*   **无法输入/键盘不弹**：展开悬浮窗后才会获取焦点，折叠态不会拦截触摸。
*   **AI 报错 401/403**：检查 Token 是否正确、是否有调用权限。
*   **AI 报错 429/Quota**：通常是额度/限流问题，换 Token 或稍后再试。
