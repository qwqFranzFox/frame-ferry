# A6300 Companion 公开发布法律风险评估

> **这是研究，不是法律意见。** 撰写者不是律师，本文件不构成法律意见，也不建立律师—委托人关系。
> 它做的是：把公开发布（源码 + APK，GitHub 公开仓库）可能触发的法律风险，按法域和请求权基础拆开，
> 找到可核验的一手依据，给出务实的分级建议。涉及具体争议时请找执业律师。
>
> - 评估基准日：**2026-12-14**（时区 Asia/Shanghai）
> - 评估对象：`A6300 Companion`（现 **Frame Ferry / 帧渡**），MIT，源码 + APK 经 GitHub 公开发布；
  不上架 Google Play，不上架中国应用商店
> - 法域：美国、欧盟、中国、日本；平台规则单列（GitHub）
> - 事实基线：以本仓库当前文件为准（见 §1），主 agent 已核实的事实直接引用
>
> **后续变更（2026-12-14）**：项目已更名为 **Frame Ferry（帧渡）**，图标改为手绘取景框 + 传递箭头，
> 不再使用 α6300；包名也从 `dev.a6300.companion` 改为 `dev.frame.ferry`（发布前唯一的窗口）。
> 本报告 §1 记录的是改名前的状态（旧应用名、旧包名、旧源码路径），风险结论仍适用；
> 新身份见 `docs/adr/0010-frame-ferry-identity.md` 与 `docs/adr/0011-package-id-frame-ferry.md`。

---

## 0. 结论先行

**总评：法律上基本站得住，但有两处“可见标识”值得先处理（图标最优先）；改完属于“可以直接发布”一档。**

| 分级 | 含义 | 本项目 |
|---|---|---|
| A 可直接发布 | 现有形态下，主要风险均可由免责声明、黑盒事实、非商业性化解 | 协议文档、独立实现、无联网架构、无 Sony 二进制——这些部分属于 A |
| **B 改几处再发布（推荐）** | 存在现实可触发的低—中风险，改动成本小于风险 | **整体结论**：改图标、补 APK 内 MIT 许可文本；名称加 `Unofficial` 可选 |
| C 先咨询律师 | 存在可能引发诉讼/跨境执行的问题，或事实不清 | 若作者确实看过 Sony 反编译代码；若计划收费/上架商店；若收到 Sony 函件 |

三处**优先改**（按性价比从高到低）：

1. **图标先去 `α`**：手写 `α6300` 是全项目最弱的一环；α 是索尼在相机类上使用的注册/著名标识，放在 App 图标上属于“标识来源”的使用，混淆/淡化风险都高于文字。
2. **App 显示名加 `Unofficial`（可选，但很便宜）**；想彻底降险再改中性名，副标题用“for Sony ILCE-6300 (unofficial)”这类指示性表述。名称单独看有指示性使用的抗辩空间（见 §3.2、§3.4），但“名称 + α 图标”的组合会削弱抗辩；先换图标，名字可以保留。
3. **APK 里补 MIT 许可文本**（当前 APK 内没有 `LICENSE`/资产目录，很可能不满足 MIT 的“随副本附带声明”条件）。

三处**建议改**：README 增加商标归属句；把“黑盒观测”的过程留痕（clean-room 记录）；在“关于”页加入源码链接与许可说明。

**最需要记住的一句话：** 这个项目最现实的风险不是“反向工程被起诉”，而是“名字和图标让人以为这是索尼官方或授权产品”，从而触发商标投诉或 GitHub 下架。前者法律基础很弱，后者法律基础不弱且处理成本高。

---

## 1. 事实基线与核实方法

### 1.1 已核实事实（仓库内）

| 事实 | 证据 |
|---|---|
| 应用名 `A6300 Companion`（现 Frame Ferry）；包名 `dev.a6300.companion`（现 `dev.frame.ferry`） | `app/res/values/strings.xml`、`app/AndroidManifest.xml` |
| **没有** `INTERNET`、存储、位置等权限；只有 USB host feature | `app/AndroidManifest.xml`（逐行核对，无 `<uses-permission>`） |
| 图标与品牌标记来自 CTO 手写扫描 `app/brand/handwriting.png`，由脚本生成，非索尼字体/官方 logo | `app/brand/make_icons.py`、`docs/adr/0009-handwritten-identity.md` |
| **没有打包任何第三方字体**；界面用系统字体族 `sans-serif` / `serif` / `monospace` / `casual` | `app/src/dev/frame/ferry/ui/Theme.java`；`app/res` 下无 `font/` 目录 |
| 仓库内**没有** Sony 二进制、固件、密钥、反编译代码 | 全仓库检索；`docs/PROTOCOL.md` 开头声明 |
| 协议知识声称来自黑盒观测（USB 抓包 + 设备行为） | `docs/PROTOCOL.md`、`README.md` |
| 有明确免责声明（README + App 内“关于”） | `README.md`、`strings.xml` 的 `about_body` |
| MIT 许可 | `LICENSE` |
| **APK 内没有 MIT 许可文本**（无 `assets/`，无许可页面） | `app/` 目录结构；`res/` 无相关资源 |
| 相机侧故障模式：锁死、需拔插 USB 或拔电池 | `AGENTS.md`、`docs/PITFALLS.md`、`about_body` 警告 |

### 1.2 核实方法与限制

- **只采一手来源**：美国法典/判例（Cornell LII、law.resource.org、第九巡回法院官网 PDF）、EU 官方出版物（Publications Office CELLAR，CELEX 编号）、中国人大/中国政府网/最高法/工信部、日本 e-Gov 法令 API、GitHub 官方政策原文、索尼官方帮助指南。
- **标注体系**：
  - **已核实**：直接抓取到原文/判决/法条并引用；
  - **存疑**：有可靠来源但未直接抓取原文，或事实取决于未公开信息；
  - **无法核实**：本环境无法访问（如 ISO、USPTO 商标库、索尼开发者站），报告中明确说明，不据此下结论。
- **本环境的访问限制（影响证据强度，如实记录）**：
  - `eur-lex.europa.eu` 对自动访问返回 HTTP 202/空响应；改用欧盟出版局 CELLAR（`publications.europa.eu/resource/celex/…`，官方）取到全文，CELEX 编号一致。
  - `sony.com`、`developer.sony.com`、`iso.org` 对本环境返回 403；索尼官方内容只用到可访问的 `helpguide.sony.net`。
  - USPTO/EUIPO/CNIPA/JPO 商标注册数据库未能直接检索；`α` 的美国注册号 3939090 只有二手来源（Justia），**未直接核验 USPTO 原文**，报告中按“部分核实”处理；中国/欧盟/日本的注册状态未核实。
  - 部分判例（Connectix、Chamberlain、Feist、SAS v. WPL）原文未能抓取，引用时标注为“要旨”，不作逐字引用。

---

## 2. 风险矩阵

> **可能性**：未来 12 个月内被主张权利/被下架/被索赔的概率（低 <10%，中 10–40%，高 >40%）。
> **严重度**：若发生，金钱、时间、声誉与项目存续成本（低/中/高）。
> 评分为研究判断，不是精算。

| # | 风险 | 法域 | 主要依据 | 可能性 | 严重度 | 缓解 |
|---|---|---|---|---|---|---|
| 1 | App 名 `A6300` 被认定混淆性使用 | 美/欧/中/日 | Lanham Act §32/§43(a)；EUTMR Art. 9；《商标法》§57；日本《商標法》§25、§37 | 低—中 | 中 | 改中性名；副标题指示性使用 |
| 2 | 手写 `α6300` 图标被认定模仿索尼标识 | 美/欧/中/日 | 同上 + 美国淡化/trade dress | 低—中 | 中高 | 换图标；不用 α 字形 |
| 3 | README/文案提 `Sony`、`ILCE-6300` | 同上 | 指示性/描述性合理使用 | 低 | 低 | 保留免责声明 + 商标归属句 |
| 4 | `PROTOCOL.md` 被主张为衍生作品 | 美/欧/中/日 | 17 U.S.C. §102(b)；CJEU C-406/10；《软件条例》§6 | 低 | 中 | 记录黑盒来源；不复制索尼文档 |
| 5 | “看过反编译产物”导致清洁室污染 | 美/中 | Sega/Connectix；《软件条例》§17 | 低—中（取决于事实） | 高 | 代码审查、独立重写、留痕 |
| 6 | DMCA §1201 反规避 | 美 | §1201(a)(3)(B)、(f)；Chamberlain 关联性 | 低 | 中高 | 不实现规避；文档说明无 TPM |
| 7 | 索尼 EULA 违约 | 美/欧/中/日 | 合同法/格式条款 | 低 | 低 | 不随附索尼软件；不复述 EULA |
| 8 | 专利（PTP/PC Remote/取景） | 美/欧/中/日 | ISO 15740；索尼扩展 | 低（不确定） | 中高 | 商业化前做 FTO |
| 9 | 相机损坏索赔 | 美 | 侵权法；UCC 担保 | 低 | 中 | 警告、恢复指引、不写相机状态 |
| 10 | EU 产品责任（PLD） | 欧 | (EU) 2024/2853 Art. 2(2)、15、6 | 极低 | 高（若适用） | 保持免费/非商业 |
| 11 | EU 网络韧性法案（CRA） | 欧 | (EU) 2024/2847 Art. 2、Recital 15 | 极低 | 中 | 不商业化；商业化前合规 |
| 12 | 中国产品责任/消保 | 中 | 《民法典》§1202、§506；《产品质量法》§2；《消保法》 | 低 | 中 | 免费、警告、非经营者 |
| 13 | 日本产品责任/侵权 | 日 | 《製造物責任法》§2；《民法》§709 | 极低 | 中 | 警告 |
| 14 | 平台下架（DMCA/商标） | GitHub | ToS §C、AUP §3、DMCA/Trademark Policy | 低—中 | 中 | 清洁仓库；反通知准备 |
| 15 | 中国 App 备案/网安合规 | 中 | 工信部信管〔2023〕105 号；《网络安全法》§2；《个保法》§72 | 极低 | 低 | 不联网、不收集；上架前办理 |
| 16 | 出口管制 | 美/中 | EAR Cat. 5 Pt. 2；《出口管制法》 | 极低 | 低 | 无加密 |
| 17 | MIT/字体/构建产物合规 | 全球 | MIT；Apache-2.0 | 低（APK 缺许可文本） | 低 | APK 内置 LICENSE |

