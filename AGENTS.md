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

照片同时进入 App 自己的**图库**（按拍摄日期分组，`Pictures/A6300/` 的 MediaStore 视图；
RAW+JPEG 合成一格，角标 `RAW+J` / `JPEG` / `RAW`，见 `docs/adr/0005-gallery-pairs-raw-jpeg.md`）。

当前发布身份：包名 `dev.frame.ferry`，显示名 **Frame Ferry**（中文「帧渡」）；版本唯一来源是 `app/version.properties`。
配套阅读：`docs/PROTOCOL.md`（协议事实）、`docs/PITFALLS.md`（会让相机锁死的操作）、
`CONTEXT.md`（领域词汇）、`docs/adr/`（已定决策，别反复推翻）。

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
   界面上的「保存 JPEG / RAW」开关**不会**改变读取流程：对象照样整个读完（`savePolicy`
   是在 `0x1009` 之后才判断的），只是不交给 `ShotStore`。永远不要为了"省流量"跳过读取。

3. **不要在 `0xC201` 到达的瞬间抢读，也不要轮询 `0x1008`。**
   事件只代表"排上队了"，文件还没写完；此刻 `0x1009` 会拿到空容器并把它消费掉。
   对虚拟句柄 `C001` 高频查 `0x1008` 会把连接弄掉。**问一次，问不到就算了。**

---

## 2. 构建与测试循环

不需要 Gradle（原因见 `docs/adr/0001-build-without-gradle.md`）：

```bash
./app/build.sh                 # aapt2 compile/link -> javac -> d8 -> zipalign -> apksigner
./app/build.sh test            # 纯 JVM 测试：无设备、无相机（当前 148 项断言）
./app/build.sh install         # 构建 + adb install -r + 启动
./app/build.sh release         # 发布签名，需要 FRAME_FERRY_KEYSTORE / *_PASS / *_ALIAS
```

产物：`out/frame-ferry-v<version>.apk`（`out/` 与 `app/build/` 都已 gitignore）。
依赖 Android SDK：`build-tools/36.0.0`、`platforms/android-36`、JDK（`javac --release 11`）。
`app/build/debug.keystore` 会在首次构建时自动生成并复用。

**改版本**：只改 `app/version.properties`。`build.sh` 把它写进 manifest，
并生成 `BuildConfig.java`（`VERSION_NAME` / `VERSION_CODE`），不要再在别处写死版本号。

**加资源**：`res/` 里的资源由 `aapt2 link --java build/gen` 生成 `R.java`；
新代码放在 `app/src/dev/frame/ferry/`，子包是 `core` / `data` / `ui`。
纯逻辑（编码、命名、日期分组）不要引用 Android 类——它们要能被 `app/test` 直接测。

**调试时看哪里**：日志抽屉默认**隐藏**（界面上只留拍摄相关的东西）——
**长按左上角的 Frame Ferry 标识**显示，抽屉里点「隐藏」收起。也可以
`adb logcat -s frameferry`（tag 固定为 `frameferry`；v1.1.0 及更早是 `a6300`）。

**连接语义**：从桌面启动默认停在「未连接」，点「连接」才扫描、申请权限、打开相机；
只有 USB 的 `USB_DEVICE_ATTACHED`（系统「打开方式」）进入时自动连接（2026-12-06 用户实测正常）。
不要在 `onResume` / 后台定时器里偷偷连——用户要能决定相机什么时候被占用。
连接中/收尾中的按钮会禁用并显示「连接中…」/「收尾中…」。

**保存开关**：拍摄屏「保存 JPEG / RAW」两个 chip 是内存内状态（每次启动都勾选，不落
SharedPreferences），关掉的格式在 `CameraController.pull()` 里读完即丢（日志写 `discarded`），
不计数也不进图库；至少保留一种格式，两个都关会被拒绝并提示。

**界面风格**：A 暗房 / B 印相 / C 仪器 / D 手绘·亮 / E 手绘·暗（`ui/Style.java` 五份纯数据）。
拍摄屏与图库标题右侧的 A–E 小方块打开选择器；选中后 `MainActivity.applyStyle()` 换 `Theme`
再 `rebuildUi()`，**不重建 Activity**，所以相机会话/取景/传输不受影响。选择存
`SharedPreferences("ui"/"style")`，默认 A——和保存开关相反，外观偏好要沿用。皮肤可以改颜色、
字体、圆角与图库形状（网格 / contact sheet / 列表），不能改流程；新界面元素一律走 `Theme`
的 token，否则会在某套皮肤下失配。B/D 是浅色皮肤，系统栏图标由 `applyWindowColors()` 统一切换。

