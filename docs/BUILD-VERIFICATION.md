# Pilipili 构建验证

## 0.2.1 小电视图标

调试构建及 APK v2 签名验证通过。应用模块 Lint 检查有 0 个错误、3 个与图标无关的警告。在 Android 17（API 37）模拟器的[应用列表](screenshots/launcher.png)中确认圆形图标完整显示小电视。尚未在 ColorOS 真机上验证主题图标。

调试包 `app/build/outputs/apk/debug/app-debug.apk` 的 SHA-256 为 `1ccca9bcbc9549e2fce7995b1b64e76f3c20019048bd9e2acdf3ded8b1c4e1f7`。

## 0.2.0 Material 3 界面

已完成调试构建、APK v2 签名验证、应用与修复模块的 Lint 检查（0 个错误，9 个警告）。过滤引擎测试任务通过，沿用未变更的 12 项测试结果。

在 Android API 37 模拟器中检查了首页、修复模块和评论区模块的只读预览、返回导航及深色模式。模拟器未安装 LSPosed，尚未验证真实配置的读写和播放器内的弹幕面板。

调试包 `app/build/outputs/apk/debug/app-debug.apk` 的 SHA-256 为 `c3a7c16eb9d4a0ecdd183e8757346e26c007daf2a7eb83642a6e00838b4b4dfc`。

## 0.1.1 更名构建

已通过 Gradle 离线构建和 APK v2 签名验证。Gradle 根项目名和 APK 显示名均为 `Pilipili`，应用 ID 保留为 `cn.plumc.fkbilibili`，versionCode 为 2。

本次生成的 `app/build/outputs/apk/debug/app-debug.apk` 的 SHA-256 为 `29b442e9ec2407254bb33acadce487b86c7d73626a13c70bf14e890b5240476d`。本次仅验证更名及打包，未进行真机测试。

## 0.1.0 历史验证记录

验证日期：2026-10-26。版本：0.1.0。目标样本身份见 [ADAPTATION.md](ADAPTATION.md)。

### 已完成

| 检查 | 结果 |
| --- | --- |
| Gradle Wrapper | 9.4.1 启动成功，发行包 SHA-256 与固定值一致 |
| `:app:assembleDebug` | 成功 |
| `:filter-engine:test` | 10 项通过，0 失败，0 跳过 |
| app / core / feature-fixes / feature-comments Lint | 全部通过；0 错误，合计 8 个警告 |
| 样本关键 DEX 声明 | `target-signatures.txt` 中 48 / 48 匹配 |
| APK 签名 | `apksigner verify --verbose --print-certs` 成功；v2 调试签名 |
| APK 元数据 | `cn.plumc.fkbilibili`，versionCode 1，versionName 0.1.0 |
| LSPosed 入口 | `META-INF/xposed/java_init.list` 指向 `cn.plumc.fkbilibili.ModuleEntry` |
| LSPosed 作用域 | `META-INF/xposed/scope.list` 为 `com.bilibili.app.in` |
| 框架 API 描述 | minApiVersion 101 / targetApiVersion 102；静态作用域；关闭模块代码热重载 |

Lint 警告涉及启动时对 `Application.attach` 的反射访问、targetSdk 版本、Android 备份配置建议和兼容面板中文文本的国际化。未关闭 Lint 错误检查。构建过程中遇到 Maven 连接超时，调整仓库内容范围并缓存依赖后，最终通过 Wrapper 离线构建成功。

### 安装产物

路径：`app/build/outputs/apk/debug/app-debug.apk`

大小：961686 字节。

SHA-256：`d6dc9f65cda09b78c4cb400d185bae690c77900a506b5d26c56d9fd94e454bf6`

签名证书：Android Debug。此产物用于本地安装测试；尚未配置正式发布签名。

### 尚未验证

ADB 检查时未连接设备。没有执行实际安装、LSPosed 注入、播放器视觉测试、菜单点击测试或支付操作。

方法签名匹配证明关键挂钩目标存在，不证明回调一定命中；单元测试证明过滤算法在测试消息上的行为，不替代目标客户端的渲染和分页验收。请按 [TESTING.md](TESTING.md) 完成目标手机上的验证。
