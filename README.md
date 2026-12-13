# A6300 Companion（非官方）

把索尼 ILCE-6300 当成"手机外接相机"用：**你在相机上按快门，照片自动出现在手机上**，
按拍摄日期分好组，一键交给修图 App（CalibRaw / Lightroom 手机版等）。

> 与 Sony Corporation 无任何关联，未获其授权或背书。
> 本仓库**不包含**索尼的任何二进制、固件、密钥或反编译代码——全部协议知识来自
> 黑盒观测（USB 抓包 + 设备行为），实现是独立的。

## 它做什么

- 监听相机推来的「对象新增」事件（`0xC201`），自动把 JPEG 拉下来；RAW+JPEG 时连 ARW 一起
- 写进 `Pictures/A6300/`（MediaStore，不需要存储权限），拍摄时间优先取 JPEG 的 EXIF
- **保存开关**：「保存 JPEG / RAW」两个 chip，关掉的格式照样读完整对象、但不落盘
  （约定见 `docs/adr/0007-save-switches.md`）；每次启动都默认全勾选
- **图库**：按拍摄日期分组（今天 / 昨天 / 12月4日 / 2025年…），3 列缩略图；
  RAW+JPEG 合成一格，角标 `RAW+J` / `JPEG` / `RAW`（长按可选打开 JPEG 还是 RAW）
- **全屏取景器**：横屏、沉浸式、铺满整块屏幕；切到图库会自动暂停取景
- **平板 / 宽屏**：左侧图标栏 + 两栏拍摄屏（画面 / 控制列），图库自动 4–6 列；手机仍是竖屏底部导航
- **五种界面风格**：A 暗房（默认）/ B 印相（纸面、衬线、contact sheet）/ C 仪器（石墨、等宽、
  遥测列表）/ D 手绘·亮（铅笔 + 纸面）/ E 手绘·暗（粉笔 + 石墨板）。标题右侧的 A–E 小方块切换，
  立即生效、下次启动沿用；五套风格共用同一条相机链路
- **手写图标**：桌面图标是 CTO 手写的 α6300（纸面 + 墨迹，配 Android 13 单色层）；App 内标题用
  α 单字、空态用完整字迹，随皮肤着色
- **「打开」** = `ACTION_VIEW`，用正确的 MIME 交给修图 App
- 取景与取图自动交班；断开时**先完成当前传输**再 `CloseSession`（不会制造半截文件）

## 界面

| 拍摄 | 图库 |
|---|---|
| 状态胶囊 · 取景/最新一张 · 传输浮层（速率 / 进度） · 本次导入 / 最近一张 / 速度 · 主操作 + 取景 / 清理 / 连接·断开（日志默认隐藏，长按左上角标识显示）。平板：画面在左、控制列在右、导航变左侧图标栏 | 日期分组 · 缩略图网格（手机 3 列 / 平板 4–6 列） · `RAW+J`/`JPEG`/`RAW` 角标 · 点击打开 JPEG · 长按卡片选 JPEG/RAW |

设计方向与草图：`out/design/sketches.html`（本地生成物，不在版本库里）。五套皮肤现在都能在
手机上切换（见 `docs/adr/0008-ui-skins.md`）：A 是近黑 + 暖橙的暗房，B 把图库画成纸上的
contact sheet，C 把界面变成等宽字的遥测面板，D/E 是手绘——抖动的墨线方框、手写拉丁字面，
一亮一暗。皮肤只改颜色、字体、圆角、描边与图库形状，不碰取图流程。图标与品牌标记来自
`app/brand/handwriting.png`（见 `docs/adr/0009-handwritten-identity.md`）。界面是程序化布局，
没有 AndroidX 依赖。

## 要求

| 项 | 值 |
|---|---|
| 相机 | ILCE-6300，`USB Connection = PC Remote` |
| 手机 | **Android 10+（minSdk 29）**，支持 USB Host / OTG |
| 线材 | 必须能稳定跑 bulk 传输——**这是最容易踩的坑**，见 `docs/PITFALLS.md` |
| 构建 | Android SDK `build-tools/36.0.0` + `platforms/android-36` + JDK（无需 Gradle） |

> minSdk 为什么是 29：保存依赖 MediaStore 的 `IS_PENDING` / `RELATIVE_PATH`，图库依赖
> `loadThumbnail`，都是 Android 10 才有的 API。旧版声称 21，但保存路径在 10 以下本来就不工作。
> 见 `docs/adr/0002-min-sdk-29.md`。

## 构建、测试、安装

```bash
python3 app/brand/make_icons.py   # 重新生成图标与品牌标记（需要 Pillow，产物入库）
./app/build.sh          # 构建 + debug 签名 -> out/a6300-companion-v1.1.0.apk
./app/build.sh test     # 纯 JVM 测试（无设备、无相机）：148 项断言
./app/build.sh install  # 构建 + adb install -r + 启动
```

依赖解析不到时可用环境变量覆盖：`ANDROID_SDK_ROOT`、`BUILD_TOOLS`、`COMPILE_SDK`。

发布签名（密钥不入库）：

```bash
A6300_KEYSTORE=/path/rel.jks \
A6300_KEYSTORE_PASS=... A6300_KEY_ALIAS=... A6300_KEY_PASS=... \
./app/build.sh release
```

版本只有一个来源：`app/version.properties`。`build.sh` 把它写进 manifest，
并生成 `BuildConfig.java`。

不引入 Gradle 是刻意的，理由与代价见 `docs/adr/0001-build-without-gradle.md`。

