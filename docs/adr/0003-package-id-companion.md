# ADR-0003：包名改为 dev.a6300.companion

- 状态：已被 ADR-0011 取代（2026-12-14）
- 日期：2026-12-06
- 相关：`app/AndroidManifest.xml`、`README.md`、`CHANGELOG.md`

## 背景

`dev.a6300.usbprobe` 是调试期的名字（"usb probe"）。它出现在用户看到的「打开方式」里，
也出现在系统的应用列表里。v1.0.0 要有一个正式的发布身份。

## 决策

应用 ID 改为 `dev.a6300.companion`，与仓库名、README 标题、应用标签（A6300 Companion）一致。
USB 权限广播的 action 同步改为 `dev.a6300.companion.PERMISSION`。

> 2026-12-14 更新：显示名先改为 **Frame Ferry**（中文「帧渡」），见 ADR-0010；
> 随后包名也改为 `dev.frame.ferry`，见 ADR-0011。

## 后果

- 对系统来说是一个新应用：旧 probe 版不会自动升级，需要卸载或并存。
- USB「打开方式」会同时列出两者（如果旧版还装着），用户选新的即可。
- 以后**不要**再改包名；它是安装身份。
- 更正（2026-12-14）：这里原来说"MediaStore 文件不受包名影响"并不准确——Android 10+ 的
  MediaStore 会记录媒体归属应用，新包名下看不到旧包导入的文件。相册路径不变只保证文件
  还在系统相册里。见 ADR-0011。
