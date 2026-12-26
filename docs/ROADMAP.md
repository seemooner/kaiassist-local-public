# v1.0 路线与交接

首版一次交付全部保留功能。独立包名 io.github.seemooner.kaiassistlocal。开发快照不作发行版。

1. 基础与隐私：已迁入无网络权限的最小入口、核心判断及构建脚本。每次迁入复核权限、Intent、第三方依赖和许可证。持续排除鉴权、遥测、输入法、Debloat、OTA、自定义唤醒、ONNX 和远程安装器。
2. 桥接：接入小V和电源键识别、Google 进程唤醒、Gemini 浮层、麦克风单次点击、画圈搜索。测试熄屏、锁屏、重启、权限撤回、黑名单和总开关。不得持续重试。
3. 系统：保留双击电源、导航条、智慧识屏、磁贴、快捷方式、ChatGPT、开机与保活、手动授权的 Shizuku、可选助手恢复及配置向导。通知角标、截屏询问、无障碍修复默认关。DNS、AGPS 和系统工具逐项确认并提供恢复，保留本地主题、图标、充电及常亮。
4. 相册：九项修图入口已开发，待真机验证取消、畸形 URI、缺少 Gemini、提示词丢失与复制备用。不得自动发送。
5. 中文界面：主页、助手、智能工具、系统工具、设置。错误摘要本地最多 1 MB、7 天，不采集界面文本。
6. 验收：iQOO 12 OriginOS 6 实测每项 20 次，长按电源成功至少 19 次，语音唤醒、画圈各至少 18 次；自动收音（MIC）默认关闭，如用户确认优先使用 Gemini 原生收音，可将 MIC 保持为可选未启用项（`check-device-results.ps1 -OptionalMic`），不得以原生收音结果顶替 MIC。另测 24 小时待机、分应用流量、签名及卸载恢复。正式密钥仅在本地保存。

7. 首版智能代理联动由主维护者接入，范围限 Gemini 唤醒时请求启动 FlClash。默认关闭，不自动断开。D15（私有开发归档）由个人 Dot 交付，已整合并通过限频及并发离线测试。真机验证需要单独确认。

8. 第十六轮由主 Codex 负责运行诊断、悬窗事件观察、后台配置指引与重连保护。Carbon 已审查关键逻辑。个人 Dot D16（私有开发归档）已交付，142 项契约断言通过。未进行本轮真机测试。

9. 第十七轮由主 Codex 接入联动结果反馈、有限次数的 VPN 状态检查与再次唤醒限频。Carbon 负责复杂逻辑审查。个人 Dot D17（私有开发归档）已整合，414 项断言通过。安装及真机操作需单独确认。

10. 第十八轮由主 Codex 负责语音与画圈互斥、麦克风窗口核验、小V退场及画圈确认流程。Carbon 负责复杂逻辑审查。个人 Dot D18（私有开发归档）已整合 57777cb，148 项断言通过。安装、收音、屏幕分享和其他真机操作需单独确认。

11. 第十九轮 dev.15 由主 Codex 分离普通唤醒与自动点击的来源判断，增大长按搜索条并增加高度选项。按 Carbon 初审意见增加输入法与多窗口回归测试，复审未发现阻断项。个人 Dot D19（私有开发归档）已整合 d854dac，新增 [132 项窗口与长按检查](D19-RESULTS.md)，全部通过。仅离线验证，安装、麦克风、画圈和其他真机操作均需另行确认。

12. 第二十轮 dev.16 由主 Codex 接入 iQOO 12 专用画圈请求和分阶段失败提示。Carbon 两轮审查后补强确认页退出、请求过期及失效清理。个人 Dot D20（私有开发归档）已整合 dede97b。原始 44 项检查通过，按 dev.16 清理逻辑补测后 [47 项检查](D20-RESULTS.md) 通过。dev.16 已在解锁测试页观察到一次正确画圈，用户分批反馈两种入口各 10 次原生收音成功。正式稳定性验收仍未完成。

13. 第二十一轮 dev.17 增加有界的服务配置恢复、重连事件隔离和手动重试。首页直达画圈设置，可申请添加控制中心磁贴并调整搜索条位置。自动点击麦克风默认关闭。Carbon 两轮审查后补强通知、诊断和连接清理。个人 Dot D21（私有开发归档）已整合 f2c05a1，62 项检查通过。见 [使用与验收](ROUND21.md) 和 [D21 回归说明](D21-RESULTS.md)。真机操作仍需单独确认。