---

## 3. 商标：`A6300`、`α6300` 与文案提及

### 3.1 先把三种“使用”分开

| 使用方式 | 性质 | 风险 |
|---|---|---|
| **App 显示名 / 仓库名 `A6300 Companion`** | 商品名 + 兼容性说明的混合体 | **中—高**：有指示性使用抗辩空间，但把型号放在商品名最前面会削弱抗辩；“名称 + α 图标”组合更弱 |
| **图标手写 `α6300`** | 作为标识/logo 使用，且 α 是索尼 Alpha 品牌符号 | **高**：视觉指向索尼产品线，容易被认为官方/授权 |
| **README/关于页写“索尼 ILCE-6300”“Sony Corporation”** | 指示性、描述性提及（说明兼容机型、声明无关联） | **低**：这是合理使用的主场 |

关键区别：**“说明我的软件兼容某产品”通常可以；把对方型号当成自己商品名的主标识，抗辩就弱得多。** `A6300 Companion` 介于两者之间——它读起来像“为 A6300 做的 companion”，但视觉上又像在借用型号的商誉；是否越界取决于整体呈现（图标、副标题、免责声明）。

### 3.2 美国

**法条**：15 U.S.C. §1114（注册商标侵权）、§1125(a)（虚假来源/混淆）。即使是未注册商标，也可依 §1125(a) 主张。注册商标的法定抗辩之一在 §1115(b)(4)：

