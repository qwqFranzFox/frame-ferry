# ADR-0001：不用 Gradle，保留 aapt2 / d8 的手写构建

- 状态：已接受
- 日期：2026-12-06
- 相关：`app/build.sh`、`AGENTS.md` §2

## 背景

这个 App 没有第三方依赖、没有 AndroidX、只有一个 Activity 和几十个类。仓库从第一天就用
`aapt2` + `javac` + `d8` + `zipalign` + `apksigner` 串起来构建，一条命令出 APK，构建时间在秒级。
引入 Gradle 会带来 AGP 版本矩阵、wrapper 下载、网络依赖，以及一个与代码量不相称的构建系统。

## 决策

继续使用手写 shell 构建，并把它补到"正式"水平：

- 版本单一来源（`app/version.properties`），注入 manifest 与生成的 `BuildConfig.java`
- `aapt2 link --java build/gen` 生成 `R.java`
- 子命令：默认构建 / `test` / `install` / `release` / `clean`
- 发布签名走环境变量，密钥不入库
- 纯逻辑测试用 `javac` + `java` 运行，不引入 JUnit

## 后果

- 好处：无网络依赖、无版本矩阵、构建快、所有步骤可读。
- 代价：没有资源合并、没有 lint、没有 AndroidX、IDE 支持靠普通 Java 项目；
  单元测试只能覆盖不依赖 Android 的类（这是 `core` / `data` 里纯函数存在的原因之一）。
- 新增依赖（AndroidX、Compose）时需要重新评估这条 ADR，而不是偷偷塞一个 `build.gradle`。

## 备选

- Gradle + AGP：生态最好，但对当前规模是过度配置。
- 引入 JUnit jar：需要联网取包；现有测试面很小，手写断言足够。