14. 第二十二轮 dev.18 修复真机验收发现的 Gemini 附件读取（向通过 AppTrust 的 Google 主应用授予单次精确 URI 只读权限）、搜索条锁屏解锁重显与 FlClash OriginOS 提示；已通过合成图上传/复制备用、两次锁屏解锁重显与单次画圈、基础唤醒抽检、R-09/R-11/R-14 及常规工具检查。第二十三轮将 `PillRecovery` 和 `PhotoAccess` 抽离为纯 Java 策略并补齐 JVM 回归测试与弹窗防刷保护，经 Carbon 审查通过；另经用户确认增加 `check-device-results.ps1 -OptionalMic` 可选规则（默认严格校验不变，仅在 `MIC` 全部为 `Unrun`/`Blocked` 时允许标为 `Optional`，绝不以原生收音顶替）。剩余待办：BG-07 / R-08 24 小时自然待机（进行中）、dev.18 R-06 剩余坏图/取消子项、高权限可选单项（R-01 / R-07 / 智慧识屏 / 双击电源 / Shizuku）及 R-10 卸载恢复。

15. 第二十四轮补齐离线发布门禁与 PowerShell 5.1 兼容性：`scripts/deps.ps1` 显式加载 `System.IO.Compression.FileSystem`；新增 `scripts/check-native-voice.ps1`、`tests/NativeVoice.ps1`（接入 `scripts/check.ps1`）、`scripts/verify-apk.ps1` 与 `docs/RELEASE-CHECKLIST.md`；并按 BG-02/5A 实测更新 `RecoveryPanel` 中 OriginOS 6 清理卡片强停及后台弹出界面指引（不改动任何权限或策略）。

16. 第二十五轮新增 `tests/VerifyApk.ps1`（独立于免 SDK 的 `scripts/check.ps1`），以 16 项合成夹具自动化回归 `scripts/verify-apk.ps1` 的未签名拦截、相对路径对比、条目篡改/缺失/新增、大小写敏感签名豁免、重复项（`-Apk` 与 `-CompareUnsigned`）、危险路径（`..` 与 `\`）及未对齐检测；并同步 `README.md` 与 `docs/RELEASE-CHECKLIST.md`。仅离线验证，不改 Android 代码或权限，BG-07 待机期间未操作设备。

17. 第二十六轮加固 `scripts/verify-apk.ps1`：即使未传 `-CompareUnsigned`，也无条件扫描目标 APK 的 ZIP 条目重复与危险路径（调用 `$zip.get_Entries()` 规避 Windows PowerShell 5.1 属性 getter 吞异常返回 `$null` 的绕过，校验非空条目与 `$matched > 0`），锚定签名豁免正则为 `\A...\z`，并拒绝前导 `/`、`:`、`//`、`.`/`..` 段及控制/非法字符（`[\x00-\x1F\x7F"<>|]`）；`tests/VerifyApk.ps1` 扩展至 24 项合成夹具（含原始字节 `\n`、`\0` 双路径注入与严格非零计数断言）。仅离线验证，不改 Android 代码或权限，BG-07 待机期间未操作设备。

18. 第二十七轮落实全仓安全审计脚本门禁项（`D3-P2-3`/`4`/`5`）：`scripts/verify-apk.ps1` 新增 `--print-certs` 拒绝 `CN=Android Debug`、拒绝 `testOnly` 及可选 `-ExpectedCertSha256` 固定证书指纹（`tests/VerifyApk.ps1` 扩至 26 项夹具）；`scripts/check.ps1` 转义正则点号并扩展禁用 API 拦截；`scripts/check-manifest.ps1` 钉死 7 包 `<queries>`、`<uses-sdk>`、`BridgeProvider` 与 `BridgeMonitor` 属性（`tests/ManifestChecks.ps1` 扩至 33 项变异拒绝）；`scripts/deps.ps1` 改用 `-UseBasicParsing` 与 `.tmp` 校验后原子移动、`scripts/build.ps1` 补 `-Encoding utf8`，并全脚本启用 `Set-StrictMode -Version Latest`。同步 `docs/RELEASE-CHECKLIST.md`，未改动 `app/src/` 或 `app/AndroidManifest.xml`，未操作设备。

