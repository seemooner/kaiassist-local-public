# v1.0 发布前离线验收门禁

本清单用于首版发布前核对，不替代用户授权的真机验收。正式密钥与签名 APK 仅保存在本机，不得提交到仓库。

## 1. 离线检查与构建

- 确认工作区干净、无未追踪临时文件、无本机绝对路径、设备标识、账号、节点或原始设备日志。
- 在仓库根目录运行：

```powershell
./scripts/check.ps1
./scripts/build.ps1 -Sdk $env:ANDROID_HOME # 本机仅装 API 36 时加 -Platform 36
```

- 通过条件：全部 JVM 测试、Manifest 基线与 33 项变异检查、21 组设备结果合成夹具与 15 组原生收音夹具均通过；构建输出未签名 APK 且权限仅含清单声明项（无 `INTERNET`、`RECORD_AUDIO`、`REQUEST_INSTALL_PACKAGES`）。

## 2. 真机验收汇总门禁

- 各版本使用独立 CSV 副本，不混用旧版结果，不回填仓库空白模板。
- 运行：

```powershell
./scripts/check-device-results.ps1 -Path <实际 results.csv> -RequirePass
# 若用户确认首版仅采用 Gemini 原生收音且 MIC 全组保持 Unrun/Blocked：
./scripts/check-device-results.ps1 -Path <实际 results.csv> -OptionalMic -RequirePass
./scripts/check-native-voice.ps1 -Path <实际 native-voice.csv> -RequirePass
```

- 通过条件：零未解决 P0/P1；`PWR` ≥ 19/20、`VOI` ≥ 18/20、`CIR` ≥ 18/20（未启用 `-OptionalMic` 时 `MIC` 亦须 ≥ 18/20）；`NATIVE-PWR` 与 `NATIVE-VOI` 各 10/10；补充项 `R-01` 至 `R-14` 及 `BG-07` 24 小时待机结果均经用户确认。注意 `-RequirePass` 会拒绝包含任何 `Blocked` 项的 `R` 组；若存在经用户确认无法真机构造的受阻项（如 `R-05` 过期 URI），须不带 `-RequirePass` 查看汇总并由用户单独书面豁免。

## 3. 本地正式签名与 APK 校验

- 使用仅存本机的正式密钥签名（本仓库不提供签名脚本或密钥材料）。
- 校验对齐、权限、版本、签名与构建一致性：

```powershell
./scripts/verify-apk.ps1 -Apk <signed.apk> -Sdk $env:ANDROID_HOME -CompareUnsigned <unsigned.apk> -ExpectedCertSha256 <64位SHA-256>
```

- 默认拒绝 `CN=Android Debug` 调试签名与 `testOnly` 包；`-ExpectedCertSha256` 可选（传入时固定校验唯一签名证书指纹，不可与 `-AllowUnsigned` 联用）。
- 如仅校验未签名构建产物，可加 `-AllowUnsigned`。
- 如需回归测试 `verify-apk.ps1` 的对齐、签名、重复项与危险路径检查，可运行 `./tests/VerifyApk.ps1 -Sdk $env:ANDROID_HOME -Apk <unsigned.apk>`（省略 `-Apk` 时会先构建；本机仅装 API 36 时加 `-Platform 36`）。
- 注：测试签名与正式签名不同，同包名无法直接覆盖升级；卸载恢复验收（`R-10`）须放在最后并由用户单独确认。

## 4. 仓库与协作收尾

- 本仓库仅公开源码与离线门禁脚本；正式密钥与已签名 APK 仅存本机，未经维护者授权不得对外发布预编译 APK。
- 核对堆叠 PR 链条与已整合 Issue 状态，合并与关闭操作需由用户确认。
- 复核 `README.md`、`docs/ROADMAP.md` 与 `LICENSE`（保留上游 MIT 声明与 Shizuku API 许可说明）。
