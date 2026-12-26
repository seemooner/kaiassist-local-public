# 变更记录

本文档承接从 `README.md` 迁出的历史开发轮次说明。文中早期快照里的“尚未验证”“待真机验证”均指对应开发轮次当时的状态；已核验的真机结论请以 [验收汇总](ACCEPTANCE-SUMMARY.md) 为准。

## v1.2.1（CI 与供应链加固，APK 版本保持 1.2.0 / versionCode 120）

- 锁哈希 Android SDK 引导（`scripts/bootstrap-sdk.ps1`，`397340a`、`ee2a77e`）：为 `build-tools;35.0.0`、`platforms;android-34`、`platforms;android-36` 三份官方 Google 归档强制校验 SHA-1 与 SHA-256（无跳过路径）；在同一只读文件流内先验签再解压至临时目录，彻底消除缓存校验 TOCTOU；检测到已有 SDK 目标目录时直接报错保护，拒绝覆盖或删除；拦截路径穿越、`*?` 通配符、段尾点/空格、Windows 保留设备名及多根目录；增加条目数上限（`25000`）与流式累计字节上限（`512 MiB`）以及最多 3 次带退避下载重试（独立 `.tmp` 文件隔离）。
- 自动化回归与精确负例门禁：`tests/BootstrapSdk.ps1` 覆盖冷/暖/重试安装及 12 项负例（缺/错 SHA-1 与 SHA-256、已有 SDK 保护、损坏 ZIP 缓存、保留设备名、通配符、尾随点、多根目录、双配额上限）；`tests/BuildNegative.ps1` 在隔离副本先跑通未篡改正向基线构建，再对注入 `INTERNET` 权限、启用 `canTakeScreenshot="true"`、破损资源 XML、非法 Java 源码 4 类负例执行精确特征断言。
- 双 API 完整 APK 构建 CI 与 PS 7 兼容（`.github/workflows/ci.yml`，`f0f95a6`、`71f5951`）：保留 `permissions: contents: read` 与 `Offline checks (PS 5.1 & PS 7)`（新增双壳运行 `BootstrapSdk.ps1`）；新增 `apk-build` 矩阵（`windows-latest`、`temurin 21`、API `34` & `36`），仅缓存原始 ZIP 并每次解压至全新独立目录，拆分为 4 个独立验证步骤并输出失败 annotation，严格匹配唯一 `unsigned.apk`，`always()` 清理 `build` 与临时 SDK 并扫描 `.github/workflows/` 全部 `.yml/.yaml` 严禁上传任何 APK 或构建产物；补齐 `NO_COLOR: '1'` 并在 `tests/DeviceResults.ps1`、`tests/NativeVoice.ps1`、`tests/BuildNegative.ps1` 中统一剥离 ANSI 转义序列。
- 本次 `app/` 源码、资源、权限与组件零变更（APK 版本号保持 `1.2.0 / versionCode 120`，无需重签或重装）。经 Codex 复验、Vertex Carbon 终审（`APPROVED`，0 阻塞）及 GitHub Actions PR #1 全量 3 个任务实跑通过（运行编号 `51956602111`）。

## v1.2.0（versionCode 120）

