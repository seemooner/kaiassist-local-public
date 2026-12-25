# 匿名真机验收汇总

本文件仅汇总按版本严格隔离的匿名验收结果（无设备序列号、个人内容、账号、节点、密钥、截图或原始日志）。仓库中的 [DEVICE-RESULTS.csv](DEVICE-RESULTS.csv)（94 行）与 [NATIVE-VOICE.csv](NATIVE-VOICE.csv)（20 行）始终保持空白 `Unrun` 模板。

> **重要边界**：不同版本的通过数**不得**合并计作新版本的全量结果。以下表格中 `1.0.1`、`1.1.0` 与 `1.2.0` 均不将 `dev.17`、`dev.18` 的全量计数并入对应版本。

## 1. 各版本匿名汇总

| 版本 | 机型与系统 | 前置条件 | 项目 / 分母 | 实测结果 | 未测 / 豁免与边界说明 |
| --- | --- | --- | --- | --- | --- |
| `0.1.0-dev.17` | iQOO 12（V2307A）/ OriginOS 6 / Android 16（免 Root） | 测试签名包；Google 设为默认数字助理且内选 Gemini；自动点击麦克风默认关闭；无个人内容测试页 | `PWR` / 20、`VOI` / 20、`CIR`（居中上移档搜索条）/ 20、`NATIVE-PWR` / 10、`NATIVE-VOI` / 10 | `PWR` 20/20、`VOI` 20/20、`CIR` 20/20、`NATIVE-PWR` 10/10、`NATIVE-VOI` 10/10 | `MIC`（自动点击麦克风）0/20 为可选未测项，保留默认关闭，**不**以原生收音顶替；`R-06` 曾因附件读取阻断失败，已在 `dev.18` 修复复验 |
| `0.1.0-dev.18` | 同上 | 同签名覆盖升级；保持原有电池管理未豁免；合成图与合成通知 | `BG-07 / R-08`（约 55h43m 自然待机）、`R-04`、`R-06`、`R-07`、`R-09`、`R-10`、`R-11`、`R-14`、`DEV17-BUG-01`、`DoublePower` | 均通过：零整机重启且服务绑定无崩溃（期间存在一次无崩溃系统级 `restartTime`）；合成图上传/复制备用/坏图拒绝/选图取消通过；解锁后连续 2 次搜索条重显；通知角标 `0→1→0` 与撤权通过；双击电源默认禁用与 `FLAG_SECURE` 确认通过；分应用零非零流量；DNS/AGPS 只读零改动；卸载清洁且用户确认电源键、导航与磁贴恢复 | **`R-05`（过期 URI 第三方复测）为 `Blocked`（已记录书面豁免，不能写作通过）**；`R-01` 仅通过 `shizuku_server` 未运行态禁用保护，完整 Shizuku 在线授权与撤权未测；智慧识屏（Vtouch）真实触发校准未测 |
| `1.0.0`（`versionCode 100`） | 无独立整轮真机重测（仅离线构建与审计） | 与 `dev.18` 对比无新增权限；离线构建与三域静态安全审计 | 离线全量门禁 + 三域 Carbon 静态安全与隐私审计 | 离线门禁全过；静态审计 `PASS_WITH_P2`（0 P0 / 0 P1） | 无独立整轮真机重测；Java 纵深加固项转入 `v1.0.1` |
| `1.0.1`（`versionCode 101`） | iQOO 12（V2307A）/ OriginOS 6 / Android 16（免 Root） | 本地临时测试签名包；新装初始状态（无障碍未开启）；`verify-apk -CompareUnsigned` 通过 | 自动化基线 + 4 项精简冒烟（冷启动、设置/隐私/角标/系统页、无障碍授权绑定、电源与语音原生唤醒、画圈搜索条、修图入口、权限/默认禁用负例） | 冒烟全部通过：`versionCode=101`、严格 5 项权限、零禁用权限、`DoublePower` 默认禁用（`Error type 3`）、`BridgeSettings` 非导出（`SecurityException`）、冷启动 `220 ms` 无崩溃、`voiceinteraction` 服务健康 | 仅为精简冒烟，**不等同于** `v1.0.1` 上重新执行 `PWR`/`VOI`/`CIR` 各 20 次与 24h 待机全量回归；`MIC`、`R-05`、Shizuku 在线授权撤权与智慧识屏校准状态同上 |
| `1.1.0`（`versionCode 110`） | iQOO 12（V2307A）/ OriginOS 6 / Android 16（免 Root） | 本地临时测试签名包验证（`v1.1` 开发快照 `1e00b13`）；后续 UI 样式收口（`2fb4957`）、日常开关调整（`4bdc5b9`）及升版 `1.1.0 (110)` 经离线全量门禁与 Carbon 审查通过；严格 5 项权限、20 组件 / 8 导出组件 | 自动化安全/组件/`FLAG_SECURE`/常亮/无障碍绑定与级联验证 + 多屏宽（320/360/412 dp、200% 字号、浅/深色、2800×1260 横屏）视觉审片 + 用户手动确认（电源/语音唤醒与小V退场、`CircleDemoActivity` 画圈、`ShareActivity` 预览与剪贴板） | 已测项全部通过且零崩溃：8 个私有 Activity 均抛 `SecurityException`；`DoublePower` 默认禁用；`FLAG_SECURE` 覆盖 6 处敏感页/弹窗且 `CircleDemoActivity` 未加锁；`BlockedAppsActivity` 旋转草稿保留；`BatteryPanel` `onStop` 清除常亮；`BridgeService` `capabilities=1`（2 类事件）且级联与向导自动折叠正常；多屏宽/大字体/深色/横屏零越界重叠；用户确认电源/语音唤醒小V退场、示例页画圈与修图预览/剪贴板正常 | **不等同于**在 `1.1.0` 上重新执行 `PWR`/`VOI`/`CIR` 各 20 次与 24h 待机全量回归，**不得**合并 `dev.17` / `dev.18` / `1.0.1` 计数；`2fb4957` 按钮样式与 `4bdc5b9`「自动关闭小V浮层」提至日常开关为离线与 Carbon 复核通过；`MIC`、`R-05`、Shizuku 在线授权撤权与智慧识屏校准状态同上 |
| `1.2.0`（`versionCode 120`） | iQOO 12（V2307A）/ OriginOS 6 / Android 16（免 Root） | UI 重构候选快照（`d4be859`）以本地正式签名包原位覆盖升级；升版 `1.2.0 (120)` 经离线全量门禁通过；严格 5 项权限、21 组件 / 7 导出组件 | 离线全量门禁（48 组 JVM 单测、39 项 Manifest 变异、26 项 `VerifyApk` 夹具）+ Carbon M1–M3 终审 + 用户 iQOO 12 真机观感核验 | 离线门禁与 Carbon 终审（`APPROVED`，0 阻塞）全过；用户真机确认新版首页、工具页、设置页、独立恢复页及各子页观感通过 | **不等同于**在 `1.2.0` 上重新执行 `PWR`/`VOI`/`CIR` 各 20 次与 24h 待机全量回归，**不得**合并旧版计数；已移除 Gemini 修图及 `ShareActivity`/`PhotoProvider`（原 `R-05`/`R-06` 对应入口已随功能下线）；`MIC`、Shizuku 在线授权撤权与智慧识屏校准状态同上 |

