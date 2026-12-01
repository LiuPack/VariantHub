# VariantHub

在 Android Studio 内**批量构建 Release APK** 的 IntelliJ 平台插件：一个对话框里多选 app、多选 release flavor，定义并校验签名，
用**一次 Gradle 调用**完成全部 assemble 任务，最后按模板重命名并打成一个 zip。

- 目标 IDE：Android Studio 2026.2.2（AI-262），`since-build=262 until-build=262.*`
- 验证工程：AGP 8.1.4 / Gradle 8.2（业务工程需 JDK 17 作为 Gradle JDK）

## 功能

| 能力 | 说明 |
|---|---|
| 多选 app / 变体 | 从已 Sync 的 Android 模型列出所有 application 模块与 release 变体，跨 app 勾选 |
| 签名 | 多 profile 管理（keystore 路径/类型/alias/口令/v1 v2）、「测试签名」校验口令与证书有效期、从项目导入已有 signingConfig（不含口令）、每 app 三态：插件注入 / 复用项目签名 / 允许未签名 |
| 一次调用 | 所有选中项合并成一条 `gradlew` 命令，默认 `--continue`，单个变体失败不影响其余 |
| 产物定位 | 以 AGP 的 `output-metadata.json` 为准（兼容自定义 APK 文件名与 split APK），失败才回退扫描 |
| 打包 | 按模板重命名条目、大小写不敏感去重、STORED/DEFLATED、`.tmp` + 原子落盘；有失败时只打成功项并加 `-partial` |
| 结果 | Run 工具窗实时输出、日志文件、结果表（大小/SHA-256/签名）、重跑失败项、通知 |
| 设置 | `.idea/variantHub.xml`（不含口令）+ IDE PasswordSafe（可选「记住密码」） |

## 使用

1. `Build` → `VariantHub: 批量构建 Release APK...`（`Tools` 菜单也有入口）
2. 「应用与变体」勾选要构建的 release 变体
3. 「签名」新建 profile 或「从项目导入」，填好 alias 与口令，「测试签名」通过后，为每个 app 选签名方式
4. 「输出与打包」设置 zip 名称模板/条目模板/输出目录与选项（右侧实时预览）
5. 底部校验通过后点「开始构建」

模板变量：

- zip：`{projectName} {version} {buildType} {yyyyMMdd} {HHmm} {yyyyMMdd-HHmmss} {count}`
- 条目：`{app} {modulePath} {variant} {flavors} {buildType} {versionName} {versionCode} {applicationId} {index}`

## 本地化（i18n）

- 基础资源 `src/main/resources/messages/VariantHubBundle.properties` 为**英文**，`VariantHubBundle_zh_CN.properties` 为**中文**。
- 语言选择跟随 **IDE 的 UI 语言**（`com.intellij.l10n.LocalizationUtil.defaultLocale`），**不是** JVM 默认 locale——所以系统是中文但 IDE 是英文时，插件显示英文。
- 代码中所有界面文案（含表头、状态、提示）都经 `VariantHubBundle.message("key", args)` 获取，请勿在代码里写死中英文。
- 新增语言：复制 `_zh_CN` 为 `VariantHubBundle_<locale>.properties` 并翻译。
- `BundleConsistencyTest` 会校验：基础文件不含中日韩字符、两种语言键集合完全一致、占位符 `{0}` 一致、无空值。
- 诊断日志（`idea.log`、构建日志、生成的 init 脚本注释）不参与本地化，仍是中文技术输出。

## 安全边界

- 口令只存在于内存与 IDE PasswordSafe；Gradle 通过 **临时 properties 文件** `-Pvh.secretsFile` 读取，构建结束（含取消、异常、IDE 退出）即删除
- 命令行、init 脚本、`.idea/variantHub.xml`、日志、zip 中**均不含口令**；日志统一脱敏
- 不修改业务工程的 `build.gradle` / `settings.gradle`；生成的 init 脚本与临时文件都在系统临时目录

## 已知限制

- 只处理 `release` build type，不支持 AAB、dynamic feature、KMP、test-only 模块
- 不自动触发 Gradle Sync，只提示用户 Sync
- 不做 zip 签名/加密、不做 APK 二次对齐、不做版本号自增
- 业务工程若自身依赖冲突（重复类/重复 .so），插件只如实报告失败，不替用户改工程

## 开发

```bash
# 本机 Windows + MSYS bash 下：
export JAVA_HOME="D:/soft/JetbrainsTools/Android Studio/jbr"   # JDK 25
./gradlew.bat test            # 单元测试
./gradlew.bat runIde          # 启动沙箱 Android Studio
./gradlew.bat buildPlugin     # 产物：build/distributions/VariantHub-<version>.zip
./gradlew.bat verifyPlugin    # 兼容性验证（首次会下载目标 IDE）
```

可选 E2E（对真实工程注入签名并构建）：

```bash
./gradlew.bat test --tests "*GradleE2ESmokeTest*" \
  -PvhE2eProject=D:/WorkFace/szpos-android \
  -PvhE2eTask=:appSelf:assembleTongYongRelease \
  -PvhE2eJavaHome=D:/Android/Jdk
```

## 目录结构

```
src/main/kotlin/org/liupack/varianthub/
├── action/       菜单入口
├── build/        命令拼装、进程执行、输出解析、APK 定位、构建计划
├── discovery/    唯一接触 com.android.tools.idea.* 的发现层
├── model/        领域模型（一文件一类型）
├── packaging/    名称模板、清洗、zip 打包、附加项
├── settings/     .idea/variantHub.xml 持久化与映射
├── signing/      签名 profile、keystore 校验、init 脚本、secrets 文件
├── ui/           对话框、三个页签、后台任务、结果窗、console
├── util/         脱敏、路径、SHA-256
└── VariantHubBundle.kt
```
