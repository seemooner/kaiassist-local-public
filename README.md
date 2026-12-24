# KaiAssist Local

面向 iQOO 12 / OriginOS 6 的 Android 本地助手桥接项目。当前已打标签发布版为 **v1.0.1**（`versionCode 101`）；`main` 分支已合入 `v1.1` 界面与架构开发中更新（仅离线验证、待真机回归，清单暂保持 `1.0.1` / `versionCode 101`）。仅提供源码与离线检查脚本，需由用户在本地使用自己的密钥构建并签名。

> **公开版说明与免责声明**：本项目仅在国行 iQOO 12（OriginOS 6 / Android 16，免 Root）实测验证；部分功能依赖 Android 非公开语音接口与 FlClash `0.9.6` 版本锁，系统或第三方应用更新后可能失效；本仓库仅提供源码，需用户自行在本地构建并签名；本项目与 vivo、Google、OpenAI、FlClash、Shizuku 无任何官方关联，请自行评估并遵守相关应用条款与适用法规。

## 适用设备与当前状态

- **已验证环境**：国行 iQOO 12（`V2307A`）/ OriginOS 6 / Android 16，免 Root；包名 `io.github.seemooner.kaiassistlocal`。
- **仓库角色**：本仓库（`seemooner/kaiassist-local-public`）为公开源码主线；不含预编译 APK 或发行签名材料。
- **真机验证边界**：各版本的匿名真机实测数、冒烟范围与未测/豁免项见 [匿名真机验收汇总](docs/ACCEPTANCE-SUMMARY.md)（历史轮次结果不合并为新版全量结果）。
- **历史与规划**：各轮变更见 [变更记录](docs/CHANGELOG.md)，后续规划见 [路线图](docs/ROADMAP.md)。

## 本地构建与正式签名

环境要求：Windows PowerShell 5.1 或 PowerShell 7、JDK 21、Android Build Tools `35.0.0`、Android SDK Platform `34`（本机仅装 API 36 时传 `-Platform 36`）。首次构建由 `scripts/deps.ps1` 拉取并校验 `dev.rikka.shizuku`（`13.1.5`）与仅编译期 `androidx.annotation`（`1.3.0`）的固定 SHA-256。

在仓库根目录运行离线检查与构建（仅在已忽略的 `build/` 生成未签名 APK，不会安装或上传）：

```powershell
# 1. 免 SDK 离线回归（JVM 单测、Manifest 37 项变异拒绝、CSV/原生收音夹具与默认路径校验）
./scripts/check.ps1

# 2. 构建未签名 APK（本机仅装 API 36 时追加 -Platform 36）
./scripts/build.ps1 -Sdk $env:ANDROID_HOME

# 3. 校验未签名 APK 结构、权限、对齐与安全条目
./scripts/verify-apk.ps1 -Apk ./build/<构建目录>/unsigned.apk -Sdk $env:ANDROID_HOME -AllowUnsigned

# 4. 可选：回归测试 verify-apk.ps1 自身（26 项合成夹具）
./tests/VerifyApk.ps1 -Sdk $env:ANDROID_HOME -Apk ./build/<构建目录>/unsigned.apk
```

本地正式签名与终检（正式密钥与已签名包仅存本机，勿提交或发给他人）：

```powershell
& "$env:ANDROID_HOME/build-tools/35.0.0/apksigner.bat" sign --ks '<正式keystore路径>' --ks-key-alias '<别名>' --out '<signed.apk>' './build/<构建目录>/unsigned.apk'
./scripts/verify-apk.ps1 -Apk '<signed.apk>' -CompareUnsigned './build/<构建目录>/unsigned.apk' -Sdk $env:ANDROID_HOME -ExpectedCertSha256 '<64位SHA-256>'
```

注：`verify-apk.ps1` 默认拒绝 `CN=Android Debug` 调试证书与 `testOnly` 包。测试签名与正式签名不同，同包名无法直接覆盖升级，切换前需先卸载（可能丢失本机配置）。

## 首次配置步骤

1. **构建并安装**：按上节完成本地签名校验后安装到手机。
2. **设置默认数字助理**：在系统「默认数字助理应用」中选择 **Google**，并在 Google 应用内将助手切换为 **Gemini**。
3. **开启小V桥接并手动授权**：打开 KaiAssist Local → 进入桥接设置开启小V桥接，按系统设置指引手动授予无障碍权限（应用不会代改系统设置）。
4. **先用原生收音验证唤醒**：保持「自动点击麦克风」为默认关闭状态，返回桌面分别长按电源键与语音唤醒，确认小V退场、Gemini 单次弹出并原生收音。
5. **按需开启画圈搜索与修图**：画圈搜索（磁贴、长按搜索条、双击电源、智慧识屏）默认全部关闭；单图修图入口从首页文档选择器或系统相册分享进入，预览确认后再交给官方 Gemini，不自动发送对话。
6. **可选代理与工具**：如需在唤醒 Google/Gemini 时请求启动本机已安装的 FlClash `0.9.6`，可在主页「智能代理联动 · FlClash」核对签名后开启（默认关闭，绝不自动断开 VPN）。Shizuku、通知角标、前台通知均为可选且默认关闭。