## 2. 仍保持未测 / 豁免 / 待办的项目

- **`MIC`（自动点击麦克风）**：保持默认关闭、未纳入首版必验（`check-device-results.ps1 -OptionalMic` 仅在整组为 `Unrun`/`Blocked` 时允许标为 `Optional`，绝不用原生收音通过数顶替）。
- **`R-05`（跨应用过期 URI 读取复测）**：真机不安装陌生接收方或替换 Google 签名，保留 `Blocked` 并以用户书面豁免记录，不计为通过（`v1.2.0` 已移除修图分享及 `ShareActivity`/`PhotoProvider`，本项仅保留历史记录）。
- **`R-01`（Shizuku 在线授权/撤权）**：已验证 `shizuku_server` 未运行态按钮禁用（fail-closed）；完整在线授权与撤权流程待后续按需单测。
- **智慧识屏（Vtouch）校准**：真实触发校准与联动画圈待手动验证（ADB 受 `com.vivo.vtouch.permission.ANALYSE` 保护，无法代触发）。
- **其他机型 / 系统 / 代理版本**：当前未对非 iQOO 12 机型、OriginOS 大版本更新或 FlClash `0.9.6` 以外版本完成真机兼容验证。

## 3. 离线脚本与构建验证口径

离线模拟夹具（JVM 单元测试、`ManifestChecks.ps1`、`DeviceResults.ps1`、`NativeVoice.ps1`、`VerifyApk.ps1`）仅用于验证代码契约与门禁脚本，**不计作真机验证结果**。发布前核对步骤见 [发布门禁](RELEASE-CHECKLIST.md)。
