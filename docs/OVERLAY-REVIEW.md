# Gemini 原生悬窗 · 第十五轮审查与验收计划

## 结论与证据

基线 0838057，设备为 iQOO 12 国行 V2307A，OriginOS 6、Android 16（API 36）。验证包 0.1.0-dev.9，Google 17.82.15.ve.arm64。使用本地验收签名。

1. 旧版已能识别小V和关闭遮挡，但默认数字助理非 Google 时仅启动 Gemini 主应用。默认服务改为 Google 后，进程诊断确认对 showSessionFromSession 的非 SDK 反射访问被 Android 拒绝。随后备用语音 Intent 进入 Google 页面。
2. Carbon 首轮提出区分入口、核对令牌、尝试免提入口和调整退场时序。对照 Android 16 源码，空令牌会走统计处理后继续请求；不能推断系统一定拒绝空令牌。独立实测 VOICE_COMMAND 进入 HandsFreeActivity，未见目标浮窗。此前等待小V关闭再启动曾导致跳转丢失，保留先请求助手、再处理原面板的顺序。
3. 新版独立按钮测试观察到 Google 的 robin.ui.floaty.activity.FloatyActivity 获得焦点。桥接复测观察到小V面板出现、浮窗创建、原面板退出、浮窗获得焦点，收起后回到原设置页。用户确认成功。两个硬件入口共用窗口信号，未逐次标注来源，不将本次计入正式 20 次统计。
4. 按用户选择保留 Google 默认助理和语音服务。原助手可通过系统设置恢复。未启用自动收音、通知访问、Shizuku 或截图；未更改系统既有上下文权限。Google 自身的收音、联网和数据处理不受本应用直接控制。

## 实现与边界

- VoiceOverlay36 只对 V2307A 和 API 36 的语音请求使用固定系统接口。沿用应用 UID、Google 包签名及当前服务校验。没有通用命令入口、权限提升或修改系统安全策略。锁屏、熄屏、服务不匹配或接口错误时停止。
- 请求只有手势来源标志，未附加屏幕上下文和截图请求。画圈搜索保持独立，不能以语音悬窗成功推断画圈也能用。shell 的 showSessionForActiveService 路径会附加上下文和截图标志，未采用。
- 使用 Android 内部接口与固定的 AIDL 顺序，兼容性只在上述组合做过初测。系统更新可能改变方法布局或限制服务访问，升级后先从助手设置单测，再测试桥接。同步 Binder 调用可能暂时阻塞主线程，需观测长尾延迟。返回 ACCEPTED 仅表明系统接收请求。
- 独立测试按钮仅在支持的机型显示，用户手动触发，不会自动点击麦克风。自动关闭小V和单次返回仍由独立开关控制。系统返回无法原子绑定到指定窗口，焦点突变仍有误退风险。

## 后续阶段及预计时长

| 阶段 | 预计用时 | 放行条件 |
|---|---|---|
| 故障复现、源码审查、开发包验证 | 本轮已完成 | 独立入口和桥接均观察到原生悬窗 |
| 电源与语音分组回归 | 30–45 分钟 | 依 DEVICE-CHECKLIST 各做 20 次。长按至少 19 次，语音至少 18 次。核对原页面保留、无双重启动、无小V残留 |
| 边界和隐私回归 | 30–60 分钟 | 锁屏、切换应用、输入法、关闭开关、撤权时不误触。误退或意外分享立即停止 |
| 收音和画圈单独验收 | 45–90 分钟起 | 另获授权后各测 20 次，至少 18 次。遇到非 SDK 限制另排修复，不沿用语音成功结论 |
| 稳定性与发布前复核 | 至少 24 小时 | 待机、分应用流量、签名、恢复检查完成，结果按版本分开记录 |

以上是测试时间估算，不含用户等待与新增修复。安装、系统变更、敏感授权和真机验收需按用户决定分别确认。

## 对照材料

- [Android 16 AIDL](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/core/java/com/android/internal/app/IVoiceInteractionManagerService.aidl)
- [Android 16 服务端](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/services/voiceinteraction/java/com/android/server/voiceinteraction/VoiceInteractionManagerService.java)
- [Android 16 shell 命令](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/services/voiceinteraction/java/com/android/server/voiceinteraction/VoiceInteractionManagerServiceShellCommand.java)
- 上游 VoiceAssistInvoker.java 的 invokeGeminiOverlay 及 TriggerActivity.java。未引入上游的隐藏 API 解限依赖、截图标志或自动重试。

## Carbon 二次复审处置

复核了 AppTrust 的 SHA-256 固定证书及 Google 单签名轮换链。服务端声明 attributionTag 可为空，不伪造第三方标签。保留锁屏、切换默认助手与请求发出瞬间的竞态为待测风险。接口描述符无法保证厂商未调整 AIDL 方法顺序，存在误调风险。正式发布前应按固件版本验证兼容性并在未知版本禁用该路径；当前测试版仅校验机型和 API 级别，不采集设备指纹。尚未通过系统级审计独立核验接收方对屏幕数据的处理。
