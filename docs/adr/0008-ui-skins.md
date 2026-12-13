# ADR-0008：五套界面风格（A 暗房 / B 印相 / C 仪器 / D 手绘·亮 / E 手绘·暗），共用一条相机链路

- 状态：已接受（已上机验证：OnePlus 13 + OnePlus Pad / Android 16，2026-12-07）
- 日期：2026-12-07
- 相关：`ui/Style.java`、`ui/Theme.java`、`ui/StylePicker.java`、`ui/ShutterScreen.java`、
  `ui/GalleryScreen.java`、`ui/BottomNav.java`、`ui/TrackBar.java`、`MainActivity.java`

## 背景

`out/design/sketches.html` 里定过三个方向：A 暗房（近黑 + 暖橙，最适合夜间/相机旁）、
B 印相（纸面 + 衬线 + contact sheet）、C 仪器（石墨 + 等宽 + 遥测）。v1.0 只实现了 A，
草图文档写明"B/C 保留为可选皮肤"。用户要求把剩下两套也做出来，并且能切换比较；
之后又要求加两套手绘风格（亮/暗），于是皮肤从三套扩展到五套。

难点不在画五套皮肤，而在**不能让皮肤碰到协议层**：相机链路的纪律（一个对象一次 `0x1009`、
关闭只在安全点）与界面长什么样无关。

## 决策

**一个纯数据表 + 一个主题对象。**

- `ui/Style.java`（纯 Java，无 Android 类型）：五份 `Style` 常量，每份是调色板（12 个颜色）、
  字面选择（衬线 / 等宽 / 无衬线 / 手写）、圆角上限、是否分段进度、是否手绘（`sketch`）、
  图库形状（GRID / CONTACT_SHEET / LIST）、三个统计标签。`Style.contrast()` 也在这里，供测试检查可读性。
- `ui/Theme.java` 由 `Style` 构造，负责把 token 变成 typeface、`GradientDrawable`、dp。
  屏幕只认 `Theme`，不再直接读 `R.color`。切换 = `new Theme(style)` + 重建视图。

**皮肤可以有结构差异，但只在设计明确要求的地方：**

| 位置 | A 暗房 | B 印相 | C 仪器 |
|---|---|---|---|
| 拍摄屏 | 三列统计 | 三列统计（ROLL/LAST/RATE） | 遥测表（一行一项） |
| 主操作 | 橙色渐变块 | 墨块 + 纸色字 | 绿描边 + 等宽字 |
| 图库 | 3 列圆角网格 | 2–3 列 contact sheet：纸边、齿孔、帧号 | 列表：缩略图 + 文件名 + 元数据 + 格式标签 |
| 导航 | 图标 + 文字 | 衬线文字 + 下划线 | `01 拍摄` / `02 图库` |
| 手绘 D/E | 铅笔写在纸上 | 粉笔写在石墨板上 | — |
| 取景框 | 圆角卡片 | 纸面 + 墨线边 | 三分线 + 角括号 + 分段进度 |

**手绘皮肤（D/E）** 不是换色：`Theme.round()` 在 `sketch` 皮肤下返回 `SketchBox`——一个带
确定性抖动的双笔画方框（纸面填充 + 墨线），`SketchRule` 画手写分隔线，字面用 Android 的
`casual` 手写族（中文仍回退到系统黑体）。所有卡片、chip、状态胶囊、进度条都会自动变成
"画出来的"形状；D/E 的字面来自同一套 token，所以新增控件不需要写分支。

其余一切相同：取图流程、保存开关、全屏、宽屏分栏、日志抽屉的行为都不因皮肤改变。

**切换方式**：拍摄屏与图库标题右侧各有一个 A–E 小方块，点开选择器（每行用**它自己的**调色板做
色卡）。选中即生效：换 `Theme` → `applyWindowColors()` → `rebuildUi()`（重建视图并回填状态）。
**不重建 Activity**：相机在 Activity 里，重建会把 USB 会话一起拆掉。风格存
`SharedPreferences("ui"/"style")`，默认 A —— 与保存开关不同，这是外观偏好，应当沿用。

## 备选方案

- **每套皮肤一个 Activity / 一套 XML 主题**：Activity 重建会拆掉相机会话；本项目没有 XML 布局，
  等于维护三份视图树。
- **只做配色，不做结构**：B 的 contact sheet 和 C 的遥测列表正是这两个方向的意义，只换色等于没做。
- **切换后重启 Activity 保证干净**：会断相机，且在拍摄中途重启的风险不可接受。

## 后果

- 切换时视图重建一次，图库重新查询；相机会话、取景、传输不受影响。
- 新增界面元素必须走 `Theme`/`Style`，否则会在某套皮肤下失配；只有设计确实不同的地方才允许分支。
- B 是浅色皮肤：状态栏/导航栏图标需要深色。`MainActivity.applyWindowColors()` 与
  `applyFullscreen()` 是唯一入口，新加系统栏代码必须走这里。
- 可读性是可测的：`Style` 的 text/muted/accent 对 bg 的对比度都要求 ≥ 4.5:1（JVM 断言）。
- 已上机验证：A/B/C/D/E 在手机与平板上切换、B/D 的浅色系统栏、选择器、重启沿用、图库三种形状
  （网格 / contact sheet / 列表）与 `RAW+J` 角标；手绘皮肤在宽屏下卡片、chip、导航与空态均按
  `SketchBox` 绘制。