- 诊断与布局收口（`68eefc2`）：新增 `OverlayResultText.needsAssistantReset()` 与重置引导文案，`RecoveryPanel` 顶部增加风险横幅并置顶助手重置入口；新增 `UiTokens.MAX_CONTENT_DP = 640` 横屏居中约束与 `UiWidgets.setSwitchEnabled` 禁用态视觉统一；优化 `BridgeSettings` 与 `CircleSettingsActivity` 窄屏换行、折叠箭头与开关对称禁用；`BadgePanel` 与 `BlockedAppsActivity` 保留 `setSaveEnabled(false)` 防旋转误脏；扩充 `OverlayResultTextTest`（38 项）与 `ThemeContrastTest`（843 项）。
- 移除 Gemini 修图并收敛导出面（`847844a`）：删除 `ShareActivity`、`PhotoProvider`、`PhotoBytes`、`PhotoAccess`、`ShareInputPolicy`、`SharePromptPolicy` 及 4 组修图单测；清理 `HomeActivity`、`UiIcons`、`ErrorHistory`（安全忽略旧版 `PHOTO` 历史记录）与 `PrivacyPanel` 中的修图及 `PHOTO` 分支；导出组件从 8 减至 7，保持 5 项权限与零新增外部依赖。
- 全局 `NoActionBar` 与独立工具/设置/恢复页（`f322854`）：`ThemedActivity` 子类统一切换为无系统标题栏；`UiIcons` 新增 10 枚 Canvas 线性图标；`UiWidgets` 新增 `pageHeader`、`iconBadge`、`kvRow`、`metricTile`、`statusPillRow`、`segmentedControl` 并升级 `actionRow`；新增三个非导出 Activity（`ToolsActivity`、`SettingsActivity` 含 `FLAG_SECURE`、`RecoveryActivity` 含 `FLAG_SECURE`），`FlClash.buildSection` 嵌入设置页（不改 `FlClash.request()`）；`HomeActivity` 精简为「小V 桥接 / 画圈搜索」双核心入口与「工具 / 设置」双枢纽并支持主题变更 `recreate()`；清单共 21 组件（7 导出 / 14 私有），`tests/ManifestChecks.ps1` 扩至 39 项变异拒绝。
- 子面板审美重构与统一返回栏（`d4be859`）：`BatteryReading` 补齐快照解析并重构 `BatteryPanel`（大字电量/胶囊/进度条/温压双列卡片）、`SystemPanel`（3 张 `kvRow` 卡片）、`PrivacyPanel`（本地徽章、`statusPillRow` 与结构化错误列表）、`BadgePanel`（`kvRow` 状态与填充圆角输入框）；为 `BridgeSettings`、`CircleSettingsActivity`、`BlockedAppsActivity`（保留 `FLAG_SECURE`）、`CircleDemoActivity`（不加 `FLAG_SECURE`）统一接入 `pageHeader`；同步 `README.md`、`SECURITY.md` 与 `docs/RELEASE-CHECKLIST.md`。
- 通过全项离线门禁（48 组 JVM 单测、39 项 Manifest 变异、21 组设备结果与 15 组原生收音夹具、26 项 `VerifyApk` 夹具）、Carbon M1–M3 终审（`APPROVED`，0 阻塞）及用户 iQOO 12 正式签名包真机观感核验（详见 [验收汇总](ACCEPTANCE-SUMMARY.md)）；不合并旧版全量计数。

## v1.1.0（versionCode 110）

- 主流程与方案 A 组件隔离（`b1d3201`）：新增 `CircleSettingsActivity`、`BlockedAppsActivity`（启用 `FLAG_SECURE`）、`CircleDemoActivity`（无个人内容示例页，不加 `FLAG_SECURE`）三个非导出 Activity 且零 `<intent-filter>`；清单组件 `17 → 20`，保持 8 个导出组件、5 项权限与零新增外部依赖；`scripts/check-manifest.ps1` 与 `tests/ManifestChecks.ps1` 扩至 37 项变异拒绝。新增共用 `UiTokens`、`UiIcons`、`UiWidgets`、`SetupStepper`、`OverlayResultText`、`BridgeCascade`、`BridgePrefs`；统一 `MasterTile`、`BridgeMonitor`、`BootPolicy` 级联逻辑（关闭小V桥接仅级联 `on`/`mic`/`vtouch`/`pill`，保留 `circle` 与 `DoublePower`）；重构 `HomeActivity`、`BridgeSettings`（首次五步向导配置后自动折叠）、`ThemedActivity`。
- 其余页面重构（`5218fc8`）：重构 `ShareActivity`（预览优先、手动粘贴与元数据提示、显式剪贴板按钮且 Android 13+ 标记 `EXTRA_IS_SENSITIVE`、预设覆盖二次确认）、结构化 `RecoveryPanel` 与 `FlClash` 诊断弹窗（事实/兼容性/未知项/手动入口分层）、`PrivacyPanel`、`BadgePanel`（停止统计与撤权分离、草稿保存）、`BatteryPanel`（`onStop()` 清除常亮）与只读 `SystemPanel`；新增 `SharePromptPolicy`、`CompatibilityInfo` 纯 Java 逻辑与 `BadgeListener.isConnected()`；JVM 单测扩至 52 个测试类。
- 真机回归与视觉/交互收口（`2fb4957`、`4bdc5b9`）：统一 `AccessPanel` 按钮与状态摘要卡片样式（圆角、禁用态保持完整不透明度与可读对比度），`BridgeSettings` 补齐内存诊断行箭头并将「自动关闭小V浮层」提至「日常开关」（仍默认关闭，防新装漏开）；`CircleSettingsActivity` 增加「居中/靠左/靠右」选中高亮（不重复播报 TalkBack 状态）并对称禁用未满足前置条件的智慧识屏开关。
- 通过全项离线门禁、多轮 Carbon 静态安全审查（`APPROVED`）及 iQOO 12 真机功能/多屏宽深浅色横竖屏视觉验证（详见 [验收汇总](ACCEPTANCE-SUMMARY.md)）；不合并旧版全量计数。

