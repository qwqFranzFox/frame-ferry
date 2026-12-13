# Frame Ferry · 帧渡

**在相机上按快门，照片自己渡到手机里。**

一个 Android App，为 **Sony ILCE-6300（A6300）** 做的「相机优先」工作流：你照常在相机上拍摄，
手机通过 USB 自动收走 JPEG / ARW，顺手提供一块取景画面；拍完点一下，就把照片交给修图 App。

> **不是遥控快门。** 它不发遥控命令、不替你按快门、不改相机设置。
> 它只是坐在 USB 另一头，等相机说「有新照片」，然后把照片取走。

> **只为 ILCE-6300 这一代做的。** 其他 A6xxx 代际没有测试过，大概率不支持——
> 各代的 PTP 方言并不一样。与 Sony Corporation 无任何关联，未获授权或背书。

<table align="center">
  <tr>
    <td align="center" valign="top"><img src="docs/images/shutter.png" width="250" alt="拍摄屏空态：在相机上按快门，照片自动传进来"><br><sub>拍摄（空态）</sub></td>
    <td align="center" valign="top"><img src="docs/images/styles.png" width="250" alt="五套界面风格"><br><sub>五套界面风格</sub></td>
  </tr>
</table>

当前版本 **1.2.0**。只针对 ILCE-6300，在 OnePlus 13 / OnePlus Pad（Android 16）上实测过。

---

## 它解决什么

相机的屏幕小，拍完想马上在手机上看一眼、发出去、或者丢进 Lightroom / CalibRaw。
厂商的「遥控拍摄」是另一条路：主机决定什么时候曝光，相机听手机的。这里要的是反过来——

- **相机仍然是相机**：取景、对焦、按快门都在机身上，手机不介入拍摄过程。
- **手机是收件箱**：照片一拍完就自动出现在手机里，不用拔卡、不用 Wi-Fi 配对。
- **RAW 不丢**：RAW+JPEG 两个对象都取走，图库里合成一格，需要时分别打开。

## 功能

- **快门即传输**：相机写入新照片 → 手机自动拉取；JPEG 与 RAW+JPEG 都支持。
- **取景**：手机上看相机的实时画面（1024×680，12–17 fps），可全屏横屏。
- **图库**：按拍摄日期分组，RAW+JPEG 合并为一格，角标 `RAW+J` / `JPEG` / `RAW`；
  点击交给修图 App，长按选择打开 JPEG 还是 RAW。
- **保存开关**：「保存 JPEG / RAW」两个 chip。关掉的格式仍然完整读完再丢弃——
  这是协议要求，不是浪费流量；只是不落盘、不计数。
- **五种界面风格**：A 暗房（默认）/ B 印相 / C 仪器 / D 手绘·亮 / E 手绘·暗。
  标题右侧的 A–E 小方块切换，立即生效，下次启动沿用。
- **平板 / 宽屏**：左侧图标栏 + 两栏拍摄屏，图库 4–6 列；手机保持竖屏。
- **无网络、无存储权限**：没有 `INTERNET`，没有相册读取权限，照片通过 MediaStore 写入
  `Pictures/A6300/`，不申请任何 `uses-permission`。
- **安全收尾**：传输中请求断开时，先传完当前对象再 `CloseSession`，不制造半截文件。

## 要求

| 项 | 值 |
|---|---|
| 相机 | Sony ILCE-6300，菜单里 `USB Connection = PC Remote` |
| 手机 | Android 10+（minSdk 29），支持 USB Host / OTG |
| 线材 | 能稳定跑 bulk 传输的数据线；接触不良会表现为频繁 EIO 或速度骤降 |
| 构建 | Android SDK `build-tools/36.0.0`、`platforms/android-36`、JDK 11+；不需要 Gradle |

> 为什么是 Android 10：保存依赖 MediaStore 的 `IS_PENDING` / `RELATIVE_PATH`，图库依赖
> `loadThumbnail`，都是 Android 10 才有的 API。
> 见 [`docs/adr/0002-min-sdk-29.md`](docs/adr/0002-min-sdk-29.md)。

## 安装

从 [Releases](../../releases) 下载 `frame-ferry-v1.2.0.apk`，在手机上安装。
自己构建的话，产物在 `out/`：

```bash
adb install -r out/frame-ferry-v1.2.0.apk
```

- 包名是 **`dev.frame.ferry`**，显示名在中文设备上是 **「帧渡」**，其他语言是 `Frame Ferry`。
- 如果装过旧的 `dev.a6300.companion`（A6300 Companion），它是一个**独立的应用**，不会被覆盖。
  确认新版本正常后再卸载旧的；卸载前先把要留的照片另存一份。旧包导入的照片仍在
  `Pictures/A6300/`，系统相册可见，但新包的图库看不到它们（Android 10+ 按应用记录媒体归属）。
- 相册路径 `Pictures/A6300/` 与文件名前缀 `A6300-` 是刻意保留的：它们标记照片来自哪台机身，
  不是应用的名字。

## 使用

