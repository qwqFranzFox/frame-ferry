# Changelog

本项目从 v1.0.0 起使用正式版本号，规则接近 [SemVer](https://semver.org/lang/zh-CN/)：
`MAJOR.MINOR.PATCH`。当前约定 `versionCode = MAJOR*10000 + MINOR*100 + PATCH`
（1.0.0 → 10000），两个值都写在同一处：`app/version.properties`。

## 1.2.0 — 2026-12-14

### 变更

- **应用更名为 Frame Ferry（中文「帧渡」）**：桌面标签、关于页、README 同步；理由与备选方案见
  `docs/adr/0010-frame-ferry-identity.md`。
- **包名改为 `dev.frame.ferry`**：Java 包（`app/src/dev/frame/ferry/`）、主题 `Theme.FrameFerry`、
  日志 tag `frameferry`、发布签名环境变量 `FRAME_FERRY_*` 一并改名。对系统来说是一个新应用，
  旧 `dev.a6300.companion` 不会被覆盖。发布前没有外部用户，这是改安装 ID 的唯一窗口；见
  `docs/adr/0011-package-id-frame-ferry.md`。
- **新品牌标记**：手绘取景框 + 传递箭头，桌面图标与 App 内标记不再使用手写 α6300；旧扫描件
  保留为设计史料，不参与出包。图标由 `app/brand/make_icons.py` 直接绘制。
- 关于页明确「不是遥控快门，不控制相机」「为 ILCE-6300 做的，其他 A6xxx 代际未测试，大概率不支持」，
  并补了商标归属句。
- 相册 `Pictures/A6300/` 与文件名前缀 `A6300-` 不变：它们是照片来源标记，不是应用名。
- **连接失败提示更具体**：总线上没有任何 USB 设备时，提示检查相机是否开机、改过 USB 模式后
  关机重启；看到了设备但不是 PC Remote 时，单独提示模式不对。

### 修复

- 点「断开」不再一律提示「正在结束传输」：只有确实在拉取对象时才显示这句；空闲或取景时
  显示「正在断开…」。
- README 重写为面向使用者的说明（要求、安装、使用、原理、实测、隐私、限制），
  截图移入 `docs/images/`。

## 1.1.0 — 2026-12-07

### 新增

- **五套界面风格**：A 暗房（默认）、B 印相、C 仪器、D 手绘·亮、E 手绘·暗。拍摄屏与图库标题
  右侧的 A–E 小方块打开选择器，选中立即换装、下次启动沿用；五套风格共用同一条相机链路
  （切换不重建 Activity，相机会话不中断）。B 是纸面 + 衬线 + contact sheet，C 是石墨 + 等宽 +
  遥测列表，D/E 是手绘：抖动的墨线方框、手写拉丁字面、纸面或石墨板底色。见
  `docs/adr/0008-ui-skins.md`。
- **手写图标**：桌面图标换成 CTO 手写的 α6300（纸面 + 墨迹，自适应图标 + Android 13 单色层）；
  App 内标题用 α 单字、空态用完整字迹，按皮肤着色。扫描件与生成脚本在 `app/brand/`。
  见 `docs/adr/0009-handwritten-identity.md`。
- **平板 / 宽屏布局**（宽度 ≥ 700 dp 且最小宽 ≥ 600 dp）：导航改为左侧图标栏，拍摄屏变成
  「左画面 + 右控制列」两栏，图库按宽度自动 4–6 列（每格约 190 dp），见 `docs/adr/0006-wide-layout.md`。
- **保存开关**：「保存 JPEG / RAW」两个 chip；关掉的格式仍然整对象读完再丢弃（不跳过 `0x1009`），
  不计数、不落盘；至少保留一种，都关会被拒绝。状态只在内存里，每次启动都默认全勾选。
  见 `docs/adr/0007-save-switches.md`。
- **JVM 测试**：148 项断言（五套皮肤的调色板对比度与形状、`ShotGroups.dayCode`、contact sheet 列数）。

### 变更

- **方向策略**：手机锁定竖屏；平板改为跟随系统（含旋转锁），全屏取景仍强制横屏。
  旋转/分屏引起的宽度变化会就地重建视图，相机会话不中断。
- 图库缩略图按格子大小取（上限 448 px），宽屏相册的渲染上限 60 张，平板上的模糊网格不再发虚。
- 浅色风格（B）在运行时切换状态栏/导航栏图标明暗与窗口底色。

### 修复

- 手绘皮肤下图片会盖住卡片描边：取景卡片留内边距；图库长按弹窗把照片贴到圆角、
  用 outline 裁切，手绘描边改画在 foreground。
- 图库缩略图统一为 1:1 贴边、按圆角裁切（网格/contact sheet 12 dp，列表 8 dp）。JPEG 改为自行
  采样解码：部分 OEM 的 MediaStore 方形缩略图带上下黑边，纸面皮肤上会直接露出黑条。

## 1.0.0 — 2026-12-06

第一个正式版本。包名 `dev.a6300.companion`（旧调试包 `dev.a6300.usbprobe`）。

### 新增

- **图库**：`Pictures/A6300/` 的 MediaStore 视图，按拍摄日期分组（今天 / 昨天 / M月d日 / 年份），
  3 列缩略图，点击交给修图 App；空态与"最近 180 张"上限。
- **RAW+JPEG 合并**：同一次快门的 `.JPG` + `.ARW` 显示成一格，角标 `RAW+J` / `JPEG` / `RAW`；
  点击打开 JPEG，长按弹出圆角卡片（带缩略图）可选打开 JPEG 或 RAW。配对先看文件名同干，
  再看"相邻 + 12 s"
  （只有旧文件需要），见 `docs/adr/0005-gallery-pairs-raw-jpeg.md`。
- **应用图标**：自适应图标（六边形光圈 + 向下箭头），附 Android 13 单色层与 round 变体。
- **正式版本号**：`app/version.properties` 单一来源，构建时写入 manifest 与生成的 `BuildConfig`。
- **JVM 测试**：`./app/build.sh test`，覆盖 PTP 编码、ObjectInfo、JPEG 提取、格式嗅探、
  文件名、RAW+J 配对、图库栅格与日期标签。
- **发布签名**：`./app/build.sh release`，密钥与口令来自环境变量。
- **文档脚手架**：`CONTEXT.md`、`docs/adr/0001–0004`、本 changelog。

### 变更

- 连接按钮改为状态切换：未连接显示「连接」，连接后显示「断开」；连接中/收尾中禁用并显示状态。
  从桌面图标启动不再自动扫描/占用相机，只有 USB「打开方式」进入时自动连接。
- 日志入口隐藏：界面默认不显示日志抽屉（长按左上角 A6300 标识显示，抽屉里「隐藏」收起），
  拍摄屏因此多出一块纵向空间。
- 界面重做：深色"暗房"方向，状态胶囊、传输浮层、底部 `拍摄 / 图库` 导航；
  传输信息叠在照片上，不再推挤布局；主操作固定位置；所有次要按钮 44dp。
- 架构拆分：`MainActivity` 从 1275 行降到约 550 行；新增 `core/`、`data/`、`ui/` 深模块。
- 相机链路改为**单 worker 线程持有**：UI 只投递意图；关闭只发生在安全点。
- 图库拍摄时间优先取 JPEG EXIF `DateTimeOriginal`，`DATE_TAKEN` 显式写入。
- 设备名与状态改用 `Phase` 状态模型，日志 tag 从 `a6300probe` 改为 `a6300`。
- `res/` 从 1 个文件扩展到颜色 / 字符串 / 主题 / 图标；`aapt2` 现在生成 `R.java`。
- 构建脚本重写：版本注入、`test` / `install` / `release` / `clean` 子命令、
  可覆盖 `BUILD_TOOLS` / `COMPILE_SDK`、发布签名、产物落到 `out/`。

### 修复

- 保存失败时会删除 `IS_PENDING` 行，不再留下不可见的半截文件。
- 传输不完整时不落盘（旧版会把截断的对象写进相册）。
- `ptp()` 不再在事件线程运行时排空 `0x83`，避免吞掉 `0xC201`。
- 「断开」与 `onDestroy` 不再可能在传输中途发 `CloseSession`。
- 打开照片时使用真实 MIME（旧版固定 `image/jpeg`，ARW 会被错误处理）。

### 上机验证与修复（2026-12-06，OnePlus 13 / Android 16）

- 底部导航的文字没有居中（线性布局默认 `MATCH_PARENT`），已改为居中。
- 主画面只显示 MediaStore 的小缩略图（约 135 px）；大图改为直接采样解码 JPEG。
- 相机返回的文件名尾部带 NUL/替换字符（日志里是 `DSC01281.JPG��`），已清洗。
- 首轮上机覆盖：连接 + 握手、JPEG+ARW 自动拉取、取景 17 fps、图库、CalibRaw 移交、
  空闲断开、点「连接」重连、拔插、Home 暂停/恢复。随后补测：USB「打开方式」自动连接正常；
  **传输中点断开**时请求只置标志，当前 ARW 仍完整传完（24,753,408 B / 2,217 ms）再关会话。

### 移除

- 死代码：`waitForObject`（0x1008 轮询）、`pullLoop`、`probeRead`、`objReleased`、`drainOn`。
- 偏好项里的 `count / last / size` 影子索引——数量与最近一张现在从 MediaStore 推导。
- Manifest 里写死的 `android:debuggable="true"`。
- minSdk 21 的虚假承诺，改为 29（见 ADR-0002）。
