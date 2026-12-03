<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# VariantHub Changelog

## [Unreleased]

### Added

- 插件图标：`META-INF/pluginIcon.svg` 与暗色版（Android 机器人头 + APK 文件 + 构建箭头）；菜单动作图标 `icons/batchBuild.svg` 同构图 16×16，暗色主题自动切换 `_dark` 变体
- 所有 Kotlin 顶层注释补充 `@author LiuPack`

### Fixed

- 打包条目名按「app + 变体名」匹配产物；此前只用变体名做键，不同 app 的同名变体（如 `freeRelease`）会互相覆盖，导致 zip 里条目名与实际 APK 错配、出现重名 `-2` 条目

## [1.0.0] - 2026-12-01

### Added

- 应用与变体发现：列出所有 `com.android.application` 模块及其 release 变体（与 Build Variants 一致），按 Gradle 路径去重源集模块
- 批量构建：一次 `gradlew` 调用完成全部 `assemble<Flavor>Release`，默认 `--continue`；支持取消、单实例锁、实时 console 与日志
- 签名：profile 管理、keystore 校验（口令/alias/证书有效期）、从项目导入（不含口令）、每 app 三态签名方式、init 脚本注入（不含口令）
- 产物：以 `output-metadata.json` 定位 APK（支持自定义文件名与 split），流式 SHA-256
- 打包：zip 名称/条目模板与实时预览、名称清洗与去重、STORED/DEFLATED、`.tmp` 原子落盘；部分成功时只打成功项并加 `-partial`
- 结果：结果表、打开目录、复制路径、重跑失败项、通知
- 设置：`.idea/variantHub.xml` + IDE PasswordSafe（可选记住密码）
- 可选附加项（默认关闭）：mapping 文件、`SHA256SUMS.txt`、`build-info.json`

### Changed

- 国际化：界面文案改为英文基础包 + 中文 `_zh_CN`；表头、状态、签名方式等硬编码文案全部入 bundle

### Security

- 口令不进命令行、init 脚本、settings XML、日志与 zip；临时 secrets 文件用后即删并注册 shutdown hook
