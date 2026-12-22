# Pilipili

针对用户提供的 **Bilibili 国际版 3.20.4（8230800）** 的 LSPosed 模块。应用包名为 `cn.plumc.fkbilibili`，作用域为 `com.bilibili.app.in`。保留原客户端安装包，通过运行时挂钩实现定制。

当前版本为 **0.2.1**。应用图标沿用首页的原创小电视插画，提供单色主题图标。设置界面使用 Material 3，跟随系统切换浅色和深色主题。首页展示框架状态与客户端版本，右上角的信息按钮可查看启用说明。目标设备为 OnePlus PLZ110 / ColorOS 17.0 / SukiSU 4.2.1 / LSPosed 2.2.1 (7912)。

[应用图标](docs/screenshots/launcher.png) · [浅色首页](docs/screenshots/day.png) · [深色首页](docs/screenshots/night.png) · [横屏布局](docs/screenshots/wide.png) · [修复模块](docs/screenshots/fixes.png) · [评论区模块](docs/screenshots/comments.png)

## 功能与开关

| 模块 | 功能 | 行为 |
| --- | --- | --- |
| 修复 | 人像防遮挡 | “跟随客户端开关”同步旧开关与实际弹幕服务；“强制关闭”拦截实际防遮挡状态 |
| 修复 | 弹幕设置兼容页 | 替换已定位的设置入口，提供防遮挡、透明度、字号控制；支持横屏滚动 |
| 修复 | 屏蔽直播电池充值 | 阻止已定位的充值按钮、充值弹窗及电池兑换网页打开；不修复支付跳转 |
| 评论区 | 关键词 | 每行一个，按字面包含匹配；可忽略大小写。主评论命中移除整卡，子回复命中移除该条及其后代 |
| 评论区 | @ 出现即屏蔽 | 含真实用户提及就隐藏 |
| 评论区 | @ 无有效评论即屏蔽 | 去掉真实提及后只剩空白、标点或不可见控制字符才隐藏；正文、表情、图片视为有效内容 |

两个模块各有总开关，各功能独立控制，**默认全部关闭**。设置保存在 LSPosed 的 `fixes` / `comments` 两个独立配置组中。未连接框架时，设置页仅供预览，显示的是默认值。连接后，开关和单选项会自动保存。编辑关键词后请点“保存关键词”。

“真实提及”要求服务端 `atNameToMid` 元数据包含正数用户 MID，并且正文中能匹配到对应 `@用户名`。单纯输入 `@`、电子邮箱不算。对无分隔符的用户名后缀采用保守匹配，避免把 `@AliceExtra` 误认成 `@Alice`。

全局防遮挡控制位于本模块的“修复模块”设置中；本版不向客户端“软件设置 → 播放设置”注入新行。兼容弹幕页提供三个基础选项，并非完整复刻客户端所有弹幕选项。

## 安装与启用

1. 安装 `app/build/outputs/apk/debug/app-debug.apk`（本地调试签名）。
2. 在 LSPosed 中启用 **Pilipili**，作用域勾选 **哔哩哔哩国际版 / com.bilibili.app.in**。
3. 打开模块应用，确认显示框架连接和正确的客户端版本。
4. 打开需要的模块总开关和功能开关。建议先测试人像防遮挡的“强制关闭”，再验证“跟随客户端开关”。
5. 强行停止并重开 Bilibili。修改关键词后重新加载评论；修改防遮挡策略后退出当前视频再播放。

只有目标包名、版本名和版本号都符合时才安装功能挂钩；其他版本记录日志并跳过。APK 哈希用于核对本次分析样本，运行时未进行全 APK 哈希校验。

关闭总开关或相应功能会恢复客户端原处理流程。兼容页通过客户端服务保存的透明度、字号、防遮挡设置不会自动撤销，可在客户端或兼容页重新调整。关闭 LSPosed 模块后需重启目标进程。

## 工程结构

```text
app                 模块入口、版本门禁、原生设置界面、框架连接
core                配置键、挂钩安装与错误隔离、反射辅助
feature-fixes       防遮挡同步、兼容弹幕面板、直播充值拦截
feature-comments    Moss 同步返回值和异步响应回调适配
filter-engine       纯 Java 匹配规则、不可变评论树转换、单元测试
docs                适配证据、方法签名、真机验收清单
scripts             只读 DEX 检查工具
```

功能模块通过 `core` 共享基础设施，不互相依赖。`filter-engine` 不依赖 Android 或 LSPosed，可独立测试。具体挂钩安装失败会记录日志并继续安装其他挂钩；评论转换失败则交还原始响应，避免破坏客户端评论加载。

## 构建

使用 JDK 21、Android SDK Platform 37（SDK 包名 `platforms;android-37.0`）、Build Tools 36.0.0。工程固定 AGP 9.2.1、Gradle 9.4.1、libxposed API / Service 102.0.0，Java 字节码版本 17。声明 `minSdk=26`、`targetSdk=35`；这不代表已经测试所有 Android 版本。

在 Android Studio 中打开项目并配置 SDK，或创建本地 `local.properties`：

```properties
sdk.dir=D\:/Android/Sdk
```

PowerShell：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Zulu\zulu-21'
.\gradlew.bat :app:assembleDebug :filter-engine:test :app:lintDebug :core:lintDebug :feature-fixes:lintDebug :feature-comments:lintDebug
```

本工作区已在 `.tools` 下准备 SDK 和 Gradle 缓存，可使用：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Zulu\zulu-21'
$env:GRADLE_USER_HOME = "$PWD\.tools\gradle-home"
.\gradlew.bat :app:assembleDebug :filter-engine:test
```

Linux/macOS 使用 `./gradlew`。`local.properties`、SDK、反编译输出、原始安装包、构建产物均列入 `.gitignore`。提交工程不需要提交这些大文件。

## 验证范围和限制

- 本地测试覆盖关键词、两种 @ 模式、正数 MID、媒体内容、置顶评论、楼中楼、原始响应不可变性、分页游标和计数保留。
- 通过通知或链接直达单条评论时，保留根评论作为导航上下文，仅过滤其子回复。主列表中命中的根评论仍隐藏整卡。
- 过滤发生在已定位的 `reply.v1.ReplyMoss` 加载边界。此前已加载的缓存不会立即消失；直播弹幕、网页评论以及其他未经过此接口的数据不在本次覆盖范围内。
- 保留服务器计数，因此显示总数可能大于可见评论数；整页被过滤时是否正常继续翻页，需要真机验收。
- 已在 Android 模拟器检查未连接框架时的设置界面。目标手机上的 LSPosed 配置同步、播放器弹窗和各项挂钩效果仍待验证。

验收步骤见 [docs/TESTING.md](docs/TESTING.md)，样本及挂钩依据见 [docs/ADAPTATION.md](docs/ADAPTATION.md)。日志标签为 `Pilipili`：`installed` 表示挂钩安装完成，`active` 表示对应路径已执行，`disabled/fallback` 表示发生错误或回退；同类日志每个进程只记录一次，不记录评论正文和关键词。

本次构建结果、检查范围和 APK 校验值见 [docs/BUILD-VERIFICATION.md](docs/BUILD-VERIFICATION.md)。

## 官方参考

- [libxposed API](https://github.com/libxposed/api) 和 [官方示例](https://github.com/libxposed/example)：模块入口及 `META-INF/xposed` 描述文件。
- [libxposed Service](https://github.com/libxposed/service)：模块应用与框架连接、跨进程配置。
- [Android Gradle Plugin 9.2](https://developer.android.com/build/releases/agp-9-2-0-release-notes)：构建环境要求。
