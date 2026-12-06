# A6300 Companion（非官方）

把索尼 ILCE-6300 当成"手机外接相机"用：**你在相机上按快门，照片自动出现在手机上**，
再一键交给修图 App（CalibRaw / Lightroom 手机版等）。

> 与 Sony Corporation 无任何关联，未获其授权或背书。
> 本仓库**不包含**索尼的任何二进制、固件、密钥或反编译代码——全部协议知识来自
> 黑盒观测（USB 抓包 + 设备行为），实现是独立的。

## 它做什么

- 监听相机推来的「对象新增」事件（`0xC201`）
- 自动把 JPEG 拉下来；RAW+JPEG 时连 ARW 一起（第二个对象不会自己报事件）
- 写进 `Pictures/A6300/`（MediaStore，不需要存储权限）
- 全屏取景器（横屏、沉浸式、不裁切）
- 「打开」= `ACTION_VIEW`，直接交给修图 App
- 取景与取图自动交班（相机拍摄时会掐掉取景，取完自动接回）

## 要求

| 项 | 值 |
|---|---|
| 相机 | ILCE-6300，`USB Connection = PC Remote` |
| 手机 | Android 5.0+（minSdk 21），支持 USB Host / OTG |
| 线材 | 必须能稳定跑 bulk 传输——**这是最容易踩的坑**，见 `docs/PITFALLS.md` |

## 构建

不需要 Gradle，一条命令：

```bash
./app/build.sh
```

依赖：Android SDK（`build-tools/36.0.0`、`platforms/android-36`、`platform-tools`）。
脚本自己会生成/复用 `app/build/debug.keystore`，产出 `app/a6300-probe.apk`。

## 安装与使用

```bash
adb install -r app/a6300-probe.apk
```

1. 插上相机 → 系统弹「打开方式」→ 选 **A6300**
2. 状态灯变绿（等待拍摄）
3. **在相机上**按快门
4. 照片落进相册；点「打开」交给修图 App

按钮：`取景`（全屏取景）/ `清理`（把挂着的对象吃掉，免拔电池的解卡手段）/
`打开`（交给修图 App）/ `断开`（`CloseSession` 收尾）。

## 实测数据

| | 大小 | 耗时 | 速度 |
|---|---|---|---|
| JPEG | 5,273,143 B | 452 ms | 11.1 MB/s |
| ARW | 24,868,096 B | 2.66 s | 8.9 MB/s |
| 取景 | 1024×680 / 帧 | 12–17 fps | ~60–100 KB/帧 |

测试机：OnePlus 13 / Android 16，相机经扩展坞挂在**两级 Hub** 后面。

## 文档

- `docs/PROTOCOL.md` —— 观测到的协议行为（会话、事件、取图、取景）
- `docs/PITFALLS.md` —— 会让相机锁死的操作清单，动手前必读
- `AGENTS.md` —— 给 AI agent / 新维护者的上手说明

## 许可

MIT，见 `LICENSE`。**无任何担保**：用这个软件可能导致相机需要拔电池才能恢复。
