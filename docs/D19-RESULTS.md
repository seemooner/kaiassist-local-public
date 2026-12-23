# D19：窗口来源与长按边界

基线：9eb484e9ef5c193901547df342022cb9fff2137a。仅新增本文和 tests/D19WindowTest.java。

## 纯 JVM 结果

以 7 号窗口的笔记应用为按下来源。15 组人工快照共 118 项检查，独立计时与移动检查 14 项，合计 **132 项通过**。失败会抛出带用例名的 AssertionError。

| 触发时快照 | safe | singleSource | safeForPill | sameSource | 合成判定 |
| --- | --- | --- | --- | --- | --- |
| 空、仅小V、仅 Google | 否 | 否 | 否 | 否 | 拒绝 |
| 原窗口原包 | 是 | 是 | 是 | 是 | 允许一次 |
| 原来源上有小V、Google 或 Gemini | 是 | 是 | 否 | 是 | 拒绝 |
| 同包换窗口、同窗口换包 | 是 | 是 | 是 | 否 | 拒绝 |
| 重复窗口 ID（同包或异包）、黑名单单独或与原来源并存 | 否 | 否 | 否 | 否 | 拒绝 |
| 两个不同窗口（同包或异包） | 是 | 否 | 否 | 否 | 拒绝 |

助手不计入普通来源数量，仍会禁止搜索条触发。新来源即使独立合法，也不能接续旧按压。测试假设搜索条可见，将当前快照的 safeForPill 与 sameSource(start) 取交集传给 PillHold.poll。对拒绝场景，分别验证 550 ms 拒绝后恢复不补发，以及另一次按压在 300 ms 已观察到拒绝后恢复也不补发。

PillHold 独立测试：499 ms 太早，500 和 1000 ms 可触发，1001 ms 超时；恰好移动 5 个单位仍有效，越界后移回无效。显式取消后必须重按并重新计时，每次最多触发一次。

## 复跑

在仓库根目录执行（JDK 21，目标 Java 11）：

~~~powershell
javac --release 11 -encoding UTF-8 -sourcepath app/src -d build/d19 tests/D19WindowTest.java
java -ea -cp build/d19 io.github.seemooner.kaiassistlocal.D19WindowTest
~~~

全套检查入口为 pwsh -NoProfile -File ./scripts/check.ps1，按文件名自动发现本测试。另运行 git diff --check 9eb484e 检查提交差异。

## 限制

没有运行 Android 服务或真机。实际 BridgeService.pillSnapshot 先过滤，PillOverlay.fire 计划在按下后 550 ms 采样并在轮询后取消。合成的多次轮询不代表实际回调频率，不能证明能发现两次采样之间短暂切换后恢复的窗口，也不验证系统手势、助手启动或截图。
