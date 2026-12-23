# D20：画圈延迟回调与语音互斥

基线 479b4367b6568811bfea92b42f40d82e6a35bef6。只新增 tests/D20DispatchTest.java 和本文。JDK 21 以 Java 11 兼容模式编译，**原始交付 44 项检查通过**，未做真机验收。

整合到 dev.16 时，主 Codex 按 CircleRequest 的 finally 清理逻辑更新模拟回调。补测提前撤权后恢复、时钟回退后恢复、语音占位导致提前退出三种情况。整合版共 47 项检查。

## 离线复跑（仓库根目录，PowerShell）

```powershell
$j = 'app/src/io/github/seemooner/kaiassistlocal'
javac --release 11 -encoding UTF-8 -d build/d20 "$j/AssistantActions.java" "$j/LaunchTicket.java" tests/D20DispatchTest.java
java -ea -cp build/d20 io.github.seemooner.kaiassistlocal.D20DispatchTest
```

测试直接使用生产类 LaunchTicket 与 AssistantActions。夹具以虚拟毫秒模拟 CircleRequest → GoogleSession 的调用顺序，假定其他平台条件满足。350 ms 是模拟调度延迟，不是票据的最小年龄；未执行 Android 主线程、权限查询或系统调用，也不能证明实际回调准时。

| 场景 | 预期与实测一致 |
| --- | --- |
| 签发后 349 / 350 ms | 前者未调度，后者占位一次、模拟调用一次；同票重复回调和重复消费均失败。 |
| 600 / 601 ms、时钟退至签发前 | 600 仍有效；超时或回拨在入口不占位，在末检则作废该票且不调用。 |
| 取消、替换 | 旧票无法占位，迟到的旧票消费不影响新票。 |
| 撤权 | 入口撤权不占位，回调退出时作废本次票据，恢复授权不能重放；末检撤权消费并拒绝，恢复授权不能复用，原占位仍持续 2 秒。 |
| 末检时已占位 | 入口查票、空闲和授权，再预占画圈名额。末检只复核授权并消费票据，不再申请名额，否则会被自己的占位挡住。 |
| 模拟调用失败 | 从画圈占位起 +1999 ms 两路均拒绝，+2000 ms 语音可占位；从语音占位起 +2999 ms 两路均拒绝，+3000 ms 可画圈。回拨不解锁。 |
| 延迟中语音先占位 | 到期画圈不调用，也不延长语音窗口。 |

## 收音归因（未执行）

先单独征得用户同意，再由用户在无敏感内容的界面做同入口对照；不同意即停止。关闭 KaiAssist 自动点击，不手动点麦克风，观察 Google 是否自行进入聆听。若已进入，说明无需这次自动点击也能启动收音。经同意开启后再试，逐次核对本轮“最近一次”状态，避免把旧状态当本轮证据。

- MIC_SENT（对应 MIC_CLICK_SENT）只证明点击请求被界面接受，不证明实际录音，更不能排除 Google 已先行收音。
- MIC_FAILED（MIC_CLICK_REFUSED）或跳过不能算点击成功。仅凭麦克风指示、提示音或 Google 界面无法判断发起方；时序不清就记为无法归因。

只需人工记录开关、先后顺序和状态类别，不采集音频、截图、设备日志或账号信息。测试后恢复原开关。