## v1.0.2（公开主线维护提交，未打标签）

- 修复 Windows PowerShell 5.1 与 PowerShell 7 下单独使用 `-File` 运行 `scripts/check-device-results.ps1 -Template` 与 `scripts/check-native-voice.ps1 -Template` 时因参数默认值 `$PSScriptRoot` 为空导致找不到默认 CSV 的问题；显式传 `-Path ''` 仍报错不回退。
- 扩展 `tests/DeviceResults.ps1` 与 `tests/NativeVoice.ps1` 覆盖仓内/仓外 `-File` 默认路径、`-RequirePass` 拒绝空白模板与显式空 `-Path` 负例，并启用 `Set-StrictMode -Version Latest`。
- 重构 `README.md` 为面向首次使用与构建用户的精简首页，历史轮次迁入本文档，新增 [验收汇总](ACCEPTANCE-SUMMARY.md)、[安全与隐私政策](../SECURITY.md)、简体中文 Issue 模板与只读 CI 工作流（`.github/workflows/ci.yml`）。
- 明确以公开仓库 `seemooner/kaiassist-local-public` 为后续代码主线，私有仓库仅留作历史与私有验收归档。

## v1.0.1（versionCode 101）

- 基于 `v1.0.0` 落实三域 Carbon 静态安全审计对应的 Java 纵深加固项（无 Manifest、权限或组件变更）：
  - 新增 `UiGuards` 统一 `FLAG_SECURE`、防遮挡点击及 `com.android.settings` 优先跳转收敛，覆盖 `BridgeSettings`、`PrivacyPanel`、`SystemPanel`、`BadgePanel`、`AccessPanel`、`RecoveryPanel` 与 `FlClash`。
  - `AccessPanel` 前台通知启动改用 `startService()`，避免 `BridgeMonitor` 早退触发异常；`GoogleWarmup` 改持 `applicationContext`。
  - `BridgeService` 与 `WindowGuard` 移除非共享路径 `|| searchEnabled()` 误拦，共享态拒绝第三方无障碍浮层，核验非空悬浮窗根包名黑名单（豁免系统 `"android"`），并向 `OriginWindowClassifier.classify()` 传入黑名单标记。
  - `ShareActivity` 增加 `AtomicBoolean` 单飞锁防并发预览 OOM 并规范小写 MIME；`SignerPolicy.googleRotation()` 统一小写归一化；`BadgeListener` 增加 `current` 实例守卫；`DoublePower` 宿主窗口补 `FLAG_SECURE`；`AssistantShortcut` 校验组件包名。
  - 扩充 `WindowGuardTest` 与 `GoogleRotationTest`。
- 通过全项离线门禁及 iQOO 12 本地临时测试签名真机冒烟（详见 [验收汇总](ACCEPTANCE-SUMMARY.md)）。
- 按方案 A 导出单提交干净源码快照至公开仓库 `seemooner/kaiassist-local-public`（`v1.0.1`），新增公开免责声明并清理私有仓 Issue 链接。

## v1.0.0（versionCode 100）

- 正式首版元数据准备（仅版本号、文档及 `tests/VerifyApk.ps1` `STORED` 夹具修复；Android 源码、权限与组件零变更）。
- 全仓三域 Carbon 静态安全与隐私终审结论为 `PASS_WITH_P2`（0 P0 / 0 P1）。
- 发布门禁与脚本安全加固（第二十四至二十七轮）：
  - `scripts/verify-apk.ps1` 强制校验 ZIP 重复条目与危险路径（使用 `$zip.get_Entries()` 规避 PS 5.1 getter 绕过，锚定签名豁免正则 `\A...\z`，拒绝前导 `/`、`:`、`//`、`.`/`..` 及控制/非法字符），默认拒绝 `CN=Android Debug` 与 `testOnly`，支持可选 `-ExpectedCertSha256` 固定证书指纹；`tests/VerifyApk.ps1` 扩至 26 项合成夹具。
  - `scripts/check-manifest.ps1` 钉死 7 包 `<queries>`、`<uses-sdk>`、`BridgeProvider` 与 `BridgeMonitor` 属性，`tests/ManifestChecks.ps1` 扩至 33 项变异拒绝。
  - `scripts/check.ps1` 转义正则点号并扩展禁用 API 拦截；`scripts/deps.ps1` 改用 `-UseBasicParsing` 与 `.tmp` 校验后原子移动；`scripts/build.ps1` 补 `-Encoding utf8`；全脚本启用 `Set-StrictMode -Version Latest`。