## 安装与使用

```bash
adb install -r out/a6300-companion-v1.1.0.apk
```

> 包名从 `dev.a6300.usbprobe` 改成了 `dev.a6300.companion`，系统会把它当成新应用。
> 手机上的旧 probe 版可以卸载，也可以并存。
> 注意：系统按应用隔离媒体访问，**App 内图库只显示这个版本导入的照片**；旧 probe 版导入的
> 文件仍在 `Pictures/A6300/`，在系统相册里照常可见。

1. 插上相机 → 系统弹「打开方式」→ 选 **A6300 Companion**（这条路径会自动连接）
   - 或者直接从桌面图标进入：默认停在「未连接」，点右下角的 **「连接」**
2. 状态灯变绿（等待拍摄）
3. **在相机上**按快门
4. 照片落进相册与 App 图库；点「在修图 App 中打开」交给修图 App

按钮：`取景`（全屏取景，可再点退出）/ `清理`（把挂着的对象吃掉，免拔电池的解卡手段）/
**`连接` / `断开`**（同一个按钮，按状态切换：未连接时显示「连接」，连接后显示「断开」，
连接中/收尾中会禁用并显示「连接中…」/「收尾中…」）。底部切换 `拍摄` / `图库`。

> 从桌面启动**不会**在后台自动占用相机；只有通过 USB 的「打开方式」进入时才自动连接。

**收尾纪律**：不要对正在传输的 App 用 `am force-stop`，那是中途 abort，相机会锁死。
一律点「断开」或按返回键。

## 实测数据

| | 大小 | 耗时 | 速度 |
|---|---|---|---|
| JPEG | 5,273,143 B | 452 ms | 11.1 MB/s |
| ARW | 24,868,096 B | 2.66 s | 8.9 MB/s |
| 取景 | 1024×680 / 帧 | 12–17 fps | ~60–100 KB/帧 |

测试机：OnePlus 13 / Android 16，相机经扩展坞挂在**两级 Hub** 后面。

### v1.0.0 上机记录（2026-12-06）

| 场景 | 结果 |
|---|---|
| 连接 + 握手 | `claimInterface=true`；残留会话 `0x201E` 自动关闭后重开成功 |
| 快门 → JPEG | 4,819,193 B / 451 ms / 10.2 MB/s |
| 快门 → ARW | 24,826,112 B / 2,131 ms / 11.1 MB/s |
| 取景 | 17.1–17.8 fps；Home 暂停、回来恢复 |
| 图库 | 6 个文件（3 组 RAW+JPEG）合并为 3 张 / 84.4 MB / 「昨天 周日」/ `RAW+J` 角标（2026-12-07） |
| 移交修图 | CalibRaw 打开 ARW 成功 |
| 断开 / 重连 / 拔插 | 均正常 |
| USB「打开方式」进入 | 自动连接（实测） |
| 传输中点断开 | 请求断开后 ARW 仍完整传完（24,753,408 B / 2,217 ms）再关会话 |

### 平板（OnePlus Pad / Android 16，2026-12-07）

| 场景 | 结果 |
|---|---|
| 宽屏布局 | 左侧图标栏 + 两栏拍摄屏；图库 6 列（每格约 190 dp） |
| 取景全屏 | 全屏铺满 3392×2400；退出后两栏布局与画面恢复 |
| 旋转 / 变窄 | 宽度跨过 700 dp 时就地重建视图，相机会话不中断（模拟 1000×2000 窗口验证） |
| 连拍三张 | 三组 `RAW+J` 合并为 3 格 / 83.4 MB |
| 保存开关 | 两个 chip 切换正常；都关时被拒并提示；重开 App 恢复全勾选 |
| 界面风格 | A–E 切换正常；B/D 的浅色系统栏图标变深；重开 App 沿用上次选择 |
| 手绘皮肤 | D/E 的墨线方框、手写导航、空态字迹在宽屏下正常；照片不会盖住边框 |
| 缩略图 | 1:1 贴边、圆角裁切、无黑边（A/B/C/D/E 均验证） |
| 手写图标 | 桌面图标为纸面 α6300；App 内标题 α、空态完整字迹按皮肤着色 |

## 代码结构

```
app/src/dev/a6300/companion/
  MainActivity.java   壳：USB 权限、两屏切换、全屏
  core/               相机链路：控制器 / 传输 / 会话 / 事件 / 取景 / 纯编解码
  data/               MediaStore 与图库：保存、查询、缩略图、RAW+J 配对、按日分组
  ui/                 设计 token（五套皮肤）、两个屏、图库三种形状
app/test/             纯 JVM 测试
```

规则：`core` 不引用 `ui`；纯逻辑（编解码、命名、日期分组）不引用 Android，必须能在 JVM 上测。
细节见 `AGENTS.md` §4 与 `CONTEXT.md`。

## 文档

- `docs/PROTOCOL.md` —— 观测到的协议行为（会话、事件、取图、取景）
- `docs/PITFALLS.md` —— 会让相机锁死的操作清单，动手前必读
- `AGENTS.md` —— 给 AI agent / 新维护者的上手说明与铁律
- `CONTEXT.md` —— 领域词汇与模块边界
- `docs/adr/` —— 已定决策（无 Gradle、minSdk 29、包名、关闭时机、宽屏、保存开关、界面风格、手写身份）
- `CHANGELOG.md` —— 版本变更

## 许可

MIT，见 `LICENSE`。**无任何担保**：用这个软件可能导致相机需要拔电池才能恢复。
