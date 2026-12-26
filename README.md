# CapsuleLite

面向 Android 16+ 与 Wear OS 7 的轻量级原生 Live Updates（实时更新）胶囊通知工具，采用官方 Material 3 Expressive (MD3e) 组件构建，无联网权限，纯本地运行。

## 核心功能

- **日程行程胶囊**：读取本地日历中的火车（12306）与航班行程，自动生成带倒计时进度条的 Live Updates 通知，支持一键跳转 12306 或航旅纵横。
- **快递取件码胶囊**：监听本地快递短信，提取驿站与取件码并以实时状态胶囊展示（单件长取件码自动优化手表端显示）。
- **短信验证码胶囊**：识别短信验证码并提供快捷复制操作，不上传任何数据。
- **Root 与 Shell 控制**：支持一键通过 Root 授予通知/敏感通知/电池白名单权限，并提供 `am broadcast` 命令接口用于外部自动化控制。

## 环境要求

- Android 15/16+（`minSdk = 35`，`targetSdk = 36`，推荐 Android 16+ 以启用原生 Live Updates 及手表状态胶囊桥接）
- Wear OS 7+（如需在手表表盘底部显示状态胶囊）

## 构建

```bash
./gradlew assembleRelease
```

## 更新记录

### v1.0.2
- 更换为符合 Android 官方规范的 Adaptive Icon（含 `<monochrome>` 单色层，支持 Material You 动态主题变色）。
- 优化单件长取件码在 Wear OS 胶囊中的显示，超过 6 位时自动回退为 `1件待取`。