## 早期开发轮次（0.1.0-dev.x）

以下内容保留原开发快照的技术说明与边界；真机验收状态以 [验收汇总](ACCEPTANCE-SUMMARY.md) 为准。

### 第十八至二十三轮（dev.14–dev.18）

- **dev.14（第十八轮）**：语音与画圈请求共用互斥与冷却（语音 3 秒、画圈 2 秒）；自动点击麦克风仅在核验 Google 官方签名悬窗及单一来源后尝试一次；双击电源始终确认，画圈磁贴二次确认可在隐私设置开启；将 Google 主应用加入排除名单会阻止所有画圈入口。详见 [第十八轮说明](ROUND18.md)。
- **dev.15（第十九轮）**：分离普通唤醒与自动点击的来源判断，增大长按搜索条并增加高度选项，补强输入法与多窗口回归测试。见 [D19 结果](D19-RESULTS.md)。
- **dev.16（第二十轮）**：接入 iQOO 12 专用画圈请求和分阶段失败提示，补强确认页退出、请求过期及失效清理。见 [D20 结果](D20-RESULTS.md)。
- **dev.17（第二十一轮）**：增加有界的服务配置恢复、重连事件隔离与手动重试；首页直达画圈设置，可申请添加控制中心磁贴并调整搜索条位置；自动点击麦克风默认关闭。见 [dev.17 使用与验收](ROUND21.md) 和 [D21 结果](D21-RESULTS.md)。
- **dev.18（第二十二至二十三轮）**：修复 Gemini 附件读取（向通过 AppTrust 的 Google 主应用授予单次精确 URI 只读权限）、搜索条锁屏解锁重显及 FlClash OriginOS 提示；抽离 `PillRecovery` 与 `PhotoAccess` 纯 Java 策略并补齐 JVM 测试；经用户确认增加 `check-device-results.ps1 -OptionalMic`（仅在 `MIC` 全组为 `Unrun`/`Blocked` 时标为 `Optional`，绝不以原生收音顶替）。见 [第二十二轮说明](ROUND22.md)。

### 第十六至十七轮（dev.12–dev.13）

- **dev.12（第十六轮 · 运行诊断与恢复）**：首页及桥接页增加「运行诊断与恢复」，检查无障碍连接、Google 助手配置与近期悬窗事件，不主动启动助手/代理或修改系统设置；未选择重启沿用且重启记录不可核实时暂停桥接。详见 [恢复说明](RECOVERY.md)。
- **dev.13（第十七轮 · 智能代理联动）**：首页「设置」展示联动开关与近期结果；普通重复唤醒仍限频 30 秒，若启动后曾观察到 VPN 而新唤醒未再发现 VPN，满足条件时最早可在上次请求 8 秒后提前启动一次，之后恢复 30 秒冷却。详见 [代理联动说明](PROXY.md)。

### 第十至十五轮（含 dev.2–dev.11）

