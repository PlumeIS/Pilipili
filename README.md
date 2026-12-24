# Pilipili

Pilipili 是哔哩哔哩国际版的 LSPosed 模块，用于修复弹幕设置、屏蔽直播电池充值入口和过滤评论。

**仅适配国际版 3.20.4（8230800）**，包名为 `com.bilibili.app.in`。其他版本会自动跳过所有功能。

<p align="center">
  <img src="docs/screenshots/home.webp" width="32%" alt="Pilipili 首页，显示框架连接状态和客户端版本">
  <img src="docs/screenshots/fixes.webp" width="32%" alt="修复模块，配置人像防遮挡、弹幕设置和直播充值屏蔽">
  <img src="docs/screenshots/comments.webp" width="32%" alt="评论区模块，配置关键词与 @ 提及过滤">
</p>

## 功能

- **人像防遮挡**：让短视频开关与播放器设置保持同步，也可强制关闭防遮挡。
- **弹幕设置**：在兼容面板中调节防遮挡、透明度和字号。
- **直播充值**：拦截已适配的电池充值弹窗和兑换页面。
- **评论过滤**：按关键词隐藏评论，可忽略英文大小写。支持屏蔽所有含真实 @ 提及的评论，或仅屏蔽去掉提及后没有有效内容的评论。

## 启用

1. 安装 Pilipili APK，在 LSPosed 中启用模块，作用域勾选 **哔哩哔哩国际版**。
2. 打开 Pilipili，确认首页显示「框架已连接」并核对客户端版本。未连接时只能预览设置。
3. 打开所需模块的总开关和对应功能，默认均关闭。关键词每行一条，编辑后点击「保存关键词」。
4. 强行停止并重新打开哔哩哔哩国际版。之后修改关键词只需刷新评论，修改防遮挡策略后请退出视频再播放。

若功能未生效，请在 LSPosed 日志中搜索 `Pilipili`，参照[真机验收清单](docs/TESTING.md)排查。

## 构建

使用 JDK 21、Android SDK Platform 37 和 Build Tools 36.0.0。配置好 Android SDK 后，在项目根目录运行以下命令（Windows 使用 `gradlew.bat`）。

```sh
./gradlew :app:assembleDebug :filter-engine:test
```

调试包输出至 `app/build/outputs/apk/debug/app-debug.apk`。

[适配记录](docs/ADAPTATION.md) · [构建验证](docs/BUILD-VERIFICATION.md) · [MIT 许可证](LICENSE)
