# CONTEXT.md — 领域词汇

本文件给代码与讨论提供共同的词。术语变了就改这里，别让同一个概念在三个文件里有三个名字。

## 领域

### Shot

一次下载落盘的一个对象：`Shot`。字段是 `id / uri / name / size / takenAtMs / format`。
**不是**一次拍摄：RAW+JPEG 会落成两个 `Shot`，它们共享同一个 `takenAtMs`（来自 JPEG 的 EXIF，
或者本次拉取的时间），由 `Capture` 合成一次拍摄。

### Capture

**一次快门**，也就是图库里的一格：`primary`（有 JPEG 时就是它）+ `companion`（RAW，可能为空）。
角标（`label()`）`RAW+J` / `JPEG` / `RAW`，未识别格式是 `FILE`；同一套字也用在长按卡片上。
配对规则见 `docs/adr/0005-gallery-pairs-raw-jpeg.md`：先文件名同干，再"相邻 + 12 s"。
计数用张＝Capture，字节数用 `totalBytes()`（两个文件相加，等于磁盘占用）。

### ShotFormat

`JPEG` / `ARW` / `UNKNOWN`，由**字节**判定（SOI，或 TIFF 魔数），不看文件名。
`UNKNOWN` 仍然落盘，图库里角标 `FILE`。

### DayGroup

图库里的一个日期分组：`day`（设备时区的 `LocalDate`）+ `captures`（新的在前）。
日期取自 `Capture.primary.takenAtMs`，所以跨零点的 RAW+JPEG 落在拍摄那天。
标题规则：今天 / 昨天 / 同年 `M月d日` / 跨年 `yyyy年M月d日`。

### SavePolicy

保存哪种格式：`jpeg` / `raw` 两个布尔。**只管落盘**——对象永远读完整（一个对象只有一次
`0x1009`），读完后若策略不允许就丢弃。未识别格式在任一格式勾选时保留。状态在内存里，
每次启动都是"全勾选"。

### Wide（宽屏）

`Breakpoints.wide()`：宽度 ≥ 700 dp **且**最小宽 ≥ 600 dp。只在平板上成立——手机横屏也不触发，
所以宽屏布局可以只考虑平板：左侧图标栏、拍摄屏两栏、图库 4–6 列。手机恒为竖屏 + 底部导航。

### Style / Theme（界面风格）

`Style` 是纯数据的五套皮肤：`DARKROOM` / `PAPER` / `INSTRUMENT` / `SKETCH_LIGHT` / `SKETCH_DARK`，
字母 A–E。每份包含调色板、字面（衬线/等宽/无衬线/手写）、圆角上限、图库形状
（`GRID` / `CONTACT_SHEET` / `LIST`）、手绘标记 `sketch` 和三个统计标签。
`Theme` 由 `Style` 构造，负责 drawable、typeface、dp；屏幕只认 `Theme`，不直接读 `R.color`。
选择存 `SharedPreferences("ui"/"style")`（默认 A）；切换只重建视图，不重建 Activity。

### Sketch（手绘皮肤）

D/E 共用的绘制方式：`Theme.round()` 在 `sketch` 下返回 `SketchBox`——纸面填充加一条确定性的
抖动双笔画墨线；`SketchRule` 画手写分隔线；字面用 Android 的 `casual` 族（中文回退系统黑体）。
描边内缩约 2 dp，所以铺满内容的卡片要额外留 4 dp，否则照片会盖住边框。

### Brand（品牌标记）

Frame Ferry：手绘取景框（四角括号）+ 传递箭头，由 `app/brand/make_icons.py` 直接绘制（PIL），
生成桌面图标（纸面 + 墨迹、单色层）与 App 内标记：小尺寸用 `brand_mark_small`（26 dp），
空态用 `brand_mark`，颜色由皮肤 tint。旧的 CTO 手写 α6300 扫描件 `app/brand/handwriting.png`
保留为设计史料，不再参与出包。见 ADR-0010。

### Capture pipeline（取图流水线）

`0xC201` 到来后的固定顺序，**不允许重排**：

```
0x1008（一次，问大小）
  → CloseSession → 静置 1.5 s
  → OpenSession + 五步握手 + 0x1001
  → 0x1009（整对象，2 KiB 分块）
  → 再问一次 0x1008（RAW 不会自己报事件）
```

### Session

PTP 会话。打开 = `0x1002` + 握手；传输必须在新会话里做；收尾只有 `CloseSession`（`0x1003`）。
`PtSession` 是唯一知道这套顺序的模块。

### Handover（交班）

取景与取图不能同时进行：取图需要 `CloseSession` 重开。控制器让取景让位、取图、再按用户意愿接回取景。
这就是 supervisor 的前身。

### Drain（清理）

用户点「清理」时，不等 `0xC201`，直接按取图流水线问一次 `0x1008` 把挂着的对象吃掉。
用于相机停在"传输未完成"时的解卡。**只做一次**，不做轮询。

### Phase

相机链路的当前状态：`CONNECTING / IDLE / VIEWFINDER / CAPTURE / DOWNLOADING / CLOSING / ERROR / DISCONNECTED`。
控制器是唯一写者；屏幕只读。

## 模块

| 模块 | 接口（调用者需要知道的全部） |
|---|---|
| `CameraController` | `start / stop / requestViewfinder / requestDrain`；回调只投递到主线程；停止不在传输中途关闭 |
| `PtTransport` | `transact / getObject / close`；不发 `SET_INTERFACE`；2 KiB；ZLP 不是 EOF；单一线程 |
| `PtSession` | `open / reopenForTransfer / info / closeQuietly`；握手顺序是内部实现 |
| `EventStream` | 0x83 的**唯一**读者；`0xC201` 只置标志 |
| `LiveView` | 一帧 = `0x9209` + `0x1008(C002)` + `0x1009(C002)`；每帧都要夹 `0x9209` |
| `PtCodec` | 纯字节：命令、容器、ObjectInfo、JPEG、格式嗅探 |
| `ShotStore` | `save / recent / latest / thumbnail / openIntent`；MediaStore 细节全在里面 |
| `ShotGroups` | 纯：`byDay / dayTitle / weekday` |
| `ShutterScreen` / `GalleryScreen` | 只认 `Phase` / `Shot`，不认 USB；宽屏与皮肤形态由构造时判定 |
| `Style` / `Theme` | 纯数据 + 渲染 token；皮肤可以换形状，不能换流程 |
| `SketchBox` / `SketchRule` | 手绘皮肤的方框与分隔线；颜色/圆角由 Theme 传入 |
| `Breakpoints` / `GridView` | 纯判定：宽屏/平板、图库列数与格子大小 |

## 不变量（改动前先确认）

1. `PtTransport` 是 `UsbDeviceConnection` 的唯一主人；不要从别处 `openDevice` / `close`。
2. 事件端点只有一个读者。想加第二个之前，先读 PITFALLS。
3. 每个对象只有一次 `0x1009`；不完整就丢弃，不落盘。
4. `CloseSession` 只在安全点发（没有传输在飞）。
5. 界面不直接写协议；协议不直接写界面。