1. 相机：`MENU → USB Connection → PC Remote`，用 OTG 线接到手机。
2. 手机弹出系统的「打开方式」时选 **帧渡 / Frame Ferry**——这样进入会自动连接并拿到 USB 权限。
   也可以从桌面图标进入，默认停在「未连接」，点右下角的 **「连接」**。
3. 状态变绿后，**在相机上**按快门。照片会自动进入手机相册与 App 图库。
4. 点「在修图 App 中打开」交给修图 App；或到「图库」里慢慢挑。

> **图库一开始是空的。** 这个 App 不会去翻相机卡里已有的照片，只接收连接之后新按下的快门。

> **连不上先看这里**：相机要开机，`USB Connection = PC Remote`。改过 USB 模式后，
> A6300 不会当场重新枚举——把相机**关机再开机**（只拔插线有时不够）。MTP 与海量存储
> 是另外的 USB ID，App 只认 PC Remote。

按钮：`取景`（全屏取景，再点退出）/ `清理`（把相机挂着的对象读掉，免拔电池的解卡手段）/
`连接` ↔ `断开`（同一个按钮；连接中 / 收尾中会禁用并显示状态）。

**收尾纪律**：传输过程中不要 `am force-stop`，也不要直接拔线——那会让相机停在半截传输上。
一律点「断开」或按返回键。真的卡住了，看 [`docs/PITFALLS.md`](docs/PITFALLS.md)。

**日志**：默认隐藏。长按左上角的 Frame Ferry 标记显示抽屉，里面点「隐藏」收起。
也可以 `adb logcat -s frameferry`。

## 它怎么工作

```
相机上按快门
      │  0xC201  对象新增（句柄恒为 0xFFFFC001）
      ▼
0x1008  问一次对象信息（大小 / 格式 / 文件名）
      │
CloseSession → 静置 → OpenSession + 握手 + 0x1001
      │
0x1009  把整个对象读下来（2 KiB 分块，一次机会）
      │
再问一次 0x1008 → 还有就重复（RAW 不会自己报事件）
      │
写进 Pictures/A6300/（MediaStore）
      │
ACTION_VIEW → 修图 App
```

取景没有「开启」命令，是握手 + `0x9209` 轮询的副作用；每帧都要夹一次 `0x9209`，
否则第三帧就 `AccessDenied`。协议细节、踩过的坑和恢复手段都在
[`docs/PROTOCOL.md`](docs/PROTOCOL.md) 与 [`docs/PITFALLS.md`](docs/PITFALLS.md)。

三条不能碰的红线（违反任意一条都可能把相机锁死，需要拔插 USB 甚至拔电池）：

1. 绝不发 `SET_INTERFACE` / `SET_CONFIGURATION`。
2. 每个对象只有一次 `0x1009`，空读也算消费；RAW+JPEG 必须两个都读走。
3. 不在 `0xC201` 到达的瞬间抢读，也不轮询 `0x1008`；问一次，问不到就算了。

## 实测

| 项目 | 大小 | 耗时 | 速度 |
|---|---|---|---|
| JPEG | 5,273,143 B | 452 ms | 11.1 MB/s |
| ARW | 24,868,096 B | 2.66 s | 8.9 MB/s |
| 取景 | 1024×680 / 帧 | 12–17 fps | 约 60–100 KB/帧 |

测试机 OnePlus 13 / Android 16，相机经扩展坞挂在两级 Hub 后面。传输中请求断开时，
24.7 MB 的 ARW 仍完整传完（2,217 ms）再关会话；平板（OnePlus Pad / Android 16）上验证过
两栏布局、图库 6 列、全屏取景与旋转。更细的上机记录在 [`CHANGELOG.md`](CHANGELOG.md)。

## 从源码构建

不需要 Gradle（理由与代价见 [`docs/adr/0001-build-without-gradle.md`](docs/adr/0001-build-without-gradle.md)）：

```bash
./app/build.sh                 # aapt2 → javac → d8 → zipalign → apksigner
./app/build.sh test            # 纯 JVM 测试：无设备、无相机（148 项断言）
./app/build.sh install         # 构建 + adb install -r + 启动
./app/build.sh release         # 发布签名，需要 FRAME_FERRY_* 环境变量
```

产物在 `out/frame-ferry-v<version>.apk`（`out/` 与 `app/build/` 都在 `.gitignore` 里）。
SDK 找不到时用 `ANDROID_SDK_ROOT`、`BUILD_TOOLS`、`COMPILE_SDK` 覆盖。

发布签名（密钥不入库）：

```bash
FRAME_FERRY_KEYSTORE=/path/rel.jks \
FRAME_FERRY_KEYSTORE_PASS=... FRAME_FERRY_KEY_ALIAS=... FRAME_FERRY_KEY_PASS=... \
./app/build.sh release
```

版本只有一个来源：`app/version.properties`。`build.sh` 把它写进 manifest 并生成
`BuildConfig.java`。图标与品牌标记由 `python3 app/brand/make_icons.py` 生成（需要 Pillow），
生成物入库，不要手改 PNG。

