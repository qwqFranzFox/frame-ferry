# ADR-0011：包名改为 dev.frame.ferry

- 状态：已接受
- 日期：2026-12-14
- 取代：ADR-0003（包名 `dev.a6300.companion`）
- 相关：`app/AndroidManifest.xml`、`app/build.sh`、`app/src/dev/frame/ferry/`、
  `app/res/values/themes.xml`、`README.md`

## 背景

ADR-0010 把显示身份改成了 Frame Ferry，但安装身份还是旧的：applicationId
`dev.a6300.companion`、Java 包、主题 `Theme.A6300`、日志 tag `a6300`、发布签名的环境变量
`A6300_KEYSTORE`。当时保留它们是为了升级路径，代价是代码里到处是被新名字排除掉的型号。

现在仓库还没发布，GitHub 上没有 release，也没有外部用户；唯一的安装是维护者自己的测试机。
**安装 ID 一旦发出去就几乎不能再改**，所以这是改它的唯一窗口。

## 决策

- applicationId 和 Java 包都改为 `dev.frame.ferry`，源码在 `app/src/dev/frame/ferry/`。
- 主题 `Theme.A6300` → `Theme.FrameFerry`。
- 日志 tag `a6300` → `frameferry`；worker 线程名同步改（`frameferry-camera` 等）。
- 发布签名环境变量改为 `FRAME_FERRY_KEYSTORE` / `FRAME_FERRY_KEYSTORE_PASS` /
  `FRAME_FERRY_KEY_ALIAS` / `FRAME_FERRY_KEY_PASS`。
- 版本 1.1.0 → 1.2.0（versionCode 10200）：对系统来说是一个新应用，用 minor 版本标明
  身份变化，不伪装成一次普通升级。

### 不改：相册与文件名

`Pictures/A6300/` 和 `A6300-20261206-223045.JPG` 这样的文件名保持原样。

- 它们标记的是**照片的来源机身**，不是应用的名字；在照片被分享、导出、混进别的相册之后，
  这个信息仍然有用。
- 改相册会让手机上已有的测试照片落在另一个相册，系统相册里出现两本，而新包本来就读不到
  旧包归属的文件。
- 法律上是描述性使用（说明书式地说明"这些照片来自 A6300"），不是来源标识；显示名、图标、
  标题都不含型号。判断见 `docs/research/github-publication-legal-risk.md` §8.4.1、§12.2。

## 后果

- 新包对系统是一个新应用：不会覆盖 `dev.a6300.companion`，桌面上会并排出现两个图标，
  USB「打开方式」也会列两个。确认新包工作正常后，再手动卸载旧包。
- 新包的图库看不到旧包导入的照片（Android 10+ 按应用记录媒体归属）。旧文件仍在
  `Pictures/A6300/`，系统相册照常可见；卸载旧包前先把要留的照片另存一份。
- 发布脚本必须改用 `FRAME_FERRY_*` 环境变量；`build.sh` 不再认 `A6300_*`。
- 以后再改包名只能作为另一个应用发布。这次是最后一次免费的机会。
