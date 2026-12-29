# CapsuleLite

面向 Android 16+ 与 Wear OS 7 的轻量级原生 Live Updates（实时更新）胶囊通知工具，采用官方 Material 3 Expressive (MD3e) 组件构建，无联网权限，纯本地运行。

包名：`io.github.bqj6666.capsulelite`

## 核心功能

- **日程行程胶囊**：读取本地日历中的火车（12306）与航班行程，自动生成带倒计时进度条的 Live Updates 通知，支持一键跳转 12306 或航旅纵横。
- **快递取件码胶囊**：监听本地快递短信，提取驿站与取件码并以实时状态胶囊展示（单件长取件码自动优化手表端显示）。
- **短信验证码胶囊**：识别短信验证码并提供快捷复制操作，不上传任何数据。
- **原短信通知拦截（可选）**：识别到取件码或验证码短信后，通过系统 `NotificationListenerService` 自动撤回原短信应用通知，避免状态栏和手表重复提醒（不删除短信本身）。支持在控制页开关，并可通过 Root 一键启用或手动前往「通知使用权」授权。
- **历史记录**：内置「历史」标签页，支持按全部 / 行程 / 通知 / 拦截筛选查看历史行程、通知及拦截记录，并支持一键清空（验证码在历史记录中自动脱敏）。
- **Root 与 Shell 控制**：支持一键通过 Root 授予通知、敏感通知、通知监听与电池白名单权限，并提供 `am broadcast` 命令接口。

## 环境要求

- Android 15/16+（`minSdk = 35`，`targetSdk = 36`，推荐 Android 16+ 以启用原生 Live Updates 及手表状态胶囊桥接）
- Wear OS 7+（如需在手表表盘底部显示状态胶囊）

## 构建

```bash
./gradlew assembleRelease
```

## 更新记录

### v1.2.0
- 界面全面对齐 Material 3 Expressive（MD3e）规范：采用 `surfaceContainer` 层次画布、分组圆角卡片（24dp/6dp）、圆形图标徽章与分段筛选器。
- 新增「关于 CapsuleLite」页面（顶栏信息图标及控制页底部均可进入），展示版本、包名、隐私说明与 GitHub 仓库/Releases 快捷入口。
- 历史记录支持单条删除，且所有删除、隐藏与清空操作均加入二次确认弹窗。

### v1.1.1
- 规范包名为 `io.github.bqj6666.capsulelite`（Shell 控制广播 Action 同步更新为 `io.github.bqj6666.capsulelite.CONTROL`）。

### v1.1.0
- 包名调整为 `io.github.bqj6666.capsulelite`（首次升级请卸载旧版 `com.spark.capsulelite` 后再安装并重新授权）。
- 新增「拦截已识别短信原通知」开关与 `SmsNotifListenerService`，支持 Root 一键启用或手动授予通知使用权。
- 新增「历史」标签页，持久化记录行程历史、通知历史与拦截记录（验证码自动脱敏）。

### v1.0.2
- 更换为符合 Android 官方规范的 Adaptive Icon（含 `<monochrome>` 单色层，支持 Material You 动态主题变色）。
- 优化单件长取件码在 Wear OS 胶囊中的显示，超过 6 位时自动回退为 `1件待取`。
- 开启 R8 代码与资源裁剪，APK 体积缩减至约 1.9 MB。