**手绘皮肤（D/E）**：`sketch` 皮肤下 `Theme.round()/pill()` 返回 `SketchBox`（纸面填充 + 抖动双笔画
墨线），分隔线用 `SketchRule`，字面用 `casual` 手写族（中文回退系统黑体）。描边在视图内缩约 2 dp，
所以照片要么给容器留内边距（`ShutterScreen.heroInset`），要么把描边画成 foreground
（图库格子与长按弹窗：照片贴边、按圆角裁切，边框压在照片上），否则内容会盖住边框——2026-12-07 的
手绘首版就是这样。新控件不要硬编码颜色/圆角，交给 Theme 才会自动获得手绘外观。

**图库缩略图**：一律是 1:1（`CENTER_CROP`）贴边格子，圆角由格子裁出（`Theme.thumb` 不受皮肤圆角上限
影响）。JPEG 缩略图在 `ShotStore.thumbnail()` 里自己采样解码，**不要**换回 MediaStore 的方形
`loadThumbnail`：部分 OEM（2026-12-07 的 OnePlus / Android 16）会返回带上下黑边的方形图，
一放到纸面皮肤上就露馅。

**品牌标记**：Frame Ferry 的标记（手绘取景框 + 传递箭头）由 `app/brand/make_icons.py` 直接绘制，
不是扫描件。`python3 app/brand/make_icons.py` 生成 `res/drawable-xxxhdpi/ic_launcher_{foreground,monochrome}.png`
与 `res/drawable-nodpi/brand_mark{,_small}.png`；**不要手改这些 PNG**。标题用 26 dp 的
`brand_mark_small`，空态用 `brand_mark`，颜色由皮肤 tint。旧的 `app/brand/handwriting.png`
（手写 α6300）只作设计史料，不再参与出包。见 ADR-0010。

**宽屏（平板）**：`Breakpoints.wide()` = 宽度 ≥ 700 dp 且最小宽 ≥ 600 dp，只在平板上成立
（手机横屏也不会触发，见 ADR-0006）。满足时导航变成左侧图标栏、拍摄屏变两栏、图库 4–6 列。
手机保持竖屏锁定；平板跟随系统方向（`SCREEN_ORIENTATION_USER`），全屏取景仍强制横屏。
改这两块之后务必在平板上跑一遍：旋转、分屏变窄、取景全屏进出。

**收尾纪律**：调试时**不要**对正在推流/传输的 App 用 `am force-stop`，
那是中途 abort，相机会锁死。一律点界面上的 `断开`，或按返回键。
新控制器在收到停止请求时**不会**在传输中途发 `CloseSession`：先完成当前对象，
再关闭会话（界面显示「正在收尾」）。这是刻意的；2026-12-06 实测：传输中点断开时
24.7 MB 的 ARW 仍完整传完（2,217 ms）再关闭。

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

```
app/src/dev/frame/ferry/
  MainActivity.java        壳：USB 权限、两屏 / 宽屏骨架、全屏、生命周期
  core/                    相机链路（不引用任何 ui/ 包）
    CameraController.java  唯一 worker 线程：事件 → 取图 → 取景 → 安全关闭
    PtTransport.java       UsbDeviceConnection 的唯一主人：事务 / getObject / close
    PtSession.java         握手、为重传重开、ObjectInfo、CloseSession
    EventStream.java       0x83 的唯一读者（不要加第二个）
    LiveView.java          0x9209 / 0x1008(C002) / 0x1009(C002) 帧循环
    PtCodec.java           纯字节层：命令、容器、ObjectInfo、JPEG、格式嗅探
    Phase.java             状态模型：CONNECTING / IDLE / VIEWFINDER / … / CLOSING
  data/
    ShotStore.java         MediaStore：保存、查询、缩略图、打开 Intent
    ShotNaming.java        文件名（纯）
    ShotGroups.java        按日分组与日期标题（纯）
    Capture.java           一次快门：RAW+JPEG 配对与 RAW+J/JPEG/RAW 角标（纯）
    SavePolicy.java        保存哪种格式（纯）；由拍摄屏两个开关驱动，内存内、每次启动都勾选
  ui/
    Style.java             五套皮肤的纯数据（调色板/字体/圆角/图库形状/统计标签；纯）
    Theme.java             由 Style 构造的 token：drawable、typeface、dp、对比度约束
    StylePicker.java       A–E 选择器（每行用候选皮肤自己的调色板做色卡）
    ShutterScreen.java     拍摄屏：状态、画面、传输浮层、统计、操作、隐藏的日志抽屉
    GalleryScreen.java     图库屏：网格 / contact sheet / 遥测列表三种形状（按 Style 分派）
    BottomNav.java         底部导航 / 左侧图标栏；图标、衬线、编号或手写四种声音
    BracketOverlay.java    仪器皮肤的取景三分线与角括号
    Sprocket.java          印相皮肤 contact sheet 的齿孔线
    SketchBox.java         手绘皮肤的抖动墨线方框（Theme.round 在 sketch 下返回它）
    SketchRule.java        手绘皮肤的手写分隔线
    Breakpoints.java       宽屏与平板的判定（≥700 dp 宽 + ≥600 dp 最小宽；纯）
    GridView.java          图库列数与格子大小（纯）
    Widgets.java / TrackBar.java
app/brand/                 Frame Ferry 标记生成脚本 + 历史手写扫描（不参与出包）
app/test/                  纯 JVM 测试（`./app/build.sh test`）
```

