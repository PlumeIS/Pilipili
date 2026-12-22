# 3.20.4 适配记录

## 样本身份

| 项目 | 值 |
| --- | --- |
| 原始文件 | `哔哩哔哩_3.20.4.apks` |
| 包名 | `com.bilibili.app.in` |
| versionName / versionCode | `3.20.4` / `8230800` |
| APKS SHA-256 | `345c1e16c93f9620d15eb5f72a554b75e135fda5163d7b36b22d2370a3bf8d55` |
| base.apk SHA-256 | `64ef1ddd5ed849d045483a6d2ab513404fd909114402563e5f1d9a1d0365fda0` |

APKS 中包含基础 APK、arm64、屏幕密度和语言分包。分析过程只读样本，工作文件位于被忽略的 `.analysis`。JADX 1.5.6 全量反编译存在错误，因此对关键类单独提取，并用原始 DEX 声明复核方法签名；不能直接使用 JADX 从 Kotlin 元数据恢复的可读方法名。

## 人像防遮挡

- 旧短视频 UI：`com.bilibili.video.story.danmaku.j.k(String, boolean)` 写 `DanmakuMask`，`d(String, boolean)` 读旧状态，`g()` 获取真实弹幕服务。
- 旧版播放器 / 新版旧式视图持有者：`com.bilibili.playerbizcommon.features.danmaku.e0.M3` 和 `com.bilibili.playerbizcommonv2.danmaku.setting.viewholder.e.M3` 只写 `DanmakuMask`。
- 实际服务：`tv.danmaku.biliplayerv2.service.interact.biz.d0.Q3(boolean, boolean)` 更新 `AVOID_FIGURE`，持久化键为 `danmaku_people_proof` 并广播配置。
- 状态对象：`dv3.a.e()` 为实际 getter，`F(boolean)` 为 setter。JADX 会将 `e` 显示成可读的 `getDanmakuAvoidFigure`，运行时必须使用 `e`。
- 初始化读取发生在 `d0.K0()`；序列化包括 `GetDanmakuFilter$Response$a.a` 和 `DanmakuFilterChange$Request$a.b`。对已定位调用者取消优化，减少小方法内联绕过挂钩的风险。

实现将旧 UI 接到 `Q3`，并把服务状态同步回旧配置键。强制关闭模式还覆盖状态 getter/setter。`Q3` 本身仍有客户端固定/禁用选项检查；跟随模式需要真机确认客户端配置是否允许改动，强制关闭作为独立选项提供。

## 弹幕设置入口

- 旧三点菜单：`FeatureSwitchFactory$buildDanmukuPlayerSetting$1$1.invoke(View)`，原实现打开 `f2` 功能面板。通过 `FeatureSwitchFactory.t()` 获取播放器容器。
- 两代 `PlayerDanmakuSettingWidget.onClick(View)`：分别从容器或注入的服务字段取得弹幕服务。
- 短视频两代对话框：`story.danmaku.t` 与 `playerbizcommonv2.danmaku.setting.v2.DanmakuSettingsDialog`。仅为捕获到的目标对象替换 `Dialog.show`；转发关闭事件和显示状态，不改变无关 Dialog。
- Theseus 详情页 `MenuService` 的 `Z0` / `a1` 构建三点菜单。在样本中未发现针对弹幕菜单项的专用处理，默认构建路径使用空动作；这与菜单消失却未打开设置的现象相符，属于静态分析结论，仍需真机确认。

`DetailMenuRepair` 按 protobuf `SettingItemType.SETTING_DM`（值 30）限定构建上下文，仅替换该菜单项传给 `VideoSettingAdapter.c/e` 的动作。原有上报、禁用检查、链接处理和关闭菜单逻辑仍由客户端处理。服务与 Activity 来自当前 `MenuService` 的原始字段 `o` / `b`，无需搜索全局 Activity 或按中文按钮文字匹配。

兼容页通过真实服务 `Q3`、`A1`、`K1` 控制防遮挡、透明度和字体缩放；未复刻屏蔽类型、弹幕列表等高级选项。通过客户端服务保存的设置可能沿客户端原逻辑同步到账户。

## 直播充值

- `LiveBaseRoomGiftPanel.EA()`：明确的充值按钮入口，发送充值事件。
- `LiveGiftBalanceWidget.j0()`：新版礼物面板余额区域的充值入口。
- 两代 `LiveRechargeDialog`，方法 `Hx` / `Mx`。其中 `Hx` 从父类继承，因此挂钩回调必须额外检查 `dialogType.isInstance(receiver)`，否则会影响同父类的其他弹窗。
- 已定位网页路由仅匹配 `live.bilibili.com/p/html/live-app-store/index.html` 且 fragment 以 `/bpToGold` 开头。

采用用户允许的“屏蔽金额选择界面”方向。未替换支付 SDK、伪造支付结果、绕过计费或发起任何交易。未覆盖的充值入口仍可能打开原页面，见真机验收清单。

## 评论

`com.bapis.bilibili.main.community.reply.v1.ReplyMoss` 的 `mainList`、`detailList`、`dialogList`、`replyInfo` 使用 `MossResponseHandler`；同时覆盖对应 `execute...` 同步方法。异步适配保留原 handler 的其他回调和原始异常传播，不更改请求。

响应通过 protobuf `toBuilder` 复制，主列表和置顶列表逐项过滤，`ReplyInfo.replies` 递归处理。过滤基于 `Content.message`、`atNameToMid`、`pictures`；保留分页游标、统计和其他未知字段。递归深度超过 32 时保留剩余数据，防止异常嵌套造成栈溢出。

纯 Java 测试使用仅包含必要访问器的不可变测试消息。它们验证转换算法；真实 protobuf 方法是否存在由 DEX 核对补充，实际客户端渲染和回调执行仍需真机验证。

## 复核方法

将样本中的 `base.apk` 解压到 `.analysis/base.apk` 后运行：

```powershell
python scripts/inspect_dex.py .analysis/base.apk --verify docs/target-signatures.txt
python scripts/inspect_dex.py .analysis/base.apk --class dv3.a
python scripts/inspect_dex.py .analysis/base.apk --strings DanmakuMask
```

`--verify` 按 DEX 方法声明精确匹配；继承方法应以其声明接口/父类为准，例如容器 `h` 实现接口 `e`。签名清单覆盖关键挂钩及访问器，不代表全部字段和运行时行为已经验证。

`--strings` / `--calls` 是用于定位候选的轻量代码单元扫描，未完整解码每条指令，可能产生误命中；必须结合反编译或反汇编复核，不作为自动签名验证依据。

修改目标版本时，需要重新分析并维护适配点和测试，再更新版本门禁；不要仅修改版本号放行未知版本。
