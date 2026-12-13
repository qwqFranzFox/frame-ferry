# ADR-0004：单个 worker 线程持有相机，关闭只发生在安全点

- 状态：已接受（已上机验证）
- 日期：2026-12-06
- 相关：`app/src/dev/a6300/companion/core/CameraController.java`、`docs/PITFALLS.md` §4–5

## 背景

旧实现有五个线程（UI、权限轮询、worker、事件、closer）共享 `conn` 与若干 volatile 标志。
`stopLive()` 与 `onDestroy()` 各自新建线程去发 `CloseSession`，可能在 `0x1009` 传输中途切断 USB。
PITFALLS 明确写着：传输未完成就失败，相机不会再宣告新对象，`CloseSession` 也清不掉，只能断电。

## 决策

- 一个 worker 线程独占 `UsbDeviceConnection`、`PtSession`、`PtTransport`、事件流与取景。
- UI 只投递意图：`requestViewfinder(boolean)`、`requestDrain()`、`stop()`。
- `stop()` 只置标志并唤醒循环；**不在传输中途发命令**。worker 完成当前对象后，
  在 `finally` 里 `CloseSession` → 停事件线程 → 释放接口 → 关闭连接。
- UI 用「正在收尾」表达 1–5 秒的延迟，不假装已经断开。
- 回调统一投递到主线程；屏幕不需要自己同步。

## 后果

- 结构上消除了"界面误发 `CloseSession`"这一类错误。
- 断开有可感知的延迟；这是用体验换相机安全，刻意为之。
- 关闭时机是本次唯一有实质行为变化的协议相关改动，已于 2026-12-06 在 OnePlus 13 / ILCE-6300 上验证：
  传输中点断开时，24,753,408 B 的 ARW 仍完整传完（2,217 ms）并保存后才 `CloseSession`；相机继续可用。
  以后若改 `stop()` / `loop()` 的关闭时机，请重跑这一项。
