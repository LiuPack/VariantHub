# VariantHub

[English](README.md) | 简体中文

一个 Android Studio 插件：在一次 Gradle 调用里构建多个 release APK。在一个对话框里选应用与 release 变体，
集中配置签名，最后按模板重命名并打成一个 zip。

- 目标 IDE：Android Studio 2026.2.2（AI-262），`since-build=262`、`until-build=262.*`
- 已验证：AGP 8.1.4 / Gradle 8.2 的工程（3 个 app 模块、15 个 release 变体）
- 该工程的 Gradle JDK 必须是 17（AGP 8.x 的要求）；插件自身用 JDK 25 构建

## 安装

1. 取 `build/distributions/VariantHub-1.0.0.zip`
2. Android Studio → Settings → Plugins → 齿轮 → Install Plugin from Disk...
3. 重启 IDE。入口在 Build 菜单与 Tools 菜单各一个

## 使用

1. 打开工程，等 Gradle Sync 结束
2. Build 菜单运行 **VariantHub: 批量构建 Release APK**
3. **应用与变体**：勾选要构建的 release 变体（数据来自已同步的 Android 模型）
4. **签名**：新建 profile 或用「从项目导入」，点「测试签名」，再为每个 app 选签名方式
5. **输出与打包**：设置 zip 与条目名模板、输出目录和选项
6. 底部校验通过后点「开始构建」

过程输出到 Run 工具窗的 `VariantHub` 页，同时写日志文件（`<输出目录>/logs`），结束后弹出结果窗。

## 截图

<img src="docs/screenshots/02-apps-and-variants-1200x760.png" width="720" alt="应用与变体">

**应用与变体** —— 跨模块勾选 release 变体，底部显示选中数量。

<img src="docs/screenshots/03-signing-1200x760.png" width="720" alt="签名">

**签名** —— profile 校验通过后，为每个 app 选签名方式。

<img src="docs/screenshots/04-output-and-packaging-1200x760.png" width="720" alt="输出与打包">

**输出与打包** —— zip 与条目名模板实时预览，可选附加项。

<img src="docs/screenshots/05-build-result-1200x760.png" width="720" alt="构建结果">

**构建结果** —— 每个 APK 的大小、SHA-256 与签名状态，可重跑失败项。

<img src="docs/screenshots/01-menu-1200x760.png" width="520" alt="菜单入口">

**菜单入口** —— Build 与 Tools 菜单均有入口。

## 签名

每个 app 三选一：

| 方式 | 行为 |
|---|---|
| 使用指定 profile | 通过生成的 Gradle init 脚本注入 `vhRelease` 签名配置，覆盖 release build type（工程原本有签名也会被覆盖） |
| 复用项目 release 签名 | 不注入，按工程原有配置构建 |
| 允许未签名 | 接受并打包未签名产物 |

「从项目导入」只读取 Android 模型里的 `signingConfigs`（keystore 路径与 alias），不导入口令，口令需要手动填。

「测试签名」会打开 keystore，校验 store 口令、alias、key 口令与证书有效期，并显示证书主体与剩余天数。

## 输出与打包

| 选项 | 默认 | 说明 |
|---|---|---|
| zip 名称模板 | `{projectName}-{version}-{yyyyMMdd}-{HHmm}.zip` | 输入时实时预览 |
| 条目名称模板 | `{app}-{variant}-{versionName}.apk` | 重名自动加 `-2`、`-3` |
| 输出目录 | `<工程>/build/varianthub` | |
| 失败时继续 | 开 | 传 `--continue`，单个变体失败不影响其余 |
| 失败时也打包 | 开 | 部分失败时只打包成功项，zip 名加 `-partial` |
| 按 app 建子目录 | 关 | 条目名加 `app/` 前缀 |
| 收集 mapping | 关 | 附加 `mappings/<app>-<variant>-mapping.txt` |
| 写入 SHA256SUMS.txt | 关 | 同时写 `build-info.json` |
| 压缩方式 | STORED | APK 已压缩，也可选 DEFLATED |
| 离线 | 关 | 传 `--offline` |
| 复核签名 | 关 | 找到 Android SDK 时在构建后执行 `apksigner verify` |

模板变量：

