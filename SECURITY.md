# 安全与隐私政策

KaiAssist Local 是面向 iQOO 12 / OriginOS 6 的本地源码发布项目。请在使用或报告问题前阅读以下安全边界。

## 1. 安全与隐私不变量

- **权限最小化**：仅声明 5 项权限（`ACCESS_NETWORK_STATE`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`、`moe.shizuku.manager.permission.API_V23`）。不申请 `INTERNET`、`RECORD_AUDIO` 与 `REQUEST_INSTALL_PACKAGES`。
- **无障碍边界**：仅监听限定包名的窗口内容变化以识别小V面板与校验来源；`canTakeScreenshot="false"`，不启用无障碍截图能力。
- **不主动联网与无遥测**：不含遥测、广告、设备指纹、远程配置、自动下载或代联网 shell。
- **默认关闭高风险入口**：自动点击麦克风、画圈搜索、长按搜索条、双击电源、智慧识屏、通知角标、前台通知、FlClash 联动与错误摘要默认均关闭。
- **错误摘要留存**：启用后仅保存在应用私有 SharedPreferences（时间戳与 `VOICE` / `SEARCH` / `PHOTO` 三类固定状态，最多 128 条、< 1 MiB、满 7 天自动清理），无导出或上传。
- **仅源码发布**：本仓库不发布预编译 APK，也不保存发行签名密钥或口令；请使用 `scripts/verify-apk.ps1 -CompareUnsigned -ExpectedCertSha256` 核验本地自签产物。

## 2. 平台与云端处理边界

- **语音唤醒**：不请求截图或屏幕上下文；但 Google / Gemini 在被唤起后可能独立使用麦克风与联网处理语音。
- **画圈搜索**：启用并触发后，系统可能将当前屏幕截图与上下文发送给 Google 云端；处理敏感信息前请关闭相关入口。
- **单图修图分享**：仅分享用户预览确认的内存快照（不超过 16 MiB），向通过 `AppTrust` 校验的官方 Google 主应用授予单次精确 URI 只读权限（2 分钟到期）；图片与元数据可能由 Google 云端处理，已读取副本无法撤回。
- **FlClash 联动**：仅在唤醒 Google/Gemini 时按签名固定与冷却策略请求启动 `0.9.6` 快捷入口，绝不自动断开 VPN。

## 3. 报告安全或隐私漏洞

**请勿在公开 Issue 中直接披露未修复的安全漏洞细节**（如绕过来源校验、跨应用 URI 越权、无障碍误触导致静默分享等）。

- 如仓库已开启 GitHub **Private vulnerability reporting**（Security → Advisories → Report a vulnerability），请优先通过该私密通道提交。
- 若未开启私密报告通道，请先在公开 Issue 中仅说明“需要联系维护者报告安全问题”（不含复现细节、漏洞利用代码或任何敏感数据），待维护者提供安全沟通方式后再提交详情。

报告或公开反馈时，**严禁附带**：
- 签名密钥（`.keystore` / `.jks` / `.p12` / 口令）、API Token 或证书私钥；
- 设备序列号、账号信息、代理节点/订阅、SSID/BSSID/IP 或原始设备日志（`logcat` / `dumpsys`）；
- 包含个人信息的截图或照片。