19. `v1.0.0`（`versionCode=100`）正式封版准备：仅修改版本号、文档及 `tests/VerifyApk.ps1` PS 5.1 `STORED` 夹具（Android 源码、权限与组件零变更）。已完成 `dev.18` `BG-07 / R-08`（约 55 小时自然待机无服务崩溃、零整机重启）、`R-04`、`R-06`、`R-07`、`DoublePower`、`Shizuku` 未运行态停用保护；`R-10` 已完成 ADB 卸载与系统设置基线核验（电源键、系统导航与控制中心磁贴待用户手动终认）；首版经用户确认采纳 `-OptionalMic` 与 `R-05` 豁免。全仓三域 Carbon 静态安全与隐私终审为 `PASS_WITH_P2`（0 P0 / 0 P1），Java 纵深加固项留待 `v1.0.1` / `v1.1`。正式密钥全程仅存本机，由用户离线签名并用 `scripts/verify-apk.ps1 -CompareUnsigned -ExpectedCertSha256` 终检。

20. 第二十八轮（`v1.0.1` Java 纵深加固，基于 `v1.0.0@65dd020`）：落实 Carbon 静态安全审计 Java P2 与 Note 项（零 Manifest/权限变更）——新增 `UiGuards` 统一 `FLAG_SECURE`/防遮挡点击及 `com.android.settings` 优先收敛（保护 `BridgeSettings`/`PrivacyPanel`/`SystemPanel`/`BadgePanel`/`AccessPanel`/`RecoveryPanel`/`FlClash` 控件与弹窗）；`AccessPanel` 前台点击改用 `startService()` 防 `BridgeMonitor` 早退触发 `ForegroundServiceDidNotStartInTimeException`；`BridgeService` 移除非共享路径 `|| searchEnabled()` 误拦、`sharing` 态拒绝第三方无障碍浮层、非空悬浮窗根包名黑名单核验、`OriginWindowClassifier.classify()` 传入 `blocked.contains(pkg)`；`GoogleWarmup` 改持 `applicationContext`；`ShareActivity` 增加单飞 `AtomicBoolean` 防并发预览 OOM 并规范小写 MIME；`SignerPolicy.googleRotation()` 大小写归一化；`BadgeListener` 增加 `current` 实例守卫；`DoublePower` 宿主窗口补 `FLAG_SECURE`、`AssistantShortcut` 校验组件包名；扩充 `WindowGuardTest` 与 `GoogleRotationTest`。仅离线验证，升级 `1.0.1` 前需真机冒烟。

21. `v1.0.1`（`versionCode=101`）封版发布：基于已合入 `main` 的第二十八轮 Java 纵深加固（`9971981`），仅更新版本号与文档，补充记录 `R-10` 用户已确认原系统交互与磁贴恢复正常；已通过离线 `scripts/check.ps1`、`scripts/build.ps1 -Platform 36`、`scripts/verify-apk.ps1 -AllowUnsigned` 与 `tests/VerifyApk.ps1`（26 项夹具）验证，并在 iQOO 12 使用本地临时测试签名完成真机冒烟（冷启动、`UiGuards` 相关设置/隐私/角标/系统页、无障碍授权绑定、电源与语音原生唤醒、画圈搜索条、修图入口及零崩溃权限与默认禁用负例复核），合入 `main` 并打标注标签 `v1.0.1`。

22. `v1.0.2` 公开维护（已合入公开主线，未打标签，以 `seemooner/kaiassist-local-public` 为后续代码主线，私有仓仅留作历史与私有验收归档）：修复 Windows PowerShell 5.1 与 7 下 `check-device-results.ps1` / `check-native-voice.ps1` 省略 `-Path` 时的默认路径解析并补齐仓内/仓外 `-File` 与空 `-Path` 回归检查；精简重写 `README.md` 并拆分 [变更记录](CHANGELOG.md) 与 [匿名真机验收汇总](ACCEPTANCE-SUMMARY.md)；新增 [安全与隐私政策](../SECURITY.md)、简体中文 Issue 模板与只读 CI（`.github/workflows/ci.yml`）。不修改 `app/` 与模板 CSV，不构建或上传 APK。后续 `v1.1` 按“原型（首页/桥接/画圈三态与浅深色）→ 主流程（共用控件、首次引导、悬窗反馈、独立画圈入口与无隐私示例页）→ 其余页面（修图/诊断/代理/权限/工具与名单隔离）→ 多屏宽/字体/TalkBack 回归”推进。