## 项目结构

```
app/src/dev/frame/ferry/
  MainActivity.java   壳：USB 权限、两屏 / 宽屏骨架、全屏、生命周期
  core/               相机链路：控制器 / 传输 / 会话 / 事件 / 取景 / 纯编解码
  data/               MediaStore 与图库：保存、查询、缩略图、RAW+J 配对、按日分组
  ui/                 五套皮肤的设计 token、两个屏、图库三种形状
app/test/             纯 JVM 测试
docs/                 协议、坑、ADR、法律评估
```

规则：`core` 不引用 `ui`；纯逻辑（编解码、命名、日期分组）不引用 Android，必须能在 JVM 上测。
更多约定见 [`AGENTS.md`](AGENTS.md) 与 [`CONTEXT.md`](CONTEXT.md)。

## 已知限制

- **只支持 ILCE-6300。** 其他 A6xxx 没有测试过；不同代际的 PTP 方言、对象句柄和握手细节
  可能不同，不要假设能用。
- **相机可能被锁死。** 软件不会损坏硬件，但错误的操作会让 PTP 会话卡住，表现为命令全 `-1`、
  事件还在刷；恢复方式是拔插 USB，严重时拔电池。已知触发条件都写在
  [`docs/PITFALLS.md`](docs/PITFALLS.md)。
- **手机端只有中文界面。** 界面与关于页都是中文；英文只到应用名和这份 README。
- **不做遥控。** 没有快门、光圈、对焦控制；这是设计边界，不是未完成功能。
- **不导入已有照片。** 只接连接之后的新快门；卡里已有的照片不会出现在图库，也不会被改动。
- **没有桌面版。** 这是 Android 应用；电脑上请用 Sony 官方的 Imaging Edge Desktop。
- **图库只显示本应用导入的照片。** 它按 `Pictures/A6300/` + MediaStore 查询，不扫描整机相册。

## 隐私

- 没有 `INTERNET` 权限，也不申请存储、位置、相机权限；没有统计、广告、账号或云同步。
- 所有照片只写进本机 `Pictures/A6300/`，由系统 MediaStore 管理。
- 唯一的系统交互是 USB Host：枚举相机、申请 USB 权限、读写 PTP 端点。

## 法律与商标

这是一个独立的互操作实现：协议知识来自对 USB 流量的黑盒观测与设备行为，仓库里没有 Sony 的
二进制、固件、密钥或反编译代码。仓库不包含任何受版权保护的索尼素材。

Sony、Alpha、ILCE-6300 是 Sony Corporation 或其关联公司的商标或注册商标。本项目与 Sony
无关联，未获授权或背书；名称、图标与文案都不暗示官方关系。机型名只作为兼容性或来源说明出现
（副标题、关于页、相册路径、文件名），用于说明「照片来自哪台相机」。

发布前的风险评估（美国 / 欧盟 / 中国 / 日本、GitHub 规则、Sony 的 DMCA 记录）在
[`docs/research/github-publication-legal-risk.md`](docs/research/github-publication-legal-risk.md)。

## 文档

- [`docs/PROTOCOL.md`](docs/PROTOCOL.md) —— 观测到的协议行为：会话、事件、取图、取景
- [`docs/PITFALLS.md`](docs/PITFALLS.md) —— 会让相机锁死的操作清单，动手前必读
- [`docs/adr/`](docs/adr/) —— 已定决策（无 Gradle、minSdk、包名、关闭时机、宽屏、保存开关、皮肤、品牌）
- [`AGENTS.md`](AGENTS.md) —— 给 AI agent / 新维护者的上手说明与铁律
- [`CONTEXT.md`](CONTEXT.md) —— 领域词汇与模块边界
- [`CHANGELOG.md`](CHANGELOG.md) —— 版本变更与上机记录

问题与建议走 GitHub Issues。请附上相机型号、手机的 Android 版本，以及
`adb logcat -s frameferry` 里相关的几行（尤其是 `usb devices:` 和 `0x1009` 的返回码）。

## English

Frame Ferry is an Android companion for the **Sony ILCE-6300**. You shoot on the camera as usual;
the app listens on USB (PTP / PC Remote), pulls each new JPEG or RAW+JPEG as soon as the camera
writes it, keeps a date-grouped gallery, and hands files to your editor via `ACTION_VIEW`.
It also shows the camera's live view. It is **not** a remote shutter: it never sends remote-control
commands and never releases the shutter.

Only the ILCE-6300 has been tested (other A6xxx generations are likely incompatible). The UI is
Chinese only. No network or storage permissions; photos go to `Pictures/A6300/` through MediaStore.
MIT licensed, no warranty — misuse can wedge the camera's PTP session until you replug USB or pull
the battery.

## 许可

MIT，见 [`LICENSE`](LICENSE)。**无任何担保**：用这个软件可能导致相机需要拔插 USB 或拔电池才能恢复。
代码以 MIT 许可；Sony、Alpha、ILCE-6300 是 Sony Corporation 的商标或注册商标，本许可不授予商标使用权。