- zip：`{projectName}` `{version}` `{buildType}` `{yyyyMMdd}` `{HHmm}` `{yyyyMMdd-HHmmss}` `{count}`
- 条目：`{app}` `{modulePath}` `{variant}` `{flavors}` `{buildType}` `{versionName}` `{versionCode}` `{applicationId}` `{index}`

选中项版本号不一致时，`{version}` 取 `multi`。

## 结果

结果窗按 APK 列出行：大小、SHA-256、签名状态，并提供「打开 zip 所在目录」「复制 zip 路径」「复制 SHA-256」
「查看日志」。失败变体单独列出，「重跑失败项」会带着这些变体重开对话框。

APK 通过 AGP 的 `output-metadata.json` 定位，兼容自定义 `outputFileName` 与 split APK。任务失败的变体不会
采用磁盘上的旧包；早于本次构建开始、且任务并非 up-to-date 的旧产物也会被跳过。

## 安全

- 口令只在内存中；勾选「记住密码」时存 IDE PasswordSafe
- Gradle 通过临时 properties 文件（`-Pvh.secretsFile`）读取口令，构建结束、取消、异常、IDE 退出都会删除该文件与目录
- 命令行、生成的 init 脚本、`.idea/variantHub.xml`、构建日志、zip 里都不会出现口令；日志按在用的口令做脱敏
- 不修改工程的 `build.gradle` / `settings.gradle`

## 设置与语言

设置保存在 `.idea/variantHub.xml`：模板、输出选项、签名 profile（不含口令）、每个 app 的签名方式、上次选择。
口令不在该文件里。

界面语言跟随 IDE 的语言设置。基础资源是英文，`VariantHubBundle_zh_CN.properties` 是中文；中文 IDE 显示中文，
英文 IDE 显示英文，与操作系统 locale 无关。


## 链接

- 仓库：https://github.com/LiuPack/VariantHub
- 问题反馈：https://github.com/LiuPack/VariantHub/issues
- 许可：MIT（见 `LICENSE`）

## 已知限制

- 只处理 release build type；不支持 AAB、dynamic feature、Kotlin Multiplatform、test-only 模块
- 不主动触发 Gradle Sync；模型缺失时提示用户 Sync
- 不做 zip 签名/加密、不做 APK 对齐、不做版本号自增
- 目标工程内部的依赖冲突按构建失败上报，插件不修改工程
- 一个 IDE 工程只支持一个 Gradle 根目录，不处理 composite build

## 从源码构建

```bash
# Windows（MSYS bash）下用 gradlew.bat；sh 版 wrapper 会破坏路径
export JAVA_HOME="D:/soft/JetbrainsTools/Android Studio/jbr"   # JDK 25
./gradlew.bat test
./gradlew.bat buildPlugin      # 产物：build/distributions/VariantHub-<version>.zip
./gradlew.bat verifyPlugin     # 首次会下载目标 IDE
./gradlew.bat runIde           # 沙箱 Android Studio
```

可选的真实工程端到端校验（用测试 keystore 注入签名并构建一个变体）：

```bash
./gradlew.bat test --tests "*GradleE2ESmokeTest*" \
  -PvhE2eProject=D:/samples/sample-android \
  -PvhE2eTask=:appTwo:assemblefreeRelease \
  -PvhE2eJavaHome=D:/Android/Jdk
```

最近一次 `verifyPlugin` 结果为 Compatible（AI-262），带 2 处 scheduled-for-removal 与 1 处 deprecated API
使用（作为告警输出；目标 IDE 固定在 262）。

## 目录

```
src/main/kotlin/org/liupack/varianthub/
  action/      菜单入口
  build/       命令行、进程执行、输出解析、APK 定位、构建计划
  discovery/   唯一接触 com.android.tools.idea.* 的包
  model/       领域模型，一文件一类型
  packaging/   名称模板、清洗、zip 写入、附加项
  settings/    .idea/variantHub.xml 持久化
  signing/     签名 profile、keystore 校验、init 脚本、secrets 文件
  ui/          对话框、三个页签、后台任务、结果窗、console
  util/        脱敏、路径、SHA-256
  VariantHubBundle.kt
```

实现过程与阶段记录见 `docs/TASKS.md`。