| 关注点 | 在哪里 |
|---|---|
| 何时可以关闭会话 | `CameraController.stop()` + `loop()`；只有 worker 线程发 `CloseSession` |
| 取图三步 | `CameraController.pull()`：0x1008 → `PtSession.reopenForTransfer()` → `PtTransport.getObject()` |
| 2 KiB 分块 / 不完整不落盘 | `PtTransport.getObject()` 返回 `ObjectResult.complete` |
| MediaStore 细节 / 日期 | `ShotStore` + `ShotGroups`；JPEG 优先用 EXIF 拍摄时间 |
| 换界面 | 只改 `ui/` 与 `MainActivity`；协议层不知道控件的存在 |
| 换界面风格 | `ui/Style.java` 是唯一数据源；`applyStyle()` 换 `Theme` 后 `rebuildUi()`，**不要**重建 Activity |
| 宽屏 / 竖屏切换 | `Breakpoints.wide()` 是唯一判定；`MainActivity.rebuildUi()` 重建视图并回填状态 |
| 全屏取景 | `ShutterScreen.setChromeVisible(false)`：宽屏下同时隐藏右列，画面才真正铺满 |

---

## 5. 常见故障 → 判断

| 现象 | 判断 |
|---|---|
| 界面卡「准备中」，日志 `out=-1`，但 `evt 0xc203` 一直刷 | 相机锁死。拔插；不行就拔电池。检查是不是 `force-stop` 出来的 |
| `0x1009` 回 `len=12`、0 字节 | 抢读太早，对象已被消费。检查是否在 `0xC201` 瞬间就发了 `0x1009` |
| `0x1009` 回 `0x200f` | 取景状态失效（属性变化/拍摄都会）。别重试，回到等事件 |
| 取景跑几秒就 `viewfinder dropped` | 正常：相机在属性变化时会掐掉取景。控制器会重连 |
| 传输速度掉到几百 KB/s 或频繁 EIO | 先怀疑线材/端口，见 `docs/PITFALLS.md` §线材 |
| 点「断开」后按钮迟钝 1–5 秒 | 正常：正在完成当前对象再关会话，避免半截传输把相机卡住 |
| 图库日期不对 | 检查 JPEG 的 EXIF `DateTimeOriginal`；ARW 没有解析，回退到拉取时间 |
| 状态栏/全屏错位 | 只用 `fitsSystemWindows` + `SYSTEM_UI_FLAG_*`；targetSdk 34，不要改成 35+ 的强制边到边 |
| 插上相机没反应，日志 `usb devices: 0` | 相机没开机，或改过 `USB Connection` 没关机重启；MTP/海量存储是别的 PID，App 只认 079c |

---

## 6. 法律护栏（硬性）

- **不要**把索尼的二进制、固件、解密结果、反编译代码、密钥加进本仓库，
  也不要贴进 issue / 评论。
- 本 App 与 Sony 无关联；不要在名字、图标、文案里暗示官方。
- 主名称/图标不要使用 `Sony`、`α`、`A6300`、`ILCE`；型号只放在副标题/兼容性说明里。
- 协议知识以**黑盒观测**（抓包、行为）为依据描述，不要引用反编译产物。
- 修改相机状态的自动功能不要加。
