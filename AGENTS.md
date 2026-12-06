# AGENTS.md

面向在本仓库工作的 agent 与新维护者。**先读这一页，再动手。**

---

## 0. 这个仓库是什么

一个 Android App：**用户在相机上按下快门，App 自动把这张照片拉到手机里，再交给修图 App。**

> **不是遥控拍摄。** 不要发 `0xD2C1` / `0xD2C2`，不要"帮用户按快门"。
> 两条路径在协议层是反的：遥控是**主机掌握节奏**，用户拍摄是**相机推、主机跟**。

```
用户按相机快门
      ↓ 相机推 0xC201（对象新增，句柄恒为 0xFFFFC001）
0x1008 问一次对象信息
      ↓
CloseSession → 静置 → OpenSession + 握手 + 0x1001
      ↓
0x1009 把对象流下来（2 KiB 分块）
      ↓
再问一次 0x1008 → 有就重复（RAW 不会自己报事件）
      ↓
写进 Pictures/A6300/（MediaStore）
      ↓
用户点「打开」→ ACTION_VIEW → 修图 App
```

配套阅读：`docs/PROTOCOL.md`（协议事实）、`docs/PITFALLS.md`（会让相机锁死的操作）。

---

## 1. 三条铁律

> 以下任意一条被违反，相机都可能进入"事件还在发、命令全 `-1`"的锁死状态。
> 恢复方式：拔插一次 USB；严重时只能拔电池。

1. **绝不发 `SET_INTERFACE` / `SET_CONFIGURATION`。**
   Android 上 `UsbDeviceConnection.setInterface()` 会让相机的 PTP 端点彻底停工：
   命令还能塞进只有两条深的 FIFO（前两条 ACK），但没人消费，第三条起 NAK，
   `bulk IN` 永远没数据。**控制传输全都正常，所以看起来像硬件坏了。**
   开设备的正确顺序只有：`openDevice` → `claimInterface` → 写命令 → 读回复，中间什么都不加。

2. **每个对象只有一次 `0x1009`，而且空读也算消费。**
   所以**没有"先试探一下"这一说**：一次不成，这个对象就没了。也因此
   RAW+JPEG 必须两个都取走，否则相机永远停在"传输未完成"，之后用户按多少次快门都没反应。

3. **不要在 `0xC201` 到达的瞬间抢读，也不要轮询 `0x1008`。**
   事件只代表"排上队了"，文件还没写完；此刻 `0x1009` 会拿到空容器并把它消费掉。
   对虚拟句柄 `C001` 高频查 `0x1008` 会把连接弄掉。**问一次，问不到就算了。**

---

## 2. 构建与测试循环

不需要 Gradle：

```bash
./app/build.sh                 # aapt2 compile/link -> javac -> d8 -> zipalign -> apksigner
adb install -r app/a6300-probe.apk
adb shell am start -n dev.a6300.usbprobe/.MainActivity
```

依赖 Android SDK：`build-tools/36.0.0`、`platforms/android-36`。
`app/build/debug.keystore` 会在首次构建时自动生成并复用。

**调试时看哪里**：App 界面底部的「日志 ▾」抽屉，以及
`adb logcat -s a6300probe`（tag 固定）。

**收尾纪律**：调试时**不要**对正在推流/传输的 App 用 `am force-stop`，
那是中途 abort，相机会锁死。一律点界面上的 `断开`，或按返回键。

---

## 3. 协议速查（细节见 docs/PROTOCOL.md）

| 东西 | 值 |
|---|---|
| USB ID | `054c:079c`（= 相机处于 PC Remote 模式） |
| 端点 | `0x02` bulk OUT / `0x81` bulk IN / `0x83` interrupt IN（32 B） |
| 接口 | 只有 1 个，class 6 / sub 1 / proto 1（PTP Still Image） |
| 虚句柄 | `0xFFFFC001` = 当前照片，`0xFFFFC002` = 取景帧 |
| 事件 | `0xC201` 对象新增 / `0xC202` 释放 / `0xC203` 属性变化（带属性号） |
| 收尾 | 只有 `CloseSession`；不存在"断开"命令 |