- **dev.10–dev.11（智能代理联动）**：新增可选的 FlClash `0.9.6` 启动请求（默认关闭），新增 `ACCESS_NETWORK_STATE` 读取可见网络状态（无 `INTERNET` 权限），绝不主动断开 VPN；通过小V语音或电源键桥接到 Google 助手/Gemini 应用时才评估联动。详见 [代理联动说明](PROXY.md)。
- **dev.9（原生悬窗）**：国行 iQOO 12（V2307A / Android 16）下，通过 Android 内部语音接口尝试唤起 Google 助手悬窗，不请求截图或屏幕上下文。详见 [悬窗审查](OVERLAY-REVIEW.md)。
- **dev.7（OriginOS 6 小V遮挡处理）**：自动关闭默认关闭，开启后约 260 ms 尝试点击原面板唯一、完整、可交互的 `assistant_root` 背景；另设默认关闭的单次系统返回（约 720 ms 复核窗口 ID、包名、焦点、解锁状态及输入法，超过 1100 ms 放弃）。
- **dev.5（小V面板识别）**：限定小V包名、活动焦点、事件与根节点窗口 ID 一致，并要求面板标识匹配或全屏系统窗口；Google 非默认语音服务时优先打开经签名校验的官方 Gemini 应用；桥接页支持两分钟内存态诊断。
- **dev.2（第十五轮 · 启动兼容性与离线验收准备）**：修复窗口未附着时读取系统栏控制器导致的冷启动崩溃；引入 94 行设备验收清单模板（`docs/DEVICE-RESULTS.csv`）与检查脚本。详见 [设备清单](DEVICE-CHECKLIST.md)。
- **第十四轮（构建检查与图片授权）**：修图仅接受不超过 16 MiB、声明与解码类型一致的图片；预览与分享使用同一内存快照，仅最近一次分享链接有效，两分钟后拒绝新读取。见 [第十四轮记录](ROUND14.md)。
- **第十三轮（隐私、权限与错误摘要）**：新增隐私与权限页；磁贴二次确认默认关闭、双击电源始终确认；错误摘要默认关闭，仅保存在应用私有 SharedPreferences（时间 + `VOICE`/`SEARCH`/`PHOTO` 类别，最多 128 条、< 1 MiB、7 天清理，无导出或上传）。
- **第十二轮（首页和外观）**：首页按助手、智能工具、系统工具、设置分组；支持跟随系统/浅色/深色主题与自适应 K 图标；首页修图使用系统文档选择器，不申请全库相册权限。
- **第十一轮（长按搜索条）**：默认关闭，在导航栏上方提供 80 × 20 dp 触控区，按住约 550 ms 请求系统向 Google 助手提供屏幕上下文与截图；按下与触发前核对单一未被排除窗口。
- **第十轮（通知角标及系统配置）**：最多保存 20 个包名，排除常驻、摘要和秘密通知，不读取标题或正文；仅在内存中统计活动条数并尝试发往 Vivo 桌面；停止统计尝试清零，仍需单独撤销系统授权。私人 DNS 与辅助定位仅只读显示并提供设置入口。

### 第三至九轮（早期核心迁移）

- **第九轮（应用校验与电池工具）**：Google/Gemini 证书指纹取自 [Google Digital Asset Links](https://gemini.google.com/.well-known/assetlinks.json)，ChatGPT 取自 [OpenAI Digital Asset Links](https://openai.com/.well-known/assetlinks.json)；仅 Google 主应用接受包含固定证书的 Android `SigningInfo` 单签名轮换链。充电监控仅在页面可见时显示，常亮仅作用于当前页面。
- **第八轮（Shizuku 授权与前台通知）**：通过 `scripts/deps.ps1` 拉取并校验 `dev.rikka.shizuku` `13.1.5` 与仅编译期 `androidx.annotation` `1.3.0`；Shizuku API MIT 声明随 APK 分发；签名参考 RikkaApps/Shizuku `v13.6.0`；前台通知仅由用户手动启动，停止通知保留桥接，暂停按钮关闭桥接。
- **第七轮（智慧识屏与后台设置）**：智慧识屏默认关闭，需在 30 秒内校准确认窗口类名与版本；新增控制中心小V桥接磁贴；默认检测启动计数变化后关停自动桥接。
- **第六轮（助手切换与双击入口）**：旧式对话框在 150 ms 内限定策略尝试一次节点关闭；自动唤起优先 Google 语音会话不附带截图标志；双击电源入口默认禁用。
- **第五轮（自动桥接黑名单）**：按行配置完整包名（大小写敏感），仅在配置非空且桥接开启时检查默认显示屏可见窗口根节点包名；手动分享和磁贴独立于此规则。
- **第四轮（相册分享与 ChatGPT 模式）**：相册分享仅接受单张明确图片类型的只读 `content://` URI，校验声明/提供方类型及剪贴数据一致性；桥接目标可选官方 ChatGPT 应用（不自动点击麦克风）。
- **第三轮（基础探测与画圈磁贴）**：唤起助手前异步探测 Google 公共 Provider（最多等待 150 ms）；画圈搜索默认关闭，启用后可手动添加控制中心磁贴。