23. `v1.1` 主流程与其余页面开发完成（`b1d3201` + `5218fc8`）：落地原型审查确认的方案 A 组件隔离（`17 → 20` 个组件、保持 8 个导出组件与 5 项权限、`tests/ManifestChecks.ps1` 扩至 37 项变异拒绝）、52 组 JVM 单测、共用控件与窄屏/大字体适配、独立画圈与无个人内容示例页、修图/诊断/代理/隐私与工具页重构；经两轮 Carbon 静态审查均无阻塞项。当前暂保持 `versionName=1.0.1` / `versionCode=101` 先合入公开主线跑通 CI，待 iQOO 12 真机回归（320/360/412 dp 与 200% 字体、浅/深色、横竖屏、`BlockedAppsActivity` 截屏拦截、`CircleDemoActivity` 实测画圈、`MasterTile`/`BridgeMonitor` 级联同步、`ShareActivity` 剪贴板敏感提示与电源/语音原生唤醒）通过后再升 `1.1.0 (110)` 并打 `v1.1.0` 标签。

24. `v1.1.0`（`versionCode=110`）封版发布：在 iQOO 12（OriginOS 6 / Android 16，免 Root）完成 `v1.1` 开发快照自动化与手动真机回归（零崩溃、严格 5 项权限、8 个私有 Activity 非导出拦截、`FLAG_SECURE` 分布与旋转草稿、`BatteryPanel` 常亮回收、`BridgeService` `capabilities=1` 与级联同步、320dp+200% 大字体 / 360dp 浅深色 / 412dp+130% / 横屏视觉审片，以及用户确认的电源/语音唤醒小V退场、画圈示例页与修图预览/剪贴板），并完成 `AccessPanel` 样式统一、画圈位置高亮、`touchBox` 禁用态对称（`2fb4957`）及将「自动关闭小V浮层」提至「日常开关」（`4bdc5b9`，仍默认关闭）；经离线全量门禁（52 组 JVM 单测、37 项 Manifest 变异、VerifyApk 26 项夹具）与 Carbon 审查通过后升至 `1.1.0 (110)` 并打标注标签 `v1.1.0`（仅源码发布，不发预编译 APK）。

25. `v1.2.0`（`versionCode=120`）封版发布：整合诊断与横屏收口（`68eefc2`）、移除 Gemini 修图与 `ShareActivity`/`PhotoProvider`（`847844a`，导出组件 `8 → 7`）、全局 `NoActionBar` 与独立工具/设置/恢复页（`f322854`，21 组件 / 7 导出 / 14 私有、39 项 Manifest 变异拒绝）及子面板重构与统一 `pageHeader` 返回栏（`d4be859`）；经离线全量门禁（48 组 JVM 单测、39 项 Manifest 变异、VerifyApk 26 项夹具）、Carbon 终审（`APPROVED`，0 阻塞）与用户 iQOO 12 正式签名包真机观感确认通过后升至 `1.2.0 (120)`，合入 `main` 并打标注标签 `v1.2.0`（仅源码发布，不发预编译 APK）。

26. `v1.2.1` CI 与供应链加固封版（`app/` 零改动，APK 版本保持 `1.2.0 / versionCode 120`）：完成 `scripts/bootstrap-sdk.ps1` 三包强制 SHA-1 + SHA-256 与同流验签解压/防覆盖/路径与配额限制/下载重试、`tests/BootstrapSdk.ps1`（冷/暖/重试 + 12 负例）、`tests/BuildNegative.ps1`（正向基线 + 4 项精确负例）、`.github/workflows/ci.yml`（仅缓存 ZIP、`API 34/36` 双矩阵、4 步拆解与全工作流防上传、`NO_COLOR=1`）及 PS 7 ANSI 转义剥离修复；经 Codex 复验、Vertex Carbon 终审（`APPROVED`）及 GitHub Actions PR #1 全量 3 个任务实跑全绿（`51956602111`）后合入 `main` 并打标注标签 `v1.2.1`（仅源码发布，不发预编译 APK）。