**会话握手**（缺一步相机就把你当半成品客户端）：

```
OpenSession(1)
0x9201 [1,0,0]   SDIOConnect(1)
0x9201 [2,0,0]   SDIOConnect(2)
0x9202 [200]     GetExtDeviceInfo(200)
0x9201 [3,0,0]   SDIOConnect(3)
0x9202 [200]     GetExtDeviceInfo(200)      ← 官方就是发两次
```

**取图**：`0x1009`（整对象，不是分块），数据容器 = 12 B PTP 头 + 对象字节；
读块用 **2 KiB**（1–2 KiB 是安全窗口，16 KiB 会死，1 MiB 第一次就死）。
`0x1008` 的 ObjectInfo 负载从容器 +12 开始：`format@+4`、`size@+8`、`name@+0x34`。

**取景**：没有"开启"命令，是握手 + `0x9209` 轮询的副作用。
先空轮询 9 次 `0x9209`，然后每帧 `0x9209` → `0x1008(C002)` → `0x1009(C002)`，
**每帧都要夹一次 `0x9209`**（不夹第 3 帧就 `0x200F AccessDenied`）。

---

## 4. 代码地图

单文件：`app/src/dev/a6300/usbprobe/MainActivity.java`

| 区域 | 作用 |
|---|---|
| `buildUi()` / `setFullscreen()` | 深色卡片式界面；全屏取景 = 横屏 + 沉浸式 + `FIT_CENTER`（不裁切） |
| `handleAttach()` / `findAndOpen()` | 权限：优先走 `USB_DEVICE_ATTACHED`「打开方式」（系统直接授权），回退到 `requestPermission` + 轮询 |
| `run()` → `supervisor()` | 唯一的调度者：`0xC201` 让取景让位 → 取图 → 按需接回取景 |
| `pullCapture()` / `reopenForTransfer()` | `0x1008` → `CloseSession` → 静置 → 重开会话 → 交接 |
| `downloadObject()` | `0x1009` 流式读，2 KiB 分块，带进度与速度 |
| `saveToGallery()` | MediaStore + `IS_PENDING`，`Pictures/A6300/` |
| `liveViewLoop()` / `runLiveOnce()` | 取景帧循环 |
| `startEventThread()` | 常驻读 `0x83`；相机不让人读事件时会停止产帧 |
| `ptp()` / `readContainer()` | PTP 事务层；注意 `n == 0` 是零长度包，**不是**数据结束 |

---

## 5. 常见故障 → 判断

| 现象 | 判断 |
|---|---|
| 界面卡「准备中」，日志 `out=-1`，但 `evt 0xc203` 一直刷 | 相机锁死。拔插；不行就拔电池。检查是不是 `force-stop` 出来的 |
| `0x1009` 回 `len=12`、0 字节 | 抢读太早，对象已被消费。检查是否在 `0xC201` 瞬间就发了 `0x1009` |
| `0x1009` 回 `0x200f` | 取景状态失效（属性变化/拍摄都会）。别重试，回到等事件 |
| 取景跑几秒就 `viewfinder dropped` | 正常：相机在属性变化时会掐掉取景。supervisor 会自动重连 |
| 传输速度掉到几百 KB/s 或频繁 EIO | 先怀疑线材/端口，见 `docs/PITFALLS.md` §线材 |

---

## 6. 法律护栏（硬性）

- **不要**把索尼的二进制、固件、解密结果、反编译代码、密钥加进本仓库，
  也不要贴进 issue / 评论。
- 本 App 与 Sony 无关联；不要在名字、图标、文案里暗示官方。
- 协议知识以**黑盒观测**（抓包、行为）为依据描述，不要引用反编译产物。
- 修改相机状态的自动功能不要加。
