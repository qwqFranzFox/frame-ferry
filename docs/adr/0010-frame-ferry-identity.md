# ADR-0010：Frame Ferry 作为新的应用名与品牌标记

- 状态：已接受
- 日期：2026-12-14
- 取代：ADR-0009（手写 α6300）
- 相关：`app/res/values/strings.xml`、`app/res/values-zh/strings.xml`、
  `app/brand/make_icons.py`、`app/res/drawable-xxxhdpi/ic_launcher_*.png`、
  `app/res/drawable-nodpi/brand_mark*.png`

## 背景

公开前的法律风险评估（`docs/research/github-publication-legal-risk.md`）给出了两个结论：

1. **协议实现风险低**：黑盒观测、独立实现、没有 Sony 代码、没有 TPM 规避。
2. **品牌标识是最现实的触发点**：旧名 `A6300 Companion` 把索尼机型名放在商品名最前面；
   图标是手写 `α6300`，而 `α` 是索尼在相机类上使用的注册/著名标识。手写不改变“用作来源标识”
   的性质。

同时，旧名没有说清产品边界：它能传图、能取景，但**不是遥控快门**；它只为 ILCE-6300 这一代
做的，其他 A6xxx 代际大概率不支持。名字和首屏需要把这些说清楚。

## 决策

### 名称

**Frame Ferry**（中文：**帧渡**）。

- `Frame` = 取景帧 / 照片帧，暗示“取景器”。
- `Ferry` = 把帧从相机摆渡到手机，暗示“传图”；不是“控制快门”。
- 主名称不含 `Sony`、`α`、`A6300`、`ILCE`、`Imaging Edge`、`Remote`。
- 兼容性与功能放进副标题/关于页，不塞进名字：
  - `Live view + auto transfer for Sony ILCE-6300 (A6300)`
  - `为 ILCE-6300（A6300）做的；其他 A6xxx 代际未测试，大概率不支持。`
  - `不是遥控快门，不控制相机。`

### 标记

**手绘取景框（四角括号）+ 传递箭头**，纸面 + 墨迹。

- 桌面图标：`432x432` 自适应前景 + Android 13 单色层；背景仍是纸面渐变。
- App 内：标题 26 dp 用 `brand_mark_small`，空态用 `brand_mark`，颜色由皮肤 tint。
- 标记由 `app/brand/make_icons.py` 直接绘制（PIL，固定随机种子），**不要手改 PNG**。
- 旧的 `app/brand/handwriting.png`（CTO 手写 α6300）保留为设计史料，不再被脚本读取，
  也不参与出包。

### 保持不变

- 当时包名 `dev.a6300.companion` 与 `Pictures/A6300/` 不动：前者留作升级路径，后者留作图库
  兼容；两者都不是面向用户的品牌标识。
  - 2026-12-14 后续：包名已在 ADR-0011 中改为 `dev.frame.ferry`（发布前唯一的窗口）；
    `Pictures/A6300/` 与文件名前缀仍然保留。
- 协议、状态机、五套皮肤、保存开关、宽屏布局都不变；这次只改身份层。

## 备选方案

- **保留 `A6300 Companion`，只换图标**：名称仍有指示性使用的抗辩空间，但“名称 + α 图标”的组合
  更弱；而且名字仍然没有说清“只支持这一代”。放弃。
- **Shutter Ferry**：更贴“按快门 → 照片渡过来”，但和 Shutterfly 太近。放弃。
- **Frame Fetch**：技术感强，`fetch` 对应代码里的 pull；但偏冷，且 GitHub 上同名项目较多。放弃。
- **用 α 单字做小标记**：正是要移除的标识。放弃。

## 后果

- 应用显示名：中文设备为「帧渡」，其他语言为 `Frame Ferry`（`values-zh` 覆盖 `app_name`）。
- 旧资源 `brand_alpha.png` / `brand_hand.png` 删除，改为 `brand_mark_small.png` / `brand_mark.png`。
- 改名本身不改变包名：已安装用户升级后仍是同一个应用，但桌面标签会变。
  （包名后来在 ADR-0011 中单独改掉，因为仓库当时还没有发布。）
- 需要重新生成图标，并在 A–E 五套皮肤下检查标题/空态的 tint 与尺寸。
- 旧的 α6300 扫描件如果将来要彻底从仓库移除，只需删除 `app/brand/handwriting.png` 并同步
  本 ADR 与 ADR-0009 的引用；当前保留它是为了不丢掉 CTO 的原稿。
