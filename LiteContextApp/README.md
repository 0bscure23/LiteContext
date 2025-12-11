# LiteContext Android App

A lightweight Android application inspired by [Glass](https://github.com/pickle-com/glass) and [Everywhere](https://github.com/DearVa/Everywhere).

## Features

*   **Lightweight Context Memory**: Uses Android's Accessibility API to capture text from the screen without heavy video recording or OCR, saving battery and reducing heat.
*   **Local Database**: Stores screen context history locally using Room Database.
*   **Smart Overlay**: A floating "AI" bubble (similar to Everywhere) that can be expanded to interact with the current context.
*   **Privacy Focused**: Processes text locally and filters out password fields.

## Architecture

*   **Language**: Kotlin
*   **UI**: Jetpack Compose
*   **Database**: Room
*   **Services**:
    *   `ContextAccessibilityService`: Background service for capturing screen text.
    *   `OverlayService`: Foreground service for the floating UI.

## Setup & Run

1.  Open this project in **Android Studio**.
2.  Sync Gradle files.
3.  Build and Run on an Android device (Emulator or Physical).
4.  **获取 API Key**:
    *   访问 [Google AI Studio](https://aistudio.google.com/) 并登录。
    *   点击 "Get API key" 创建一个新的 API Key。
    *   复制生成的 Key（格式类似 `AIzaSy...`）。
5.  **在应用中设置 API Key**:
    *   打开应用后，在主界面的 "API Key 设置" 区域粘贴您的 Key。
    *   点击 "保存 API Key" 按钮。
    *   **注意**: API Key 仅存储在您的设备本地，不会上传到任何服务器。
6.  **授予权限**:
    *   点击 "Start Overlay" 并授予 **显示在其他应用上层** 权限。
    *   点击 "Enable Accessibility Service" 并在系统设置中启用 **LiteContext Service**。

## 安全说明

*   **API Key 存储**: 您的 API Key 使用 Android SharedPreferences 存储在设备本地，仅供本应用使用。
*   **不要分享**: 请勿将您的 API Key 分享给他人或提交到公共代码仓库。
*   **密钥轮换**: 如果怀疑 Key 泄露，请在 Google AI Studio 中撤销旧 Key 并创建新 Key。

## Customization

*   **AI Model**: 默认使用 `gemini-1.5-flash` 模型。您可以在 `OverlayService.kt` 的 `getGenerativeModel()` 方法中修改模型名称。
*   **UI**: 修改 `OverlayService.kt` 可以改变悬浮球的外观和交互方式。