> "That the use of the name, term, or device charged to be an infringement is a use, otherwise than as a mark, of the party's individual name … or of a term or device which is descriptive of and used fairly and in good faith only to describe the goods or services of such party, or their geographic origin."
> — [15 U.S.C. §1115(b)(4)](https://www.law.cornell.edu/uscode/text/15/1115)

注意两个要件：**“otherwise than as a mark”**（不是作为商标使用）和**“only to describe”**。把 `A6300` 放在 App 名最前面，会让 §1115(b)(4) 的“描述性”抗辩变弱——它更像商品名，而不是说明书里的兼容性描述；但这不等于直接侵权，还要看混淆可能性和 *New Kids* 指示性抗辩。

**指示性合理使用（nominative fair use）**是第九巡回法院在 *New Kids on the Block v. News America Publishing*, 971 F.2d 302 (9th Cir. 1992) 确立的三要件：

> "First, the product or service in question must be one not readily identifiable without use of the trademark; second, only so much of the mark or marks may be used as is reasonably necessary to identify the product or service; and third, the user must do nothing that would, in conjunction with the mark, suggest sponsorship or endorsement by the trademark holder."
> — [971 F.2d 302](https://law.resource.org/pub/us/case/reporter/F2/971/971.F2d.302.90-56258.90-56219.html)

*New Kids* 的适用对象是“用商标指称**原告的产品**”。本项目 README 里“适用于 ILCE-6300”明显落在前者；App 名 `A6300 Companion` 则介于两者之间——它可以被读作“为 A6300 做的 companion”（指称相机），也可以被读作“这个 App 的名字里有 A6300”（借商誉）。**结论不是“必败”，而是“可主张、但不安全”**：名称单独看有相当抗辩空间；真正弱的是把 α 做成图标这种“标识来源”的使用。若名称、图标、包名三者一起指向索尼，法院/平台更容易认定整体混淆。

美国还有一层：如果索尼主张 `α` 图形是著名商标，可能加一条**淡化（dilution）**（15 U.S.C. §1125(c)）——不需要混淆，只要“模糊化/丑化”。手写 `α6300` 与索尼 Alpha 标识的视觉接近，会增加这一风险。是否“著名”需个案判断，未核实。

**结论（美国）**：图标存在可诉的混淆/淡化风险；App 名有指示性使用的抗辩空间，但“名称 + 图标”的组合会削弱抗辩。免责声明能降低“故意”认定，但不能消除“整体看起来像官方”的问题。**优先改图标；名称至少加 `Unofficial`，更稳的是改中性名。**

### 3.3 欧盟

**法条**：欧盟商标条例 (EU) 2017/1001（EUTMR）第 9 条（侵权）、第 14 条（权利限制）。第 14 条原文：

> "1. An EU trade mark shall not entitle the proprietor to prohibit a third party from using, in the course of trade: … (b) signs or indications which are not distinctive or which concern the kind, quality, quantity, intended purpose, value, geographical origin, the time of production of goods or of rendering of the service, or other characteristics of the goods or services; (c) the EU trade mark for the purpose of identifying or referring to goods or services as those of the proprietor of that trade mark, in particular, where the use of that trade mark is necessary to indicate the intended purpose of a product or service, in particular as accessories or spare parts.
> 2. Paragraph 1 shall only apply where the use made by the third party is in accordance with honest practices in industrial or commercial matters."
> — [(EU) 2017/1001, Art. 14](https://publications.europa.eu/resource/celex/32017R1001)

欧盟没有美国式的“nominative fair use”教义，而是把“指示性使用”写进第 14(1)(c)，并加“诚实惯例”门槛。把 `A6300` 作为 App 名，很难论证是“为指示用途所必需”（necessary to indicate the intended purpose）——指示用途只需要在副标题写“for ILCE-6300”。**图标用 α 更麻烦：它不是“说明兼容性”，而是“标识来源”。**

**结论（欧盟）**：与美相似；App 名/图标风险中，副标题/说明文字风险低。

### 3.4 中国

**法条**：《商标法》第 48 条（商标使用的定义）、第 57 条（侵权行为）、第 59 条（正当使用）。

> 第四十八条 本法所称商标的使用，是指将商标用于商品、商品包装或者容器以及商品交易文书上，或者将商标用于广告宣传、展览以及其他商业活动中，用于识别商品来源的行为。
> — [《商标法》（2013 年文本，现行条号）](https://www.gov.cn/zhengce/2013-08/30/content_2602289.htm)

> 第五十七条 有下列行为之一的，均属侵犯注册商标专用权：（一）未经商标注册人的许可，在同一种商品上使用与其注册商标相同的商标的；（二）未经商标注册人的许可，在同一种商品上使用与其注册商标近似的商标，或者在类似商品上使用与其注册商标相同或者近似的商标，容易导致混淆的；……
> — 同上

> 第五十九条 注册商标中含有的本商品的通用名称、图形、型号，或者直接表示商品的质量、主要原料、功能、用途、重量、数量及其他特点，或者含有的地名，注册商标专用权人无权禁止他人正当使用。
> — 同上

三点判断：

1. **是否“商标性使用”**：把 `A6300` 放在 App 名称上，功能是“识别这个 App 是谁出的”，落入第 48 条的“用于识别商品来源”。这正是“商标性使用”的核心。
2. **第 59 条能否覆盖**：第 59 条保护的是“注册商标中**含有的**本商品的通用名称、图形、型号”的**正当使用**。`A6300` 是索尼相机的型号，不是“本 App 的通用名称/型号”，所以不能直接套用；但把 `A6300 Companion` 解释为“说明本 App 的用途/兼容机型”，仍有“描述性/指示性使用”的论证空间。**实务判断：名称单独看，第 59 条不是安全区，但也不是必败；中国法院对“傍名牌”整体印象审查较严，名称 + α 图标一起用会明显不利。** “适用于 ILCE-6300”这类说明性文字则稳得多。
3. **混淆**：同类商品（第 9 类：计算机软件）上使用近似标识，且 α 图标指向索尼，容易认定混淆或关联关系。免责声明可作抗辩因素，但不能当然排除混淆。

**结论（中国）**：App 名与图标风险中；说明性文字风险低。中国法院对“傍名牌”态度偏严，且可通过行政投诉/平台投诉低成本启动，**现实触发概率不低**。

### 3.5 日本

**法条**：《商標法》第 26 条（商标权效力不及的范围）：

> 第二十六条 商標権の効力は、次に掲げる商標（他の商標の一部となつているものを含む。）には、及ばない。
> 一 自己の肖像又は自己の氏名若しくは名称若しくは著名な雅号、芸名若しくは筆名若しくはこれらの著名な略称を普通に用いられる方法で表示する商標
> 二 当該指定商品若しくはこれに類似する商品の普通名称、産地、販売地、品質、原材料、効能、用途、形状、生産若しくは使用の方法若しくは時期その他の特徴、数量若しくは価格……を普通に用いられる方法で表示する商標
> — [e-Gov 法令 API，商標法](https://elaws.e-gov.go.jp/document?lawid=334AC0000000127)

第 26 条第 1 項第 2 号要求“**普通に用いられる方法**”（以通常方式）表示商品的普通名称、用途等。把 `α6300` 做成图标、把 `A6300` 做成 App 名，不是“以通常方式描述用途”，而是“作为标识使用”，难以适用。日本对混淆/著名商标的保护还见《不正競争防止法》第 2 条第 1 項第 1–2 号（周知/著名表示冒用），未展开。

**结论（日本）**：与美欧中一致——名称/图标风险中，说明文字风险低。

### 3.6 商标注册状态：`α` 到底注册没有？

- **部分核实（二手来源，未直接核验 USPTO 原文）**：公开商标数据库 [Justia Trademarks](https://trademarks.justia.com/788/63/a-78863270.html) 显示，Sony Corporation 在美国持有注册号 **3939090** 的商标，申请日 2006-04-17、注册日 2011-03-29，国际类 **009**（数字相机、摄影相机、摄影镜头），商标描述为 “The mark consists of the Greek lower case letter ALPHA”。这正好对应本项目图标里的 `α`——**这是把 α 用作图标的直接风险来源**。本环境访问 USPTO TSDR 被限制，注册号与状态请以 USPTO 原文复核。
- **无法核实**：本环境无法访问 USPTO TSDR、EUIPO eSearch、CNIPA、JPO 的完整检索界面；`A6300` 文字商标、中国/欧盟/日本的 α 注册状态未能逐条核实。
- **但这不改变结论**：即使某些标识未注册，美欧中日的反不正当竞争/混淆保护仍然可用；而按索尼对 Alpha 产品线的使用方式，`α` 至少是受保护的商业标识。**把注册状态当作“可以先用”的理由是不可靠的。**
- 实务提示：如果决定保留“A6300”字样，至少应做一次免费检索（USPTO 商标检索、EUIPO eSearch、中国商标网），确认第 9 类上的注册与权利人；这一步本报告未做。

### 3.7 可操作的降险方案（按成本从低到高）

| 方案 | 做法 | 残余风险 |
|---|---|---|
| **A（推荐）** | 显示名改中性名（如 `Shutter Relay` / `PTP Companion`）；副标题 `Unofficial companion for Sony ILCE-6300`；图标改为自有抽象标识（快门/光圈/传输符号），不含 α、不含 6300 | 低 |
| B | 保留 `A6300`，加 `Unofficial`；图标去掉 α；关于页加粗免责声明 | 低—中（推荐给想保留名字的人） |
| C | 维持现状（含 α 图标），仅加强免责声明与商标归属句 | 低—中（可接受，但要有被要求改名的预案） |

**最低折中**：如果你很珍视手写 α6300 的识别度，方案 B 的轻量版——**只换图标，名字保留**——已经去掉了最主要的视觉混淆；PMCA-RE/OpenMemories 的先例说明，单用 `Sony`/型号描述被追究的概率并不高。真正不建议的是“图标和名字都保持原样，且没有任何预案”。

**具体到本仓库：**

- `strings.xml` 的 `app_name`：最低限度改成 `A6300 Companion (Unofficial)`；想更稳再用中性名。`about_body` 保留“与 Sony Corporation 无任何关联”并加一句商标归属：
  “Sony、α、ILCE-6300 是 Sony Corporation 或其关联公司的商标或注册商标。本应用与 Sony 无关联，未获授权或背书。”
- 仓库名/README 标题：`a6300-companion` 是描述性的，可保留；若改显示名再同步。README 首段保留“适用于索尼 ILCE-6300”的说明性表述（这是低风险的部分）。
- 图标重做：`app/brand/handwriting.png` 与 `make_icons.py` 可以保留为历史/设计资产，但**不要再用作出包图标**；或者让 CTO 重写一个与 α 无关的标记。
- **App 内也不要再把 α 当成识别标志**：`ShutterScreen` 标题用的是 `R.drawable.brand_alpha`（α 单字）。它比桌面图标弱，但仍是同一标识的使用；若决定去 α，应一并替换（例如换成快门/光圈图形），至少不要让 α 成为 App 的“脸”。
- **包名与 `Pictures/A6300/` 不是主要风险**：它们不是面向用户的商标性使用，残余风险很低。
  评估后实际处理：发布前把包名改成了 `dev.frame.ferry`（没有用户，是唯一的窗口，见 ADR-0011）；
  `Pictures/A6300/` 与文件名前缀保留，因为它们是照片的来源标记，且能保持手机相册连续。
- 不建议在图标上玩“手写所以不侵权”的论证：判断标准是视觉近似与来源指向，不是“是否用了索尼字体”。

---

## 4. 反向工程与协议兼容

### 4.1 事实定性

本项目的事实形态是**最有利的一档**：

- 只观察 USB 流量与设备行为（黑盒），**没有**复制、反编译、反汇编索尼代码；
- 没有绕过加密、签名、认证（PTP 本身无这些）；
- 实现是独立编写；
- 仓库不含索尼二进制/固件/密钥。

这比 Sega/Connectix 的“中间复制”案型还要干净：**连“中间复制”都没有**。

### 4.2 美国

**（a）功能性要素不受版权保护。** 17 U.S.C. §102(b) 排除“idea, procedure, process, system, method of operation”。协议常量、握手顺序、事件码属于“操作方法/系统”，不是表达。*Google LLC v. Oracle America*, 593 U.S. ___ (2021) 更进一步：即使假设 API 声明代码可版权，为实现互操作而重实现也构成合理使用：

> "Google's copying of the Java SE API, which included only those lines of code that were needed to allow programmers to put their accrued talents to work in a new and transformative program, was a fair use of that material as a matter of law."
> — [Google LLC v. Oracle America, Inc., 593 U.S. ___ (2021)](https://www.law.cornell.edu/supremecourt/text/18-956)

**（b）中间复制即便发生也可能是合理使用。** *Sega Enterprises v. Accolade*, 977 F.2d 1510 (9th Cir. 1992)：

> "disassembly of copyrighted object code is, as a matter of law, a fair use of the copyrighted work if such disassembly provides the only means of access to those elements of the code that are not protected by copyright and the copier has a legitimate reason for seeking such access."
> — [977 F.2d 1510](https://law.resource.org/pub/us/case/reporter/F2/977/977.F2d.1510.92-15655.html)

*Sony Computer Entertainment v. Connectix*, 203 F.3d 596 (9th Cir. 2000) 同理：为开发模拟器而中间复制 BIOS 是合理使用，法院撤销初步禁令（**要旨引用，判决原文本环境未抓取**）。两案都强调：最终产品不得包含受保护的表达。

**（c）DMCA §1201 反规避——基本不适用。** §1201(a)(1)(A) 禁止“circumvent a technological measure that effectively controls access to a work protected”。而“技术措施”的定义要求：

> "a technological measure 'effectively controls access to a work' if the measure, in the ordinary course of its operation, requires the application of information, or a process or a treatment, with the authority of the copyright owner, to gain access to the work."
> — [17 U.S.C. §1201(a)(3)(B)](https://www.law.cornell.edu/uscode/text/17/1201)

PTP 的 OpenSession/握手不是“控制对作品的访问”的技术措施：它不加密、不认证、不阻止读取；相机在 PC Remote 模式下**本来就允许**主机读图。它是**功能性协议**，不是版权保护措施。联邦巡回法院在 *Chamberlain Group v. Skylink Technologies*, 381 F.3d 1178 (Fed. Cir. 2004) 中要求 §1201 主张与版权侵权之间存在“nexus”（**要旨引用，原文未抓取**）；本项目没有规避、没有复制作品，连 nexus 的前提都不存在。

即使退一步认为握手算“措施”，§1201(f) 还有互操作性反向工程的例外：

> "a person who has lawfully obtained the right to use a copy of a computer program may circumvent a technological measure that effectively controls access to a particular portion of that program for the sole purpose of identifying and analyzing those elements of the program that are necessary to achieve interoperability of an independently created computer program with other programs…"
> — [17 U.S.C. §1201(f)(1)](https://www.law.cornell.edu/uscode/text/17/1201)

本项目连“circumvent”都没有，§1201(f) 只是双保险。

**（d）EULA 违约。** 见 §4.6。

### 4.3 欧盟

**《计算机程序保护指令》2009/24/EC 第 6 条（Decompilation）**：

> "1. The authorisation of the rightholder shall not be required where reproduction of the code and translation of its form within the meaning of points (a) and (b) of Article 4(1) are indispensable to obtain the information necessary to achieve the interoperability of an independently created computer program with other programs, provided that the following conditions are met: (a) those acts are performed by the licensee or by another person having a right to use a copy of a program…; (b) the information necessary to achieve interoperability has not previously been readily available…; and (c) those acts are confined to the parts of the original program which are necessary in order to achieve interoperability.
> 2. … (c) to be used for the development, production or marketing of a computer program substantially similar in its expression, or for any other act which infringes copyright."
> — [Directive 2009/24/EC, Art. 6](https://publications.europa.eu/resource/celex/32009L0024)

第 6 条是“反编译”的例外，本项目**根本不需要反编译**（黑盒观察），所以适用的是更宽松的层面：观察设备行为、独立实现，不涉及对程序复制件的翻译。第 6(2)(c) 的红线是“不得用于开发/生产/销售在表达上实质相似的计算机程序”——独立实现不落入。

欧盟法院在 *SAS Institute v. World Programming*, C-406/10 (2012) 中认为：程序的功能、编程语言、数据文件格式不受版权保护（**要旨引用，判决原文本环境未抓取**；该判决对“功能不受保护”的立场与本案高度相关）。

### 4.4 中国

**（a）《计算机软件保护条例》第 17 条**（学习/研究例外）：

> 第十七条 为了学习和研究软件内含的设计思想和原理，通过安装、显示、传输或者存储软件等方式使用软件的，可以不经软件著作权人许可，不向其支付报酬。
> — [《计算机软件保护条例》（2013 修订）](https://www.gov.cn/zhengce/zhengceku/2013-02/08/content_5425.htm)

**（b）《计算机软件保护条例》第 6 条**（思想/过程/方法不受保护）：

> 本条例对软件著作权的保护不延及开发软件所用的思想、处理过程、操作方法或者数学概念等。
> — 同上（该条亦见于[国务院公报繁体版](http://big5.www.gov.cn/gate/big5/www.gov.cn/gongbao/content/2011/content_1860736.htm)）

**（c）《著作权法》第 24 条**（合理使用封闭清单）：本项目没有复制索尼作品，严格说不需要落到第 24 条；若发生争议，可主张“为研究/学习”与“不影响正常使用、不损害合法权益”。原文见 [《著作权法》（2020 修正）](https://www.gov.cn/guoqing/2021-10/29/content_5647633.htm)。

**（d）商业秘密反向工程抗辩**：最高法《关于审理侵犯商业秘密民事案件适用法律若干问题的规定》（法释〔2020〕7 号）第 14 条：

> 第十四条 通过自行开发研制或者反向工程获得被诉侵权信息的，人民法院应当认定不属于反不正当竞争法第九条规定的侵犯商业秘密行为。
> 前款所称的反向工程，是指通过技术手段对从公开渠道取得的产品进行拆卸、测绘、分析等而获得该产品的有关技术信息。
> 被诉侵权人以不正当手段获取权利人的商业秘密后，又以反向工程为由主张未侵犯商业秘密的，人民法院不予支持。
> — [最高人民法院法释〔2020〕7 号](https://www.court.gov.cn/fabu/xiangqing/254751.html)

本项目用的是公开渠道购买的相机 + 公开的 USB 观察，不是“不正当手段获取”，落在第 14 条的保护范围内。

**（e）中国法下的风险点**：如果索尼主张“握手序列/协议常量属于商业秘密”，则需证明“不为公众所知悉、有商业价值、采取保密措施”。PC Remote 是对用户公开的功能，协议在 USB 上明文可见，**保密性要件很难成立**；且第 14 条的反向工程抗辩可用。**结论：低风险。**

### 4.5 日本

日本《著作権法》**没有**与欧盟第 6 条对应的明文“为互操作性反编译”例外。最接近的是 2018 年修法新增的第 30 条之四：

> 第三十条の四 著作物は、次に掲げる場合その他の当該著作物に表現された思想又は感情を自ら享受し又は他人に享受させることを目的としない場合には、その必要と認められる限度において、いずれの方法によるかを問わず、利用することができる。ただし、当該著作物の種類及び用途並びに当該利用の態様に照らし著作権者の利益を不当に害することとなる場合は、この限りでない。
> 一 著作物の録音、録画その他の利用に係る技術の開発又は実用化のための試験の用に供する場合
> 二 情報解析……の用に供する場合
> 三 前二号に掲げる場合のほか、著作物の表現についての人の知覚による認識を伴うことなく当該著作物を電子計算機による情報処理の過程における利用その他の利用（プログラムの著作物にあつては、当該著作物の電子計算機における実行を除く。）に供する場合
> — [e-Gov 法令 API，著作権法](https://elaws.e-gov.go.jp/document?lawid=345AC0000000048)

第 30 条之四允许“不以享受作品思想感情为目的”的使用（分析、技术试验等），但明文排除“程序的执行”。**它能否覆盖“为互操作性而反编译”，日本学界/实务仍有争议；本报告未找到最高裁判所明确判例。** 标记：**存疑**。

对本项目而言，**黑盒观察不构成对程序复制件的“利用”**，所以即使日本法没有明文反编译例外，版权风险仍然低；真正的风险是《不正競争防止法》下的商业秘密（同样要求保密措施，PC Remote 公开功能难以满足）。**结论：低风险，但法律依据不如美欧中清晰。**

### 4.6 EULA 违约：理论上有，现实上弱

- 索尼的消费电子软件 EULA 确实含“禁止反向工程”条款。例如 Sony 美国官网的 End User License Agreement 写明：
  > "You agree not to modify, reverse engineer, decompile or disassemble the Sony Software in whole or in part or to use the Sony Software in whole or in part for any purpose other than allowed under this EULA. … You shall not (a) bypass, modify, defeat, or circumvent any of the functions or protections of the Sony Software or any mechanisms operatively linked to the Sony Software."
  > — [Sony End User License Agreement（美国官网）](https://www.sony.com/campaign/SWT/eulas_us/en_us/EULA-UPDID-7713.html)（本环境直接抓取被 403，引文来自官方页面的搜索索引；请以原文复核）
  若作者曾安装 Imaging Edge / Remote Camera Control 并点击接受 EULA，索尼理论上可主张违约；但该 EULA 约束的是“Sony Software”的使用，不是相机硬件本身，也不是“描述协议”的出版物。
- 但：**合同相对性**——索尼只能告接受过 EULA 的相对方；**损害难以证明**——没有 Sony 软件被复制/分发；**条款效力存疑**——美国 *ProCD v. Zeidenberg*, 86 F.3d 1447 (7th Cir. 1996) 认可 shrink-wrap 可执行（**要旨引用**），欧盟/中国/日本对格式条款有公平性审查（中国《民法典》§496–497；欧盟不公平条款规则；日本《消費者契約法》）。
- **实务判断**：索尼对“互操作性反向工程”提起纯合同违约之诉的动机很低；它更可能用 DMCA/商标/平台投诉。**风险：低。**
- 降险：不要在仓库里附 Sony 软件、不要复制 EULA 文本、不要在文档里写“我接受了 XX 协议后反编译”。

### 4.7 小结

| 法域 | 版权 | 反规避 | 商业秘密 | 合同 |
|---|---|---|---|---|
| 美国 | 低（§102(b)、Sega、Google v. Oracle） | 低（无 TPM；§1201(f) 双保险） | 低 | 低 |
| 欧盟 | 低（Art. 6 不需要；独立实现） | 低（无 TPM） | 低 | 低 |
| 中国 | 低（§17、§6、§24） | 低 | 低（法释〔2020〕7 号 §14） | 低 |
| 日本 | 低—中（无明文反编译例外，但黑盒不涉复制） | 低 | 低 | 低 |

---

## 5. 专利

### 5.1 PTP / ISO 15740

- PTP（Picture Transfer Protocol）标准化为 **ISO 15740**（现行版本 ISO 15740:2013）。它是相机与主机之间传输图像的标准协议，ISO 目录页：[ISO 15740:2013](https://www.iso.org/standard/65593.html)（本环境 403，未能读取正文/专利声明）。
- **标准 ≠ 无专利**。ISO 的专利政策要求成员披露必要专利，但是否给予 RAND/RF 许可取决于具体声明；**本报告未检索到 ISO 15740 的专利声明清单，标记“无法核实”。**
- 时间因素：PTP 标准化于 2005 年前后，基础专利多已进入或接近 20 年期限；但这只是粗略判断，不构成 FTO 结论。

### 5.2 索尼 PTP 扩展 / PC Remote / 实时取景

- 这些是索尼的**私有扩展**（`0x9201`/`0x9202`/`0x9209` 等），没有公开标准文档；理论上可能存在覆盖“通过 PTP 扩展控制相机/取景”的专利。
- 本报告用 Google Patents 做了有限关键词检索（`"picture transfer protocol"` + assignee:Sony；`"PTP" "still image"` + Sony；`"remote control" camera "live view"` + Sony），**未发现直接针对该握手/取景流程的索尼专利**；命中的结果多为图像存储、无人机、游戏等无关主题。检索结果可复现：[Google Patents 查询](https://patents.google.com/?q=%22picture+transfer+protocol%22&assignee=Sony)。
- **这不是 FTO（自由实施）结论。** 关键词检索覆盖不了全部同族/外文/未公开申请；正确说法是：**没有公开证据表明存在被主张的专利，风险未知但偏低。**

### 5.3 标准必要专利（SEP）与 RAND

- 若某专利被认定为 ISO 15740 的 SEP，权利人通常对标准实施者负有 RAND 承诺；但 RAND 是**合同义务**（对标准组织/实施者），不是“免费许可”，且承诺范围、费率、互惠条件需看具体声明。
- 本项目是**免费、非商业**的互操作实现；即使存在 SEP，现实中被主张的概率也低（许可谈判成本 > 收益）。
- **结论：低风险、不可量化；若未来收费/商业化，先做专业 FTO。**

---

## 6. 著作权：`PROTOCOL.md` 与“清洁室”问题

### 6.1 `PROTOCOL.md` 会是衍生作品吗？

**大概率不会。** 理由：

1. **事实与操作方法不受保护**：17 U.S.C. §102(b)；中国《软件条例》第 6 条；CJEU *SAS* 对功能/格式的立场。协议常量、握手顺序、事件码是“操作方法/系统”，不是表达。
2. **独立描述**：`PROTOCOL.md` 是本项目自己组织的观察记录，不是索尼文档的翻译/摘录。**只要没有复制索尼手册/代码的文字与结构**，就不构成衍生作品。
3. **`Sony PTP Extensions` 字符串**：这是设备在 `0x1001` 回复中返回的事实性字符串，属于“事实”，不是创作性表达；在代码里作为常量匹配，是功能性使用。
4. **风险点**：如果 `PROTOCOL.md` 大段照抄了索尼官方文档的表格/措辞，或复制了反编译产物的注释，风险会上升。当前文本看起来是独立组织（有实测数据、有“实测 1.5 s 可用”这类本项目观察），**低风险**。

### 6.2 “看过反编译产物”的污染风险

这是本项目**唯一需要作者自己回答的事实问题**。法律上的框架：

- *Sega*/*Connectix* 允许“为互操作性”的中间复制，但**最终产品不得包含受保护的表达**；如果最终代码是独立编写的，即使曾经看过反编译结果，也不当然侵权。
- 但“看过”会增加**举证困难**：索尼可主张“接触 + 实质相似”。若代码与索尼实现存在结构性相似（变量命名、函数拆分、注释、错误处理顺序），风险显著上升。
- **中国法**：`软件条例` 第 17 条允许“学习/研究”使用软件，但**不允许把研究结果用于复制表达**；法释〔2020〕7 号第 14 条保护反向工程获取的信息，但“以不正当手段获取”除外。

**降险建议（如果作者确实看过反编译产物）：**

1. 做一次**代码相似性自查**：与任何反编译产物比对命名、结构、注释、常量表；有相似就重写。
2. 保留**开发过程证据**：USB 抓包文件、时间线、独立实现的提交历史、设计笔记；证明“黑盒观察 → 独立实现”。
3. 在仓库加一个简短的 `docs/CLEANROOM.md`（不必公开细节）：声明未使用索尼代码、协议知识来源、review 记录。
4. **不要把反编译产物、索尼代码片段、注释贴进 issue/PR/文档**（AGENTS.md 已有此护栏，继续保持）。
5. 如果作者**确实复制过**任何索尼代码/注释，应立刻重写并删除历史（包括 git 历史），并咨询律师——这属于 C 级。

**结论**：当前仓库文本支持“黑盒、独立”的叙事；**只要事实为真，风险低**。若事实不符，风险从低跳到高，且不是靠免责声明能解决的。

---

## 7. 产品责任与免责声明

### 7.1 失效模式与损害类型

- 已知故障：相机锁死（事件还在发、命令全 `-1`），需拔插 USB，严重时拔电池；不会损坏 SD 卡上的照片（照片在相机卡里）。
- 损害类型：**财产损害**（相机需要恢复、极端的硬件/固件异常）+ **时间损失**；**没有人身伤害**。
- 这一点很重要：产品责任法对“人身伤害”最严，对“纯经济损失/财产损害”通常较轻，且可通过警告、非商业性、无销售弱化。

### 7.2 美国

- **UCC 担保**：MIT 的 “AS IS”“NO WARRANTY” 是担保排除条款；UCC §2-316 要求排除默示担保须使用特定措辞（merchantability）且醒目（[UCC §2-316](https://www.law.cornell.edu/ucc/2/2-316)）。**但**：本项目免费分发，是否构成 UCC 意义上的“sale”存疑；无对价时默示担保更难成立。
- **侵权**：若相机损坏，可主张过失/严格产品责任；但需证明缺陷、因果、损害。免费 + 显著警告 + 可恢复的设计（“清理”按钮、完成传输再关闭）会显著削弱过失认定。
- **免责声明的边界**：美国法下，对**人身伤害**的免责通常无效；对**财产损害**，免责条款在部分州可执行、部分州受公共政策限制。MIT 的免责是“不担保”，不是“不负责”，不能当然排除侵权责任。
- **结论**：低风险；警告与恢复指引是最有效的降险，而不是免责声明本身。

### 7.3 欧盟：PLD 2024/2853 与 CRA

**（a）产品责任指令 (EU) 2024/2853**（2026-12-09 起适用；今天 2026-12-14，已生效）：

> "Article 2 Scope … 2. This Directive does not apply to free and open-source software that is developed or supplied outside the course of a commercial activity."
> — [(EU) 2024/2853, Art. 2(2)](https://publications.europa.eu/resource/celex/32024L2853)

Recital 14 进一步说明：免费开源软件“so developed or supplied are by definition not placed on the market”；在开放仓库提供**不**视为投放市场，**除非**该提供发生在商业活动中（"Providing such software on open repositories should not be considered as making it available on the market, unless that occurs in the course of a commercial activity."）。

**结论**：本项目免费、非商业、无营收、无付费支持 → **PLD 不适用**。这是很强的一道屏障。

但要注意两点：

1. **如果将来收费/接受超额捐赠/卖支持**，可能被认定为“commercial activity”，PLD 就可能适用。PLD 第 15 条明确：**责任不得由合同条款排除**：
   > "Member States shall ensure that the liability of an economic operator pursuant to this Directive is not, in relation to the injured person, limited or excluded by a contractual provision or by national law."
   > — [(EU) 2024/2853, Art. 15](https://publications.europa.eu/resource/celex/32024L2853)
   也就是说，**一旦落入 PLD，MIT 免责声明对第三方受害者无效**。
2. PLD 第 6 条把“对财产的损害/毁坏”纳入赔偿（除缺陷产品本身、专业用途财产），相机属于“其他财产”，理论上可赔。**所以“免费/非商业”是这道防线的前提，不能丢。**

**（b）网络韧性法案 (EU) 2024/2847（CRA）**：

> "Article 2 Scope 1. This Regulation applies to products with digital elements made available on the market, the intended purpose or reasonably foreseeable use of which includes a direct or indirect logical or physical data connection to a device or network."
> — [(EU) 2024/2847, Art. 2(1)](https://publications.europa.eu/resource/celex/32024R2847)

本 App 通过 USB 连相机，**有物理数据连接**，形式上像“产品”。但 CRA 的触发点是“made available on the market … in the course of a commercial activity”：

> "This Regulation applies to economic operators only in relation to products with digital elements made available on the market, hence supplied for distribution or use on the Union market in the course of a commercial activity. … the provision of products with digital elements qualifying as free and open-source software that are not monetised by their manufacturers should not be considered to be a commercial activity."
> — [(EU) 2024/2847, Recital 15](https://publications.europa.eu/resource/celex/32024R2847)

**结论**：免费、不变现的 GitHub 发布 → **CRA 不适用**。作者是个人，也不是 CRA 第 3(14) 条意义上的“open-source software steward”（该身份要求“系统、持续地支持面向商业活动的 FOSS”）。**若将来商业化，CRA 会带来 CE 标记、漏洞处理、技术文档等义务，届时需合规。**

### 7.4 中国

- **《民法典》第 1202 条**：> "因产品存在缺陷造成他人损害的，生产者应当承担侵权责任。"（[《民法典》](https://www.beijing.gov.cn/zhengce/zhengcefagui/202006/t20200602_1913330.html)）
- **《产品质量法》第 2 条**：> "本法所称产品是指经过加工、制作，用于销售的产品。"（[市场监管总局转载](https://scjg.henan.gov.cn/2021/09-18/2315395.html)）**免费分发、非用于销售**的 App，是否属于“产品”存在争议；主流解释偏向“用于销售”的有形产品，软件本身是否纳入尚有争论。
- **《消费者权益保护法》**：适用对象是“经营者”向消费者提供商品/服务；个人免费开源项目通常不构成“经营者”。
- **免责条款的边界**：《民法典》第 506 条：> "合同中的下列免责条款无效：（一）造成对方人身损害的；（二）因故意或者重大过失造成对方财产损失的。"（同上）所以 MIT 的 “AS IS” **不能**排除故意/重大过失造成的财产损失。
- **过错责任**（第 1165 条）仍可能适用，但需证明过错、因果、损害；显著警告 + 恢复指引 + 不写相机状态，能有效降低过错认定。
- **结论**：低风险；免费、非经营者、无销售是关键事实。

### 7.5 日本

- **《製造物責任法》第 2 条**：> "この法律において「製造物」とは、製造又は加工された動産をいう。"（[e-Gov](https://elaws.e-gov.go.jp/document?lawid=406AC0000000085)）软件通常不被视为“動産”，PL 法适用存疑；即使适用，也需缺陷、因果、损害。
- **《民法》第 709 条**（过失侵权）仍可能适用；警告与恢复指引可降低过失。
- **结论**：极低风险。

### 7.6 MIT 免责声明能做什么、不能做什么

| 能做 | 不能做 |
|---|---|
| 明确“不提供担保”，降低“合理期待” | 不能排除人身伤害责任 |
| 作为“已警告”的证据，削弱过失 | 不能排除故意/重大过失的财产损害（中国 §506） |
| 在 US/EU 商业链中作为合同条款（对直接相对方） | 不能约束未接受条款的第三方受害者 |
| 表明非商业、非官方 | 不能把“商标侵权”变成“不侵权” |

**最有效的降险不是改免责声明，而是：**

1. 保持免费、非商业、不变现（PLD/CRA/消保法的分界线）；
2. 显著警告（已有：“可能导致相机需要拔插 USB 或拔电池才能恢复。无任何担保。”）；
3. 提供恢复路径（“清理”按钮、完成传输再关闭、文档里的恢复步骤）；
4. **不实现修改相机状态的功能**（AGENTS.md 已有硬性护栏）；
5. 出问题时积极回应 issue，不推诿——这在过错认定上是加分项。

---

## 8. 平台规则：GitHub ToS / AUP / DMCA

### 8.1 适用条款

- **ToS §C**：使用 GitHub 不得违反法律，包括版权/商标法、出口管制；违反 AUP 可被移除内容或终止账户（§D.2、§M.3）。原文：[GitHub Terms of Service](https://docs.github.com/en/site-policy/github-terms/github-terms-of-service)。
- **AUP §3**：禁止“infringes any proprietary right of any party, including patent, trademark, trade secret, copyright…”。原文：[GitHub Acceptable Use Policies](https://docs.github.com/en/site-policy/acceptable-use-policies/github-acceptable-use-policies)。这是索尼投诉时最可能引用的条款。
- **Trademark Policy**：只处理**注册**商标；明确考虑 nominative/fair use；对“明显意图误导”才 suspend，对“看起来混淆但非故意”给整改机会，甚至可能把用户名转给商标权人。原文：[GitHub Trademark Policy](https://docs.github.com/en/site-policy/content-removal-policies/github-trademark-policy)。**这意味着：改名/改图标可以解决大部分平台层面的商标投诉。**

### 8.2 DMCA 流程与作者的程序性权利

GitHub 的 DMCA 流程（[DMCA Takedown Policy](https://docs.github.com/en/site-policy/content-removal-policies/dmca-takedown-policy)）：

1. 权利人发通知 → GitHub 审核形式要件；
2. 若主张**整个仓库**侵权，直接禁用；否则给作者约 **1 个工作日**删除/修改被点名的内容；
3. 作者修改 → 权利人确认/撤回；沉默超过两周视为默示撤回；
4. 作者可发**反通知（counter-notice）**；GitHub 转给权利人；
5. 权利人若不在 **10–14 天**内提起诉讼并提交法院命令，GitHub 恢复内容。

**§512(f) 滥诉反制**：

> "Any person who knowingly materially misrepresents under this section—(1) that material or activity is infringing … shall be liable for any damages, including costs and attorneys' fees, incurred by the alleged infringer…"
> — [17 U.S.C. §512(f)](https://www.law.cornell.edu/uscode/text/17/512)

第九巡回法院在 *Lenz v. Universal Music Corp.*, 801 F.3d 1126 (9th Cir. 2015) 明确：版权人在发通知前**必须考虑合理使用**，否则可能构成“knowingly materially misrepresent”；原告可获名义赔偿。

> "the DMCA requires copyright holders to consider fair use before sending a takedown notification"
> — [Lenz v. Universal Music Corp., 801 F.3d 1126 (9th Cir. 2015)](https://cdn.ca9.uscourts.gov/datastore/opinions/2015/09/14/13-16106.pdf)

**实务含义**：如果索尼对 `PROTOCOL.md` 发 DMCA，主张“衍生作品”，作者有相当强的反通知理由（事实/操作方法不受保护、独立描述、合理使用）；但反通知需要同意美国法院管辖等程序条件，且会暴露身份信息——这是需要权衡的。

### 8.3 GitHub 对“规避技术保护措施”类仓库的处理

GitHub 对 §1201 类投诉有**专门审查**：

> "GitHub requires claimants to provide detailed information about these claims, and we undertake a more extensive review. … In the case of a circumvention claim, the notice to GitHub must include detailed statements that describe: 1. What the technical measures are; 2. How they effectively control access to the copyrighted material; and 3. How the accused project is designed to circumvent their previously described technological protection measures."
> — [GitHub DMCA Policy, §C](https://docs.github.com/en/site-policy/content-removal-policies/dmca-takedown-policy)

并且：

> "In cases where we are unable to determine whether a claim is valid, we will err on the side of the developer, and leave the content up. … we will not disable a repository based on a claim of circumvention technology without attempting to contact a repository owner to give them a chance to respond or make changes first."

GitHub 还提供 **Developer Defense Fund** 的独立法律咨询转介。**这对本项目是有利的平台环境**：只要仓库里没有“绕过加密/授权”的代码，§1201 投诉很难成立。

### 8.4 索尼在 GitHub 上的 DMCA 记录（实证）

用 GitHub API 拉取公开的 [github/dmca](https://github.com/github/dmca) 仓库文件树（22,892 个路径），文件名含 “sony” 的共 **21 条**，分布：

- **2011 年 6 条**（PS3/Geohot 时期，含 1 条 **counter-notice**：`2011/2011-02-03-sony-counternotice.markdown`）；
- 2014、2017、2018、2019、2020、2023、2024、2025、2026 各若干条（个别文件名是 Sony Pictures、Sony/Fox 或 NeoSonyx 等近似/关联名称）；
- 2026-04-08 一条是 **Sony Pictures**（MarkScan 代理）针对影视内容；
- 对 21 条通知正文做全文关键词检索：**没有**出现 `camera`、`PTP`、`PlayMemories`、`Imaging Edge`、`ILCE` 等相机相关词；内容集中在 PS3 破解、影视盗版、固件/密钥类。

**解读（谨慎）**：这不能证明索尼“不会”投诉相机项目（公开 DMCA 库只是 GitHub 收到并公布的通知，可能不完整；且通知针对的是具体仓库，不是“某类技术”）；但它说明：索尼确实会用 GitHub DMCA 流程，且历史投诉集中在 **PS3 破解/影视内容**，不是相机互操作。**现实概率：低，但不是零。**

### 8.4.1 索尼 DMCA 全量清单（GitHub 公开库，21 个文件）

GitHub 的 [github/dmca](https://github.com/github/dmca) 只收录**版权**通知，不含商标投诉；因此这份清单不能用来判断“索尼会不会就 α 图标发商标投诉”。它只能回答：索尼在 GitHub 上实际发过哪些版权/DMCA 通知。

21 个文件名含 “sony” 的文件中：

- **19 个**是索尼相关实体发出/授权的通知；
- **1 个**是用户对 2011-02-03 通知的 counter-notice（不是索尼发的）；
- **1 个**是 Neosonyx（与索尼无关，只是名字里有 sony）。

19 个通知按主题分四类：

| 类别 | 数量 | 年份 | 代表目标 | 主张 |
|---|---|---|---|---|
| PlayStation 破解/密钥/固件 | 9 | 2011（5）、2017（2）、2020、2023 | `ps3keys`、`fail0verflow`（一次点名 1,160 个仓库）、DualShock 4 固件、`PS4-HEN`、Bloodborne 密钥 | 版权 + §1201（2011、2020） |
| 影视盗版 | 5 | 2014、2023、2024（2）、2026 | XBMC/Kodi 插件、ProtoIPTV、RTS TV、Aniyomi 扩展、盗版 APK | 版权 |
| 索尼 proprietary 源码/网站泄露 | 5 | 2018（2）、2019、2020（2） | `newsisAP`、Sony China 商城、`vinetoolkit`、`Aerospike` | 版权/商业秘密 |
| 无关 | 1 | 2025 | Wolfteam 私服（Neosonyx） | 版权 |

**逐条（按时间）**：

| 日期 | 发出方 | 目标 | 内容 | 类型 |
|---|---|---|---|---|
| 2011-01-27 | SCEA | `kakaroto/ps3keys` 等 6 个仓库 | PS3 custom firmware / 密钥 | §1201 |
| 2011-01-31 | SCEA | `xPreatorianx/ps3publictools` | PS3 custom firmware | §1201 |
| 2011-02-03 | SCEA | 1,160 个仓库（1,159 个 `fail0verflow` fork + `SCEkrit`） | PS3 破解代码/密钥 | §1201 |
| 2011-02-03 | （用户） | `hermesEOL/fail0verflow` | counter-notice，抗辩不侵权 | — |
| 2011-06-07 | SCEA | `SonyPS3/scedev` | 专有代码/固件 + 商业秘密 | 版权/商业秘密 |
| 2011-06-21 | SCEA | `jimmikaelkael/ps3mca-tool` | PS3 工具 + 商业秘密 | 版权/商业秘密 |
| 2014-09-24 | Sony Pictures + Fox/DreamWorks/NFL/WWE/NDTV | 7 个 XBMC/Kodi 插件仓库 | 影视盗版流 | 版权 |
| 2017-01-12 | SIE | `ds4user/ds4` | DualShock 4 手柄固件 | 版权 |
| 2017-01-19 | SIE | `gasgas4/ds4` 等 5 个 fork | DualShock 4 固件 | 版权 |
| 2018-11-27 | 索尼 AP 的供应商 | `liyq1406/newsisAP` | 专有项目源码 | 版权 |
| 2018-11-29 | 同上 | `zhanght86/newsisAP` | 同上（fork） | 版权 |
| 2019-06-14 | 索尼中国 | `schao1995/sony` | Sony China 商城源码 | 版权 |
| 2020-04-07 | Sony Corporation / REACT | `yanboq/vinetoolkit` | 专有源码 | 版权 |
| 2020-04-07 | Sony Corporation / REACT | `pradeepmandava/Aerospike` | 专有源码 | 版权 |
| 2020-07-30 | SIEE / REACT | `andreesito69/PS4-HEN` | PS4 游戏种子 + 固件规避 | 版权 + §1201 |
| 2023-10-11 | Sony Pictures / MarkScan | `donkybong/canales-USA` | ProtoIPTV 盗播 | 版权 |
| 2023-11-29 | SIE | `D4rkMoons/CuS4-03173-Bl00dBorn` | Bloodborne 访问密钥/ROM 数据 | 版权 |
| 2024-02-07 | Sony Pictures Networks / MarkScan | `cfft3.hkieca.com`（RTS TV App） | SonyLiv 盗播 | 版权 |
| 2024-06-11 | Sony Pictures / MarkScan | `aniyomiorg/aniyomi-extensions` | 动漫盗版扩展 APK | 版权 |
| 2025-03-10 | Neosonyx | `Dimarn/WolfteamRE` | Wolfteam 私服（与索尼无关） | 版权 |
| 2026-04-08 | Sony Pictures / MarkScan | `flashback09175914/testapk` | 盗版影视 APK | 版权 |

**关键结论**：

- **没有一条**涉及相机、PTP、PC Remote、Imaging Edge、ILCE、α 或相机固件。所有 “firmware” 都是 PS3/PS4 主机或 DualShock 手柄。
- 索尼最激进的一次是 2011 年 PS3 破解：针对 `ps3keys`、`fail0verflow` 等，一次点名 1,160 个 fork，明确援引 §1201 “circumvention device”。这与本项目（无密钥、无 TPM、无破解）不是同一类事实。
- 2011 年有 1 条 counter-notice，说明被点名者可以反通知；公开文件不记录结果。
- 2014 年的通知是索尼影业 + Fox + DreamWorks + NFL + WWE + NDTV 的联合通知，不是索尼单独发。
- 2023 年后索尼影业的通知基本由 MarkScan 代理，目标是 IPTV/盗版 App/扩展，不是硬件互操作。

**对本案的意义**：这份清单支持“索尼不会因为相机协议逆向而发 DMCA”的判断；它**不能**支持“索尼不会因为 α 图标发商标投诉”——后者根本不进 DMCA 库。两者要分开看。

### 8.5 应对预案（建议写进 `docs/`，不必公开细节）

1. 收到 DMCA：先读通知，判断是否点名了具体文件；在 1 个工作日内删除/修改被点名内容（保留其余），并书面告知 GitHub。
2. 若认为错误：准备反通知（说明不侵权/合理使用/事实性），评估是否愿意接受美国法院管辖。
3. 同时准备**事实包**：USB 抓包、独立实现记录、无 Sony 代码的检索结果、`PROTOCOL.md` 的写作来源。
4. 收到商标投诉：优先改名/改图标（成本最低），不要在平台上硬扛。
5. 不要在 issue/PR 里贴 Sony 代码、密钥、反编译片段——这会自毁抗辩。

---

## 9. 中国法下的发布合规

### 9.1 App 备案（工信部）

- 依据：《工业和信息化部关于开展移动互联网应用程序备案工作的通知》（工信部信管〔2023〕105 号）。[工信部解读](https://www.miit.gov.cn/jgsj/xgj/hlwgl/art/2023/art_564bf0759d7e41d5b4aa8ce4996b9e84.html)。
- 机制：APP 主办者通过**网络接入服务提供者**或**应用分发平台**，向住所地通信管理局提交备案；备案信息包括实名、网络资源、业务等。
- **对本项目**：App **无 INTERNET 权限**、不提供互联网信息服务、不经国内应用商店/接入商分发，**没有备案的触发点，也没有提交渠道**。这不等于“豁免”，而是“制度不适用”。
- **如果以后上架国内商店**：需要 APP 备案（由商店/接入商提交）、ICP/公安联网备案（若联网）、软件著作权登记（商店常要求）、隐私政策、开发者实名、应用商店审核；若收集个人信息还需安全评估/合规审计；若涉及生成式 AI 还需算法/大模型备案。**当前架构（无联网、无收集）把这些都挡在门外，这是优点，不要轻易破坏。**

### 9.2 网络安全法 / 数据安全法 / 个人信息保护法

- **《网络安全法》第 2 条**（2025 修正，2026-01-01 施行）：> "在中华人民共和国境内建设、运营、维护和使用网络，以及网络安全的监督管理，适用本法。"（[转载](https://legal.gmw.cn/2025-12/29/content_38506050.htm)）本 App **不建设、不运营网络**，不适用。
- **《数据安全法》**：规范“数据处理活动”；本 App 只在本地读写用户自己的照片，不上传、不汇聚、不对外提供，作者也不是数据处理者。**风险极低。**
- **《个人信息保护法》第 72 条**：> "自然人因个人或者家庭事务处理个人信息的，不适用本法。"（[中国人大网](http://npc.gov.cn/npc/c2/c30834/202108/t20210820_313088.html)）用户在自己的手机上处理自己的照片，属于个人/家庭事务；作者不收集任何个人信息。**不适用。**
- **《生成式人工智能服务管理暂行办法》第 2 条**：仅适用于“向境内公众提供生成式人工智能服务”；本 App 无 AI/无生成。**不适用。**（[原文](https://www.gov.cn/zhengce/202311/content_6917778.htm)）

### 9.3 其他

- **未成年人保护/算法推荐/深度合成**：均不涉及。
- **广告法**：无广告。
- **测绘/地理信息**：无定位。
- **海关/税务**：免费分发，无营收，不涉及。
- **注意**：GitHub 在中国大陆的可访问性不稳定，这不是法律合规问题，但会影响“国内用户能否下载”的现实预期。

---

## 10. 出口管制与制裁

- **美国 EAR**：加密/信息安全功能由 **ECCN Category 5 Part 2**（5A002/5D002/5E002）管理；本 App **不含任何加密、认证、密钥交换**（PTP 明文），不属于 Cat. 5 Pt. 2。USB/PTP 协议实现也不在 CCL 的其他类别中。
- **公开可用（publicly available）**：EAR §734.7 对“已公开”的软件有豁免；本仓库公开源码，进一步降低风险。
- **中国《出口管制法》/《商用密码法》**：无管制物项、无商用密码，不触发。
- **GitHub ToS**：要求遵守美国出口管制/制裁；本项目不涉及受制裁国家/实体/最终用途。
- **结论：不触及出口管制。** 这是可以明确确认的“否”。

---

## 11. 开源许可、字体与构建产物

### 11.1 MIT 是否足够

- **MIT 足够**用于代码许可；它允许商用、修改、再分发，要求保留版权声明与许可声明。
- **但 MIT 不授予商标权**：不能因为 MIT 就认为“可以用 A6300/α6300”。建议在 README 加一句：“本项目代码以 MIT 许可；Sony/α/ILCE-6300 等商标归其权利人，本许可不授予任何商标使用权。”
- **APK 合规缺口（已核实目录结构）**：MIT 要求 “The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.” 当前 APK 内**没有** `assets/LICENSE`，也没有“开源许可”页面；分发 APK 时很可能未附带 MIT 声明，**存在不符合 MIT 条件的风险**。修复：把 `LICENSE` 放进 `assets/`，或在“关于”页加“开源许可”入口显示 MIT 全文与版权行。**这是最容易修、也最应该修的一处。**

### 11.2 字体

- **没有打包任何字体**：`Theme.java` 用的是 `Typeface.create("sans-serif"/"serif"/"monospace"/"casual")`，即**设备系统字体**；`app/res` 下无 `font/` 目录。
- 因此**不存在字体再分发许可问题**；不同设备上 `casual` 的具体字形可能不同，这是视觉一致性问题，不是法律问题。
- 如果将来要打包字体（例如固定手写体），必须确认该字体的许可（OFL/Apache/商用授权），并在 APK 内附许可文本。

### 11.3 图标与手写扫描件

- `handwriting.png` 由 CTO 手写，仓库声明“不包含任何第三方资产”（ADR-0009）。
- **需要确认**：CTO 是否同意以 MIT 许可贡献该扫描件？如果 CTO 是独立第三方，建议加一份简短的贡献者许可声明（或在 README 注明“brand assets © CTO, licensed under MIT”）。当前 LICENSE 的版权行是 “A6300 Companion contributors”，可以覆盖，但最好有明确同意记录。
- 图标重做后，旧扫描件可保留为设计史料，但不要用于出包。

### 11.4 aapt2 / Android SDK / 构建产物

- `aapt2`、`d8`、`zipalign`、`apksigner` 来自 Android SDK build-tools；AOSP 部分以 **Apache-2.0** 发布。**构建工具不随 APK 分发**，不产生再分发义务。
- APK 内只有本项目代码 + 资源 + 系统 API 调用；**不包含 Android SDK 代码**，不触发 SDK 许可的再分发条款。
- 构建脚本要求本机安装 SDK；这是“使用”不是“分发”。
- **签名密钥不入库**（README 明确），good practice。
- **Android 商标**：不要在 App 名/图标中使用 “Android” 作为品牌；描述性说“for Android”通常可以，但 Google 的品牌指南本环境未能核实，标记**存疑**。本项目未使用 “Android” 作为名称，风险低。

---

## 12. 索尼执法历史与现实概率

### 12.1 已知案件/事件

| 事件 | 性质 | 结果/意义 |
|---|---|---|
| *Sega v. Accolade* (9th Cir. 1992) | 世嘉诉第三方游戏商 | 为互操作反汇编可构成合理使用；**不是索尼**，但是同类问题的基准判例 |
| *Sony v. Connectix* (9th Cir. 2000) | 索尼诉模拟器开发商 | 中间复制 BIOS 属合理使用，初步禁令被撤销；**索尼在互操作案中败诉** |
| *Sony v. Hotz* (N.D. Cal. 2011) | 索尼诉 PS3 破解者 | 主张 DMCA §1201、CFAA、EULA 违约；2011-04 和解，Hotz 接受永久禁令，承诺不再逆向/规避索尼产品（[Wired 报道](https://www.wired.com/2011/04/sony-settles-ps3-lawsuit/)，二手来源；判决 PDF 本环境未抓取） |
| OpenMemories / PMCA 生态 | 第三方相机 App（逆向 PMCA） | 项目已公开多年，至今在 GitHub 可见（[repo](https://github.com/ma1co/OpenMemories-Tweak)）；未见公开的索尼诉讼/DMCA 记录（**“未见”不等于“没有”**） |
| 索尼官方 PC Remote | 官方功能 | 索尼帮助指南明确记载 `USB Connection → PC Remote` 用于 Remote Camera Control（[官方帮助](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000808677.html)）——**说明“主机读相机”是索尼设计内的用法** |
| GitHub DMCA 记录 | 平台投诉 | 21 条 Sony 相关通知，集中在 PS3/影视，无相机协议条目（见 §8.4） |

### 12.2 同类项目的实际存活情况（重要的反面证据）

“很多第三方框架也没按这个做”是对的，而且可以核验。公开的索尼相机逆向项目里，规模最大的几个至今都还在：

| 项目 | 起始 | 规模（2026-12-14） | 做法 | 现状 |
|---|---|---|---|---|
| [ma1co/Sony-PMCA-RE](https://github.com/ma1co/Sony-PMCA-RE) | 2015-05 | 3,186 stars | 仓库名直接含 `Sony`；README 讲 PMCA、固件 dump、装第三方 App | 仍公开；未见公开的索尼诉讼/DMCA |
| [ma1co/OpenMemories-Tweak](https://github.com/ma1co/OpenMemories-Tweak) | 2016-04 | 1,485 stars | 直接改相机设置、开 telnet/adb | 仍公开 |
| [ma1co/OpenMemories-Framework](https://github.com/ma1co/OpenMemories-Framework) | 2016-03 | 286 stars | 给索尼相机写 Android App 的框架 | 仍公开 |
| libgphoto2 / gphoto2 | 2000 年代 | 大型 | 支持 Sony PTP | 仍公开、被广泛分发 |

这些项目比本项目**更具侵入性**（dump 固件、装自定义 App、开 telnet），却长期没有公开的执法记录。这说明：

- 索尼对“开发者向的相机逆向工具”实际容忍度很高；
- 仅用 `Sony`/`PMCA` 描述“兼容/逆向对象”，通常不足以触发行动；
- 本项目被立刻追究的**现实概率**，应显著低于“法律上存在请求权”的直觉。

但这条证据有三个边界，不能直接推出“本项目怎么做都行”：

1. **幸存者偏差**：我们看到的是活下来的项目；被 C&D 后悄悄改名/删除的项目不会留在搜索结果里。
2. **使用方式不同**：PMCA-RE/OpenMemories 是在 **repo 名、README、工具名**里用 `Sony`/`PMCA` 作描述，不是把 **α 商标做成一个消费级 App 的桌面图标**。前者更接近指示性使用；后者是“标识来源”，也是品牌团队最敏感的一类使用。
3. **容忍不是许可**：商标权人可以选择性执法；今天不追究，不等于明天不追究；项目越出圈，被注意到的概率越高。

**结论**：这些先例把“被追究的概率”往下拉，但没有把“图标的法律风险”变成零。它们支持“可以发布”，不支持“α 图标因此就安全”。

### 12.3 现实概率判断

- **被刑事追究**：几乎不可能（无破解保护、无盗版、无商业规模）。
- **被民事起诉**：低。索尼的诉讼对象通常是“破解 copy protection / 泄露密钥 / 大规模盗版”，不是“互操作工具”。Connectix 案还输了。
- **被发 C&D/平台投诉**：**低—中**（研究判断，约 5–15%），且**主要驱动是商标（名称/图标）而非协议**。这是最现实的触发点，但同类项目十年的存活记录说明它并不高。
- **被 GitHub 下架**：低；若发生，最可能是商标投诉或 DMCA，而不是 §1201。
- **被用户索赔**：极低；相机锁死是可恢复的，且已警告。

**一句话**：法律上最站得住的是“协议实现”，最站不住的是“名字和图标”。但“最站不住”不等于“很可能被追究”——同类项目活了十年；改图标是成本最低的保险，不是发布的前提。

---

## 13. 发布前 checklist

### 必须做（发布前，低成本、直接降险）

- [ ] **改图标**：出包图标不含 `α`、不含 `6300`；`ic_launcher_*` 与 `brand_*` 重新生成；App 内 `brand_alpha` 一并替换。
- [ ] **APK 内补 MIT**：`assets/LICENSE` 或“关于 → 开源许可”页面，含版权行与 MIT 全文。
- [ ] **商标归属句**：README 与“关于”页加 “Sony、α、ILCE-6300 是 Sony Corporation 的商标或注册商标；本应用与 Sony 无关联，未获授权或背书。”
- [ ] **保留现有警告**：“可能导致相机需要拔插 USB 或拔电池才能恢复。无任何担保。”不要弱化。
- [ ] **确认仓库无 Sony 二进制/固件/密钥/反编译产物**：再跑一次全仓库检索（含 git 历史）。
- [ ] **确认 `PROTOCOL.md` 为独立描述**：没有大段照抄索尼文档；保留“黑盒观测”的来源说明。

### 建议做（按风险偏好，不是发布前提）

- [ ] **App 显示名加 `Unofficial`**：`A6300 Companion (Unofficial)`；或改中性名，副标题用 `for Sony ILCE-6300`。
- [ ] **仓库名/README 标题**：可保留 `a6300-companion`（描述性）；若改名，与显示名一致。
- [ ] **副标题/说明**：用 `Unofficial companion for Sony ILCE-6300` 这类指示性表述。
- [ ] `docs/CLEANROOM.md`：记录黑盒来源、独立实现、代码审查（不必公开细节）。
- [ ] 代码相似性自查：与任何反编译产物比对命名/结构/注释。
- [ ] README 加“非官方/无关联”到首屏可见位置（现在已有，保持）。
- [ ] 加 `SECURITY.md`/issue 模板：提醒用户不要贴 Sony 代码/密钥。
- [ ] 版本说明里写清“不修改相机状态、不实现遥控快门”。
- [ ] 保留 USB 抓包与测试记录（作为“黑盒”证据）。

### 如果打算商业化/上架商店（届时）

- [ ] 商标检索 + 改名（彻底去 Sony 型号）。
- [ ] 专利 FTO。
- [ ] EU：PLD/CRA 合规评估（CE、漏洞处理、技术文档）。
- [ ] 中国：App 备案、软著、隐私政策、商店审核；若收集个人信息做安全评估。
- [ ] 美国：UCC/侵权审查、EULA/ToS、出口管制复核。
- [ ] 购买责任保险（如可行）。

---

## 14. 什么情况下必须找律师

1. **收到索尼的律师函/C&D/DMCA/商标投诉**——不要自行回复，尤其是承认“反向工程”或“看过反编译代码”。
2. **作者确实看过/复制过索尼反编译代码**，或仓库历史里存在过——这是清洁室污染的高风险事实，需要证据保全与重写方案。
3. **计划收费、接受大额捐赠、卖支持、上架 Google Play/国内商店**——PLD/CRA/消保法/备案的门槛会变。
4. **发生相机损坏索赔**，或有人在 issue 里主张损失。
5. **收到专利主张**（即使你认为无效）——专利诉讼的应对窗口很短。
6. **想对索尼提起确认不侵权/反诉 §512(f)**——需要美国律师。
7. **跨境发布（欧盟/美国）且涉及消费者合同**——格式条款、管辖、消费者保护需要本地法意见。
8. **任何你打算“赌一把”的决定**——先花一小时咨询，通常比事后便宜。

---

## 15. 来源清单

### 美国

- [15 U.S.C. §1115](https://www.law.cornell.edu/uscode/text/15/1115)（商标注册的抗辩，含描述性合理使用）
- [17 U.S.C. §1201](https://www.law.cornell.edu/uscode/text/17/1201)（反规避；§1201(f) 反向工程例外）
- [17 U.S.C. §512](https://www.law.cornell.edu/uscode/text/17/512)（§512(f) 滥诉）
- [New Kids on the Block v. News America Publishing, 971 F.2d 302 (9th Cir. 1992)](https://law.resource.org/pub/us/case/reporter/F2/971/971.F2d.302.90-56258.90-56219.html)
- [Sega Enterprises v. Accolade, 977 F.2d 1510 (9th Cir. 1992)](https://law.resource.org/pub/us/case/reporter/F2/977/977.F2d.1510.92-15655.html)
- [Google LLC v. Oracle America, 593 U.S. ___ (2021)](https://www.law.cornell.edu/supremecourt/text/18-956)
- [Lenz v. Universal Music Corp., 801 F.3d 1126 (9th Cir. 2015)](https://cdn.ca9.uscourts.gov/datastore/opinions/2015/09/14/13-16106.pdf)
- [UCC §2-316](https://www.law.cornell.edu/ucc/2/2-316)
- [15 C.F.R. Part 742](https://www.ecfr.gov/current/title-15/subtitle-B/chapter-VII/subchapter-C/part-742)（加密出口管制）

### 欧盟

- [Directive 2009/24/EC（计算机程序保护）](https://publications.europa.eu/resource/celex/32009L0024)
- [Regulation (EU) 2017/1001（EU 商标）](https://publications.europa.eu/resource/celex/32017R1001)
- [Directive (EU) 2024/2853（产品责任）](https://publications.europa.eu/resource/celex/32024L2853)
- [Regulation (EU) 2024/2847（网络韧性法案）](https://publications.europa.eu/resource/celex/32024R2847)
- [欧盟委员会 CRA 开源说明](https://digital-strategy.ec.europa.eu/en/policies/cyber-resilience-act)

### 中国

- [《商标法》（2013 文本，含 §48/§57/§59）](https://www.gov.cn/zhengce/2013-08/30/content_2602289.htm)
- [《计算机软件保护条例》（2013 修订）](https://www.gov.cn/zhengce/zhengceku/2013-02/08/content_5425.htm)
- [《著作权法》（2020 修正）](https://www.gov.cn/guoqing/2021-10/29/content_5647633.htm)
- [《民法典》（含 §506、§1202）](https://www.beijing.gov.cn/zhengce/zhengcefagui/202006/t20200602_1913330.html)
- [《产品质量法》§2](https://scjg.henan.gov.cn/2021/09-18/2315395.html)
- [最高人民法院法释〔2020〕7 号（商业秘密）](https://www.court.gov.cn/fabu/xiangqing/254751.html)
- [《个人信息保护法》§72](http://npc.gov.cn/npc/c2/c30834/202108/t20210820_313088.html)
- [《网络安全法》（2025 修正）§2](https://legal.gmw.cn/2025-12/29/content_38506050.htm)
- [《生成式人工智能服务管理暂行办法》](https://www.gov.cn/zhengce/202311/content_6917778.htm)
- [工信部 App 备案解读](https://www.miit.gov.cn/jgsj/xgj/hlwgl/art/2023/art_564bf0759d7e41d5b4aa8ce4996b9e84.html)

### 日本

- [《商標法》第 26 条（e-Gov）](https://elaws.e-gov.go.jp/document?lawid=334AC0000000127)
- [《著作権法》第 30 条之四等（e-Gov）](https://elaws.e-gov.go.jp/document?lawid=345AC0000000048)
- [《製造物責任法》（e-Gov）](https://elaws.e-gov.go.jp/document?lawid=406AC0000000085)

### 平台

- [GitHub Terms of Service](https://docs.github.com/en/site-policy/github-terms/github-terms-of-service)
- [GitHub Acceptable Use Policies](https://docs.github.com/en/site-policy/acceptable-use-policies/github-acceptable-use-policies)
- [GitHub DMCA Takedown Policy](https://docs.github.com/en/site-policy/content-removal-policies/dmca-takedown-policy)
- [GitHub Trademark Policy](https://docs.github.com/en/site-policy/content-removal-policies/github-trademark-policy)
- [github/dmca 公开通知库](https://github.com/github/dmca)

### 索尼 / 项目相关

- [ILCE-6300 帮助指南：USB Connection（PC Remote）](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000808677.html)
- [ILCE-6300 帮助指南：Remote Camera Control](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000808723.html)
- [OpenMemories-Tweak（第三方相机 App 先例）](https://github.com/ma1co/OpenMemories-Tweak)
- [ISO 15740:2013（PTP）](https://www.iso.org/standard/65593.html)（本环境 403，仅作目录引用）

---

## 16. 结语（给主 agent 的三句话）

1. **协议实现不是问题**：黑盒、独立、无规避、无 Sony 代码，四法域下都站得住；DMCA §1201 没有适用基础。
2. **图标是主要问题，名称是次要问题**：手写 `α6300` 当图标，是“标识来源”的商标性使用，风险最高；`A6300` 当 App 名有指示性使用的抗辩空间，但“名称 + α 图标”的组合会削弱抗辩。最现实的后果是 GitHub 商标投诉或 C&D，不是诉讼——而且同类项目活了十年，概率不高。
3. **先改再发**：改显示名、改图标、APK 补 MIT 文本，三件事做完即可发布；若作者曾看过反编译代码，先做清洁室自查，再发。

---

*本文件为研究记录，不是法律意见。法律状态截至 2026-12-14；法规/判例可能变化，行动前请复核原文并咨询执业律师。*
