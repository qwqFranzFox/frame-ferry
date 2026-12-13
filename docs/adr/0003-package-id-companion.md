# ADR-0003：包名改为 dev.a6300.companion

- 状态：已接受
- 日期：2026-12-06
- 相关：`app/AndroidManifest.xml`、`README.md`、`CHANGELOG.md`

## 背景

`dev.a6300.usbprobe` 是调试期的名字（"usb probe"）。它出现在用户看到的「打开方式」里，
也出现在系统的应用列表里。v1.0.0 要有一个正式的发布身份。

## 决策

应用 ID 改为 `dev.a6300.companion`，与仓库名、README 标题、应用标签（A6300 Companion）一致。
USB 权限广播的 action 同步改为 `dev.a6300.companion.PERMISSION`。

## 后果

- 对系统来说是一个新应用：旧 probe 版不会自动升级，需要卸载或并存。
- USB「打开方式」会同时列出两者（如果旧版还装着），用户选新的即可。
- 以后**不要**再改包名；它是安装身份，也是用户数据（MediaStore 里的文件不受影响，
  因为它们按路径而不是按应用归属）。