## 权限与隐私边界

清单严格限定 5 项权限，**不含** `INTERNET`、`RECORD_AUDIO` 与 `REQUEST_INSTALL_PACKAGES`：

- `ACCESS_NETWORK_STATE`：仅用于 FlClash 联动前读取可见网络快照，不主动发包或探测网络。
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` / `POST_NOTIFICATIONS`：仅用于用户手动启动的可选前台桥接状态通知（含暂停按钮）；停止通知保留桥接，暂停关闭桥接。
- `moe.shizuku.manager.permission.API_V23`：仅用于可选的手动 Shizuku 授权连接，不执行 shell 或改写系统设置。
- **无障碍服务**（`app/res/xml/bridge.xml`）：允许读取限定包的窗口内容以识别小V面板和校验来源，**未开启无障碍截图能力**（`canTakeScreenshot="false"`）。
- **外部云端边界**：语音唤醒不请求截图；画圈搜索可能由系统将屏幕截图与上下文交给 Google 云端；相册修图仅分享内存快照并向通过 `AppTrust` 校验的官方 Google 应用授予单次精确 URI 只读权限（2 分钟到期），图片与元数据可能由 Google 云端处理，已读取副本无法撤回。
- **本地错误摘要**：默认关闭，仅在私有 SharedPreferences 保存时间戳与 `VOICE`/`SEARCH`/`PHOTO` 三类固定状态（最多 128 条、< 1 MiB、满 7 天或异常时间自动清理，无导出或上传）。

## 常见问题

- **Gemini 更新后无法唤起助手悬窗**：若系统 `GsaVoiceInteractionService` 出现 `mService=null` 卡死，在系统「默认数字助理应用」切换一次 `Google → 无 → Google` 即可恢复。
- **清理最近任务卡片后失效 / 后台拉起 FlClash 被拦截**：OriginOS 默认可能强停被划掉卡片的应用或静默拦截后台启动。可按应用内「运行诊断与恢复」核对后台弹出界面、关联启动与自启动指引（由用户自行决定是否调整）。
- **单独校验空白验收模板**：在仓库根目录或任意目录运行：
  ```powershell
  ./scripts/check-device-results.ps1 -Template
  ./scripts/check-native-voice.ps1 -Template
  ```
  完整验收门槛与 `-OptionalMic` 规则见 [发布门禁](docs/RELEASE-CHECKLIST.md) 与 [设备清单](docs/DEVICE-CHECKLIST.md)。
- **遇到问题或反馈兼容性**：请使用 `.github/ISSUE_TEMPLATE/` 下的简体中文表单提交，切勿附带设备序列号、密钥、代理节点、账号信息、个人图片或原始设备日志。安全漏洞请先阅读 [安全与隐私政策](SECURITY.md)。

## 文档索引

- [匿名真机验收汇总](docs/ACCEPTANCE-SUMMARY.md) · [变更记录](docs/CHANGELOG.md) · [路线图](docs/ROADMAP.md)
- [发布门禁](docs/RELEASE-CHECKLIST.md) · [设备清单](docs/DEVICE-CHECKLIST.md) · [协作约定](AGENTS.md) · [安全与隐私政策](SECURITY.md)
- 专题说明：[悬窗审查](docs/OVERLAY-REVIEW.md) · [代理联动](docs/PROXY.md) · [运行诊断与恢复](docs/RECOVERY.md) · [第十八轮说明](docs/ROUND18.md) · [dev.17 使用与验收](docs/ROUND21.md) · [dev.18 修复与验收](docs/ROUND22.md)

## 来源与许可

基于 [KaiAssist 6.9.1](https://github.com/kaiser10669-svg/gemini-origin-os/tree/41c446a7494acbecdf20ec9597701fc52e67fdbe) 的独立衍生项目，沿用 MIT 许可，见 [LICENSE](LICENSE)。`PowerButtonCycleHelper` 及 `OriginTriggers` 分别来自上游同名类和 `OriginOsExecutionEngine` 的语音来源判定，其余模块逐项审查后移植。未引入上游服务端、发布包和预编译库。构建依赖的 Shizuku API（`13.1.5`）MIT 声明随 APK 分发（[Shizuku-LICENSE.txt](app/assets/Shizuku-LICENSE.txt)）。
