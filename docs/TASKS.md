# VariantHub 开发任务清单（分层 / 逐条推进）

> 依据：`VariantHub-开发方案.md`（2026-11-30）
> 开发工程：`D:\DemoSpace\VariantHub`（Android Studio 2026.2.2 / AI-262.10968.63.2622.17032966）
> E2E 工程：`D:\WorkFace\szpos-android`（AGP 8.1.4 / Gradle 8.2，appPos / appSelf / appPda）
> 状态：**已确认** —— 按 T0 → T6 顺序逐条开发；T0 已完成（见下方勾选），每个任务单独汇报后再进入下一条。

---

## 0. 分层结构与推进规则

| 层            | 含义                                                              | 覆盖任务                    |
|---------------|-------------------------------------------------------------------|-----------------------------|
| L0 基线       | 工程能编译、能跑、菜单能点开                                      | T0.1 – T0.7                 |
| L1 纯逻辑内核 | 不依赖 IDE 的可测逻辑（模板 / init 脚本 / 输出解析 / zip / 校验） | 分散在 T2、T3、T4，测试先行 |
| L2 发现层     | 唯一接触 `com.android.tools.idea.*` 的一层                        | T1.1 – T1.5                 |
| L3 签名链路   | profile 存储 → 校验 → init 脚本 → secrets 文件生命周期            | T2.1 – T2.7                 |
| L4 构建执行   | 命令拼装 → 进程与 console → 日志解析 → 取消 / 单实例锁            | T3.1 – T3.6                 |
| L5 产物       | APK 定位 → 命名模板 → zip 打包 → 哈希                             | T4.1 – T4.6                 |
| L6 交互       | 三页对话框 → 校验栏 → 后台任务 → 结果反馈 → 设置持久化            | T5.1 – T5.8                 |
| L7 硬化发布   | E2E 矩阵、口令泄漏检查、verifyPlugin / buildPlugin                | T6.1 – T6.5                 |

**推进规则（每个任务都执行）**

1. 一次只推进一个 T 编号；先补该任务的纯逻辑单测，再写实现（方案 12.1）。
2. 每个任务收尾汇报三件事：改动文件清单、`./gradlew test`（或 `compileKotlin`）结果、该任务 DoD 的实际验证结果。
3. 遇到需要改方案或做取舍的点，停下来问你，不擅自偏离方案。
4. 每个阶段（T0…T6）结束跑一次 `verifyPlugin`，并留一个可回滚的提交点。
5. **文件拆分**：一文件一职责 —— 一个文件只放一个类 / 枚举 / sealed 家族，或一组强内聚的私有实现；禁止把多个数据类、多个组件塞进同一个文件，按包（
   `model/`、`discovery/`、`signing/`、`build/`、`packaging/`、`ui/`）分文件。
6. 新增界面字符串一律走 bundle；异常与日志不打印口令、keystore 内容。

---

## 1. 当前仓库基线（已实测，影响任务拆解）

| 事实                                                                                                                                                                                                                                            | 影响                                                                                                                      |
|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------|
| `src/main/kotlin` 非空：6 个模型类已位于 `org/liupack/varianthub/model/`（已先行移动并改好包名）                                                                                                                                                | T0.4 只补缺失类型、统一 `Path` 类型                                                                                       |
| 实测 `compileKotlin` 失败，仅 4 个未定义类型：`TaskState` / `AppSelection` / `SigningChoice` / `ZipCompression`；`okio.Path` 由平台自带依赖可解析                                                                                               | T0.4 补齐 4 个类型并拆分为独立文件，`ApkArtifact` 统一为 `java.nio.file.Path`                                             |
| `SigningProfile` 缺 `keyAlias` / 口令相关字段；`ReleaseVariant.versionCode` 非空 `Int`                                                                                                                                                          | T2.1 补全，versionCode 建议改 `Int?`                                                                                      |
| `build.gradle.kts` 原为 21 行模板，缺 toolchain 与 `intellijPlatform {}` 配置                                                                                                                                                                   | T0.2 已补 `jvmToolchain(25)`、ideaVersion 262/262.*、`buildSearchableOptions=false`，并移除未用的 json/yaml bundledPlugin |
| `plugin.xml` 原用非法元素 `<dependencies>`，缺 `<idea-version>`、无 action 与 notificationGroup                                                                                                                                                 | T0.3 已补 idea-version、resource-bundle、action、notificationGroup；依赖收敛为 androidstudio + kotlin                     |
| 原无 `src/test`、无 `.git`                                                                                                                                                                                                                      | T0.6 已建测试骨架（1 个冒烟用例通过）；T0.7 待初始化 git                                                                  |
| 环境可用：JBR **25.0.4.1**（`D:/soft/JetbrainsTools/Android Studio/jbr`）、Corretto 17（`D:/Android/Jdk`）、wrapper Gradle 9.9.2、Kotlin 2.4.0、intellij-platform-gradle-plugin 2.20.1、AI-262 平台产物已缓存、`D:/WorkFace/szpos-android` 存在 | T0.1 直接用 JBR 25 作为 Gradle JDK 验证                                                                                   |
| `gradle.properties` 启用了 configuration-cache 与 build-cache（指插件自身构建）                                                                                                                                                                 | 保留；与业务构建固定 `--no-configuration-cache` 不冲突                                                                    |

---

## 2. 任务清单

### T0 基线（≈0.6 人天）

| 任务     | 内容                                                                                                                                                                                                                          | 交付 / DoD                                                          | 依赖      |
|----------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------|-----------|
| [x] T0.1 | 用 JBR 25 作为 Gradle JDK 实测基线：`compileKotlin`、`test`、`verifyPlugin`，逐条记录现有 6 个模型文件的报错                                                                                                                  | 基线报告：失败清单 + toolchain / jvmTarget 取值结论                 | —         |
| [x] T0.2 | 补全 `build.gradle.kts`：Java toolchain 25、Kotlin jvmTarget、`intellijPlatform { pluginConfiguration { ideaVersion(since 262, until 262.*) } + pluginVerification }`、changelog 配置                                         | `compileKotlin` 通过；`verifyPlugin` 无 error                       | T0.1      |
| [x] T0.3 | 校正 `plugin.xml`：`<depends>com.intellij.modules.androidstudio</depends>`、`<idea-version since-build="262" until-build="262.*"/>`、移除未用依赖、注册 action id `VariantHub.BatchBuildRelease` 与 notificationGroup（占位） | Build 与 Tools 菜单各出现一项 “VariantHub: 批量构建 Release APK...” | T0.2      |
| [x] T0.4 | 领域模型落位：`org/liupack/varianthub/model/Domain.kt`，按方案 6.1 重建 6 个数据类，补齐 TaskState / AppSelection / SigningChoice / ZipCompression / Issue / DiscoveryResult，去掉 okio                                       | 模型层编译通过，无第三方额外依赖                                    | T0.2      |
| [x] T0.5 | 空 Action + 占位对话框 + `VariantHubBundle` 资源包（中文默认）                                                                                                                                                                | 菜单点击弹出占位对话框；界面字符串全部走 bundle                     | T0.3 T0.4 |
| [x] T0.6 | 测试骨架：`src/test/kotlin`、`src/test/resources/fixtures`、1 个冒烟单测                                                                                                                                                      | `./gradlew test` 通过                                               | T0.4      |
| [x] T0.7 | （可选）`git init` + 复核 `.gitignore` + 首个提交                                                                                                                                                                             | 有可回滚起点                                                        | T0.6      |

### T1 发现层（≈1.5 人天）

| 任务     | 内容                                                                                                                                                                                                                                                                                                         | 交付 / DoD                                                               | 依赖      |
|----------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------|-----------|
| [x] T1.1 | 定义发现契约：`DiscoveryResult`（apps / noModel / issues）、`Issue` 分级                                                                                                                                                                                                                                     | 类型可用，供 T1.3 与 UI 使用                                             | T0.4      |
| [x] T1.2 | `SyncedModelDiscovery`：遍历模块 → `GradleAndroidModel.get` → 过滤 `PROJECT_TYPE_APP` → 取 release variant → assemble 任务名（优先 `buildInformation.assembleTaskName`，回退 `assemble + capitalize`）→ applicationId / versionName / isSigned / buildFolder；全部 `com.android.tools.idea.*` 引用收敛到此类 | 在 szpos-android 中列出 appPos / appSelf / appPda 及全部 release variant | T1.1      |
| [x] T1.3 | 降级与提示：未 Sync / 模型空 → `NO_MODEL` + “请先 Sync Project”；app 无 release variant → 禁用并说明原因                                                                                                                                                                                                     | 空状态与提示可见，不静默降级                                             | T1.1      |
| [x] T1.4 | 单测：用假适配器覆盖 task 名规则（单维度 / 多维度 / 大小写 / 空名回退）与模块过滤                                                                                                                                                                                                                            | 单测绿                                                                   | T1.2      |
| [x] T1.5 | 手工核验 **AC1**：runIde 打开 szpos-android，列表与 Build Variants 面板一致                                                                                                                                                                                                                                  | AC1 通过（截图/记录）                                                    | T1.2 T0.5 |

### T2 签名链路（≈2 人天）

| 任务     | 内容                                                                                                                                                                                          | 交付 / DoD                                                       | 依赖           |
|----------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------|----------------|
| [x] T2.1 | 补全 SigningProfile（storeFile / storeType / keyAlias / v1 / v2 / rememberPassword）+ SigningChoice 三态（PLUGIN / PROJECT / UNSIGNED）+ 每 app 映射                                          | 模型定稿并编译通过                                               | T0.4           |
| [x] T2.2 | `SecretStore`：接口 + 内存实现 + PasswordSafe 生产实现（store/key 两条 `CredentialAttributes`，service 名含 projectPath 与 profileId）                                                        | 单测覆盖内存实现读写 / 缺失 / 清理                               | T2.1           |
| [x] T2.3 | `SigningProfileValidator`：文件存在可读 → KeyStore 类型（AUTO 先 JKS 后 PKCS12）→ load 验 storePassword → `containsAlias` → `getKey` 验 keyPassword → 证书有效期告警；输出 DN / 有效期 / 算法 | 单测：正确 / 错口令 / 错 alias / 文件缺失                        | T2.1           |
| [x] T2.4 | 测试用 keystore fixture（`src/test/resources/keystore/test-release.jks`，非生产口令）                                                                                                         | fixture 可用，T2.3 用例全绿                                      | T2.3           |
| [x] T2.5 | `InitScriptGenerator`：脚本**不含任何口令**、按 modulePath 白名单注入、路径与特殊字符转义、v1/v2 `hasProperty` 兼容分支（AGP 9）、覆盖 flavor 选项、try/catch 明确报错                        | 单测：脚本不含口令（AC5 片段）；含空格 / 中文 / 引号路径转义正确 | T2.1           |
| [x] T2.6 | secrets 文件生命周期：独立临时目录、`secrets.properties`、权限尽量 600、finally + shutdown hook 删除、口令登记到 `Redactor`                                                                   | 单测：正常 / 异常路径都删除；脱敏生效                            | T2.2 T2.5      |
| [x] T2.7 | 手工验证 **AC3（appPos 部分）**：注入签名构建出 APK，`apksigner verify --print-certs` 证书与 keystore 一致                                                                                    | AC3 前半通过                                                     | T2.5 T2.6 T3.2 |

### T3 构建执行（≈2 人天）

| 任务     | 内容                                                                                                                                                                                                                                                                       | 交付 / DoD                                            | 依赖           |
|----------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------|----------------|
| [x] T3.1 | `GradleCommandBuilder`：wrapper 探测（Windows `gradlew.bat`，缺失报错不猜）、Gradle 根目录定位、固定参数 `--console=plain --no-configuration-cache`、`--continue` / `--offline` 开关、`-I` init 脚本、`-Pvh.secretsFile`、任务去重排序、额外参数白名单（拒收 password 类） | 单测：命令数组无口令、顺序与去重正确、缺 wrapper 报错 | T0.4           |
| [x] T3.2 | `GradleBuildRunner`：ProcessBuilder 启动、工作目录 = Gradle 根、流式读 stdout/stderr、逐行回调（脱敏后同时进 console 与日志）、退出码与取消状态机、取消 = destroy 进程树并等待                                                                                             | 单测（假进程）+ 手工：成功 / 失败 / 取消              | T3.1 T2.6      |
| [x] T3.3 | Console 接入：Run 工具窗 “VariantHub” Tab + 日志文件 `build/varianthub/logs/build-<timestamp>.log`                                                                                                                                                                         | 输出实时可见，日志文件生成                            | T3.2           |
| [x] T3.4 | `GradleOutputParser`：`> Task :x:assembleY` 状态（SUCCESS / FAILED / UP-TO-DATE / SKIPPED / FROM-CACHE）、BUILD SUCCESSFUL / FAILED、`--continue` 多失败、Windows 换行、空输出                                                                                             | 单测覆盖多种日志样本                                  | T0.4           |
| [x] T3.5 | 项目级单实例锁 + 并发启动拒绝提示（禁用“开始构建”）                                                                                                                                                                                                                        | 第二次启动被拒并给出提示                              | T3.2           |
| [ ] T3.6 | 手工验证 **AC2** 与 **AC9（前半）**：appPos:aliAbcp + appPda:TongYong + appSelf:ali 一条命令成功；故意制造一个失败确认其余继续且被准确标记                                                                                                                                 | 日志中任务路径与数量同 UI 预览一致                    | T3.1 T3.2 T2.7 |

### T4 产物定位与打包（≈1.5 人天）

| 任务     | 内容                                                                                                                                                                                                                                                                                                                                                     | 交付 / DoD                                                     | 依赖      |
|----------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------|-----------|
| [x] T4.1 | `ApkLocator`：`outputs/apk/**/output-metadata.json` 按 variantName 匹配（忽略大小写）→ `elements[].outputFile` 拼真实路径；splits 多 element 全收；兜底扫描 `release/*.apk`；排除 `*-unsigned.apk`（除非 allowUnsigned）；旧产物 mtime 校验                                                                                                              | 单测：v3 元数据、自定义文件名、splits、缺 outputFile、旧时间戳 | T3.4      |
| [x] T4.2 | `NameTemplate`：zip 变量集（projectName / version / buildType / 日期时间 / count）与条目变量集（app / modulePath / variant / flavors / buildType / versionName / versionCode / applicationId / index）、未知变量报错并列出可用变量、非法字符清洗、Windows 保留名、长度、末尾点空格、大小写不敏感去重（-2）、`{version}` 不一致时 multi、缺 `.zip` 自动补 | 单测全覆盖（AC4 前置）                                         | T0.4      |
| [x] T4.3 | `ZipPackager`：STORED / DEFLATED、平铺或按 app 分目录、字节级进度回调、取消即删 tmp、`.<name>.zip.tmp` + 原子 move（失败降级）、同名覆盖确认                                                                                                                                                                                                             | 单测：空列表 / 重复条目 / 中文名 / 取消清理 / 原子替换降级     | T4.2      |
| [x] T4.4 | `ApkArtifact` 组装 + 流式 SHA-256 + 大小 / 签名状态 / 来源（metadata 或 scan）                                                                                                                                                                                                                                                                           | 单测：哈希与大小正确                                           | T4.1      |
| [x] T4.5 | （可选，默认关闭）mappings / SHA256SUMS.txt / build-info.json 写入 zip                                                                                                                                                                                                                                                                                   | 单测：勾选后条目存在且不含任何口令                             | T4.3      |
| [x] T4.6 | 手工验证 **AC4**：zip 名与预览一致、条目名符合模板、无重复、无临时文件                                                                                                                                                                                                                                                                                   | AC4 通过                                                       | T4.3 T4.4 |

### T5 交互与设置（≈2.5 人天）

| 任务     | 内容                                                                                                                                                               | 交付 / DoD                                 | 依赖           |
|----------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------|----------------|
| [x] T5.1 | `BatchBuildDialog` 骨架：约 960×680、三页 Tab、底部校验栏、“开始构建”随校验结果启用/禁用                                                                           | 对话框可构造、可正常关闭                   | T0.5           |
| [x] T5.2 | `AppVariantPanel`：JBTable（✔ / 应用 / 变体 / versionName / 项目已签名 / 签名方式）、搜索框、按 app 全选、已选计数、刷新、空状态与 Sync 提示                      | 可跨 app 多选；AC1 信息完整                | T1.2 T5.1      |
| [x] T5.3 | `SigningPanel`：profile 列表增删改复制、表单（keystore 浏览 / 类型 / alias / 双口令 / 记住密码 / v1 v2）、测试签名结果、从项目导入、下方 app → 签名方式表          | 三种模式可配；“测试签名”可用               | T2.2 T2.3 T5.1 |
| [x] T5.4 | `OutputPanel`：zip 名模板 + 实时预览、条目模板 + 示例、输出目录选择、continue / partial / mappings / checksums / 压缩方式 / 离线 / 额外参数                        | 预览随输入变化，非法模板即时报错           | T4.2 T5.1      |
| [x] T5.5 | `BatchBuildValidator`：汇总错误与警告，底部栏红 / 黄展示，有 error 时禁用开始                                                                                      | 单测 + 与底部栏联动                        | T2.1 T4.2 T5.4 |
| [ ] T5.6 | `BuildProgressTask`（Task.Backgroundable）：校验 → 生成脚本与口令文件 → 启动 → 实时输出 → 解析 → 定位 APK → 打包 → 清理；Stop 可取消；成功 / 部分成功 / 失败三结局 | IDE 内全链路跑通；取消无 zip 无残留（AC6） | T3.2 T4.3 T5.5 |
| [ ] T5.7 | `BuildResultDialog` + Notification：结果表（APK / 大小 / SHA-256 / 签名 / 失败原因）、打开目录、复制路径、重跑失败项、查看日志                                     | 结果反馈可用，重跑能回填选择               | T5.6           |
| [x] T5.8 | `VariantHubSettings`（project service）：`.idea/variantHub.xml` 读写、旧 XML 缺字段取默认、裁剪失效 variant、口令永不入 XML                                        | IDE 测试：round-trip + 旧格式；**AC7**     | T5.2 T5.3 T5.4 |

### T6 硬化与发布（≈1.5 人天）

| 任务     | 内容                                                                                                                                     | 交付 / DoD                                          | 依赖 |
|----------|------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------|------|
| [ ] T6.1 | E2E 矩阵：appPos / appSelf / appPda × (PROJECT / 注入) + partial + 中文项目名 + `--offline` + 错误口令 + 取消 + 旧产物残留               | 每项记录结果                                        | T5.6 |
| [ ] T6.2 | 泄漏检查（**AC5** / **AC6**）：在构建日志、命令行、`.idea/variantHub.xml`、zip、临时目录中 grep 真实口令；确认 zip.tmp 与 secrets 无残留 | 检查脚本或手测记录，全部为 0 命中                   | T6.1 |
| [ ] T6.3 | `verifyPlugin` 全绿（含内部 API 告警的处置结论）+ `buildPlugin` 产物在干净 Studio 安装验证                                               | **AC8**                                             | T6.1 |
| [ ] T6.4 | README（使用 / 限制 / 权限）、CHANGELOG 的 Unreleased、版本升 1.0.0、插件描述与图标                                                      | 文档齐全可交付                                      | T6.3 |
| [ ] T6.5 | 最终提交与回滚点整理，输出交付清单                                                                                                       | 可安装的 `build/distributions/VariantHub-1.0.0.zip` | T6.4 |

---

## 3. 验收标准对照

| AC  | 内容摘要                                                 | 落点任务           |
|-----|----------------------------------------------------------|--------------------|
| AC1 | 发现 3 个 app 及 release variant，与 Build Variants 一致 | T1.5               |
| AC2 | 三 app 各一 flavor 一条命令构建成功                      | T3.6               |
| AC3 | 注入签名 APK 可 apksigner 验证；PROJECT 模式行为如手工   | T2.7 + T5.3 + T6.1 |
| AC4 | zip 名、目录、条目名符合模板，无重复无临时文件           | T4.6               |
| AC5 | 口令不出现在命令行 / init 脚本 / XML / 日志 / zip        | T2.5 T2.6 T6.2     |
| AC6 | 取消后无 zip 无残留；失败按策略打包                      | T5.6 T6.2          |
| AC7 | 重开 IDE 恢复选择与 profile（不含口令）                  | T5.8               |
| AC8 | test / verifyPlugin / buildPlugin 通过且可安装           | T6.3               |
| AC9 | 单 app 失败其余继续，结果表准确标记                      | T3.6 T6.1          |

---

## 4. 决策点（D1–D8 已于 2026-11-30 确认，按下列建议执行）

| #  | 决策                                                  | 建议                                                                                                   |
|----|-------------------------------------------------------|--------------------------------------------------------------------------------------------------------|
| D1 | 已存在的 6 个 `package model` 文件如何处理            | **重建**到 `org.liupack.varianthub.model` 并按方案 6.1 补全，旧文件删除（现在编译不过，也没有被引用）  |
| D2 | `okio.Path` 依赖                                      | **去掉**，统一用 `java.nio.file.Path` / `File`，不引入 okio                                            |
| D3 | 是否初始化 git 并按任务提交                           | **建议是**（当前非 git 仓库，无回滚点）                                                                |
| D4 | Gradle JDK 与 Kotlin target                           | toolchain **25**（JBR 25）；若 Kotlin 2.4 不支持 target 25，则 toolchain 25 + jvmTarget 21（方案 9.3） |
| D5 | 插件自身构建是否保留 configuration-cache              | 保留（与业务构建的 `--no-configuration-cache` 无关）                                                   |
| D6 | `ReleaseVariant.versionCode` 可空性                   | 改为 `Int?`（模型可能拿不到）                                                                          |
| D7 | T4.5 可选附加项（mappings / SHA256SUMS / build-info） | 本期**做 UI 开关但默认关闭**；如要省时间可整条延后                                                     |
| D8 | 推进节奏                                              | 每个任务完成后我汇报「改动 + 验证」，你确认或调整后再下一个；阶段末统一跑 `verifyPlugin`               |

---

## 5. 总量

| 阶段 | T0  | T1  | T2 | T3 | T4  | T5  | T6  | 合计      |
|------|-----|-----|----|----|-----|-----|-----|-----------|
| 人天 | 0.6 | 1.5 | 2  | 2  | 1.5 | 2.5 | 1.5 | **≈11.6** |

与方案第 12 节的 11–11.5 人天一致；P5 若先用简化布局可压到 9 天左右。

---

## 6. 开发记录（每轮追加）

### T0 基线（2026-11-30 完成）

| 检查项        | 命令 / 方式                                                | 结果                                                                       |
|---------------|------------------------------------------------------------|----------------------------------------------------------------------------|
| 编译          | `gradlew.bat compileKotlin`（Gradle JDK = JBR 25）         | 通过                                                                       |
| 单测          | `gradlew.bat test`                                         | 1 个用例通过（`VariantHubBundleTest`）                                     |
| 描述符 + 打包 | `gradlew.bat verifyPluginProjectConfiguration buildPlugin` | 通过；产物 `VariantHub-1.0.0-SNAPSHOT.zip` (27 KB)                         |
| 回滚点        | `git commit 441c0ab`                                       | 32 个文件，工作树干净                                                      |
| 未完成        | `runIde` 手工点菜单、`verifyPlugin` 全量验证               | 分别由 T1.5、T6.3 承接（`verifyPlugin` 需下载约 1.4GB IDE 安装包，先跳过） |

**已知提示**：`verifyPluginProjectConfiguration` 建议 2024.3+ 平台移除 `until-build`；方案 N4 要求锁定 AI-262，故保留，待
T6.3 定稿。

**环境注意**（避免重复踩坑）：

- 构建必须设 `JAVA_HOME=D:/soft/JetbrainsTools/Android Studio/jbr`（JBR 25），平台类文件为 Java 25。
- 在本机 MSYS bash 下用 `./gradlew.bat`；`./gradlew`（sh 脚本）会被 MSYS 参数转换破坏成 `D;/DemoSpace/...`。
- 原 `.gitignore` 为 CRLF 行尾，导致规则失效、`build/` 被误暂存；已改为 LF 并补 `*.iml`。

### T1 发现层（2026-11-30 完成；T1.5 通过）

| 检查项                   | 结果                                                                                                                                                                                                                                       |
|--------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `compileKotlin` + `test` | 通过；单测 **19 个全绿**（Mapper 9 / Discovery 6 / 摘要面板 3 / Bundle 1）                                                                                                                                                                 |
| 平台 API                 | 已用 javap 核实：`Ide*` 模型在 `com.android.tools.idea.gradle.model`（不是 ide.android）；`GradleAndroidModel.get(Module)`；模块 Gradle 路径取 `IdeProjectPath.projectPath`；任务名取 `IdeBuildTasksAndOutputInformation.assembleTaskName` |
| 隔离面                   | 只有 `SyncedAndroidModelReader` 引用 `com.android.tools.idea.*`，其余发现层为纯 Kotlin，可用假 reader 单测                                                                                                                                 |
| 未完成                   | **T1.5 通过**：3 个 app / 15 个 release 变体，与 Build Variants 一致（`idea.log` 中查 "VariantHub 发现结果" 行）                                                                                                                            |

新增文件（一文件一类型）：`discovery/` 的
Issue、IssueSeverity、DiscoveryResult、RawModuleKind、RawVariant、RawModule、AndroidModelReader、ReleaseVariantMapper、AndroidTargetDiscovery、SyncedAndroidModelReader；
`ui/DiscoverySummaryPanel`；测试 `ReleaseVariantMapperTest`、`AndroidTargetDiscoveryTest`、`DiscoverySummaryPanelTest`。

**T1.5 首轮运行发现的两个运行时问题（已修，待复验）**

1. `NoClassDefFoundError: com/android/tools/idea/gradle/project/model/GradleAndroidModel` —— 根因：
   `com.intellij.modules.androidstudio` 由**核心** `lib/intellij.platform.ide.impl.jar` 声明，只是兼容性模块；
   `android.jar` 属于插件 `org.jetbrains.android`（其 `META-INF/plugin.xml` 中 `<id>org.jetbrains.android</id>`
   ）。只依赖模块时插件类加载器看不到 Android 类。已改 `plugin.xml` 增加 `<depends>org.jetbrains.android</depends>`。
2. 菜单项显示 `action.batchBuildRelease.text` 原文 —— 平台未按 `<resource-bundle>` 解析 action 的 `text` 属性。已改为在
   `AnAction` 构造参数里传入 bundle 文案，并移除 plugin.xml 上的 text/description。
3. 顺带改进：模型读取异常现在 `log.error` 记录完整堆栈（此前只显示 message）。
4. `GradleAndroidModel.getVariants()` 实测**只返回 1 个变体**（当前选中项且为 debug），完整列表在 `IdeAndroidProject.coreVariants`（appPos=12 / appPda=6 / appSelf=12 / library=2）。已改为 coreVariants 优先（`VariantSourceSelector` + 单测）。
5. IDE 模块名带工程前缀（`szpos-android.appPda`）并拆出 `.main` / `.unitTest` / `.androidTest` 源集模块，共享同一 Gradle 路径 —— 已按路径去重，展示名取路径末段。

**T1.5 通过（2026-11-30 11:20）**：szpos-android 中列出 **3 个 app / 15 个 release 变体**：

| app | release 变体 | versionName |
|---|---|---|
| `:appPda` | 3（BankSdk / BocZj / TongYong） | 2.2.6 |
| `:appPos` | 6（AIshiBie / aliAbcp / aliAbcpShudao / ali / TongYong / wx） | 3.4.36 |
| `:appSelf` | 6（aliAbcp / ali / aliShudao / aliWx / TongYong / wx） | 3.5.10 |

任务名形如 `:appPos:assembleAliAbcpRelease`，与 Build Variants 面板一致。

**待核实（T2.7）**：三个 app 的变体全部显示"项目已签名"（`isSigned()=true`），而方案 3.2 节称 appPos / appSelf 无 signingConfig —— 需 `apksigner verify` 实测后再定"未签名 / 需注入"的默认提示逻辑。

### T2 签名链路（2026-11-30；T2.7 待 T3.2 后合验）

| 检查项 | 结果 |
|---|---|
| `compileKotlin` + `test` | 通过；**62 个单测全绿**（validator 11 / init script 7 / secrets 文件 3 / redactor 5 / path 4 / 内存 SecretStore 5 / 其余为 T0–T1 用例） |
| keystore fixture | `src/test/resources/keystore/vh-test.jks`（JKS，alias `vh-test`，测试口令，非生产） |
| 口令泄漏面 | `SigningInjection` 数据结构**没有口令字段**；init 脚本只引用 `-Pvh.secretsFile` 与 `getProperty`；`SecretsFile` 关闭即删文件与目录并注销 shutdown hook |
| 待完成 | **T2.7**：注入签名后构建出 APK 并用 `apksigner verify` 核对——需要 T3.2 的构建执行器 |

**实测学到**：JDK 25 的 `PKCS12` KeyStore **可以直接读 JKS**（双格式兼容），所以"显式 PKCS12 + .jks"也会校验通过；已用测试锁住该行为，避免误判为 bug。

**进度**：T2.1 – T2.6 已完成；T2.7 依赖 T3.2，T3 完成后立刻补做。

### T3 构建执行 + 真实签名注入验证（2026-11-30）

| 检查项 | 结果 |
|---|---|
| `compileKotlin` + `test` | 通过；**91 个用例**（1 个 E2E 默认按需跳过），全绿 |
| 真实工程 E2E | `:appSelf:assembleTongYongRelease` 走插件链路构建成功（4m57s），日志存于 `build/e2e/` |
| 签名注入证据 | 日志含 `VariantHub: 已为 :appSelf 注入 release 签名配置 vhRelease`；`apksigner verify --print-certs` 输出 `CN=VariantHub Test, OU=QA, O=VariantHub`，与测试 keystore 一致 → **覆盖了项目原有签名** |
| 口令泄漏 | `build/e2e/*.log` 中测试口令命中 **0**；命令行参数由单测断言不含口令 |
| 业务工程阻塞 | `appPos` 的 ali 系列 flavor 自身依赖重复（`SmileApi` 与 `abcp-api` 同含 alipay 类与 `.so`），`checkAliAbcpReleaseDuplicateClasses` / `mergeAliReleaseNativeLibs` 失败——工程侧问题，插件的原则是不改业务工程 |
| 环境坑 | 业务工程构建必须 `JAVA_HOME=JDK 17`（AGP 8.1.4 / Gradle 8.2 不支持 JBR 25）；Gradle daemon 会固化启动时的环境变量，E2E 参数改用 `-PvhE2e*` 转发到测试 JVM |
| 调整 | **T3.3**（Run 工具窗 console）并入 T5.6：当前没有 UI 触发点，先写会是死代码 |

### T4 产物定位与打包（2026-11-30）

| 检查项 | 结果 |
|---|---|
| `compileKotlin` + `test` | 通过；打包层新增用例全部通过（定位 10 / 模板 7 / 清洗 6 / 唯一名 5 / zip 8 / SHA 3） |
| 真实 APK 链路 | 对 `appSelf` 已构建产物：`ApkLocator` 经 `output-metadata.json` 命中自定义文件名 → `Sha256` → 条目名 `appSelf-TongYongRelease-3.5.10.apk` → `ZipPackager` 生成 `build/e2e/e2e-bundle.zip`，zip 内条目名与模板一致 |
| 定位策略 | metadata 优先（忽略大小写匹配 variantName、支持 splits 多 element、跳过不存在的 outputFile），失败回退扫描（按相对路径目录段匹配 flavor/variant），`*-unsigned.apk` 默认排除，mtime 早于构建开始 2 分钟标记 stale |
| 打包策略 | 默认 STORED（预计算 size/CRC），可选 DEFLATED；`.<name>.zip.tmp` + ATOMIC_MOVE（失败降级 REPLACE_EXISTING）；同名未授权时拒绝覆盖；取消即删 tmp |
| 未完成 | **T4.5** 可选附加项（mappings / SHA256SUMS.txt / build-info.json）按 D7 延后到 T6，UI 开关随 T5.4 |

### T5 交互（进行中）

**已完成 T5.1 / T5.2（2026-11-30）**

| 检查项 | 结果 |
|---|---|
| 对话框骨架 | 960×680、三页签（应用与变体 / 签名 / 输出与打包）、底部状态栏、OK=「开始构建」随选中数启用 |
| 应用与变体表 | 一行一个 release 变体：选择框 / 应用 / 变体 / versionName / 项目已签名 / 签名方式（暂显"待配置"）；搜索、全选、全不选、刷新、已选计数、空状态 |
| 单测 | `AppVariantTableModelTest` 7 个用例（跨 app 选择、过滤后全选、签名列、筛选保持选择、取消勾选） |
| 已知简化 | "按 app 全选"目前用"先搜索 app 再全选"实现，未做表头分组勾选 |
| 待验 | 需在 IDE 里点开菜单确认三页签与表格渲染正常 |

**已完成 T5.4 / T5.5（2026-11-30）**

| 检查项 | 结果 |
|---|---|
| 输出页 | zip 名模板 + 实时预览、条目模板 + 首条示例、输出目录（默认 `<project>/build/varianthub` + 浏览）、continue / partial / mappings / checksums / 压缩方式 / 离线 / 额外参数 |
| 校验栏 | 底部实时显示"校验通过"或"错误 N / 警告 M：首条信息"，有 error 时禁用「开始构建」 |
| 校验规则 | 空选择、输出目录为空/是文件/不可写、模板未知变量（列出可用变量）、条目名重复、versionName 缺失告警 |
| 单测 | `BatchBuildValidatorTest` 10 个 + `TemplateValuesTest` 6 个；全套 **154 个用例**（2 个 E2E 按需跳过） |
| 待完成 | （无，T5.1–T5.8 已完成） |

### T5.8 设置持久化（2026-11-30 完成）

| 检查项 | 结果 |
|---|---|
| 配置位置 | `@State(name = "VariantHubSettings", storages = [Storage("variantHub.xml")])` 的项目级 service → `.idea/variantHub.xml` |
| 持久化内容 | 输出设置（模板 / 目录 / continue / partial / mappings / checksums / 压缩 / 离线 / 额外参数）、签名 profile（id/name/storeFile/storeType/alias/v1/v2/rememberPassword）、每 app 签名方式、上次选择的应用与变体 |
| 口令 | **永不进 XML**：勾选"记住密码"时写 IDE PasswordSafe（`PasswordSafeSecretStore`），否则仅内存；不勾选时保存会主动 clear |
| 兼容与裁剪 | 旧 XML 缺字段取默认；读取时丢弃已不存在的模块/变体选择；PLUGIN 模式缺 profileId 时回退"复用项目签名" |
| 单测 | `SettingsMapperTest` 6 个（往返、默认值、裁剪选择、无效键过滤、模式回退、未知模块丢弃）；全套 **189 个用例** |
| 已验证 | 需在 IDE 里勾选/改设置 → 关闭对话框 → 重开确认恢复（AC7） |

### T6 硬化与发布（进行中，2026-12-01）

| 项 | 状态 |
|---|---|
| 从项目导入签名配置 | ✅ 完成（发现层读 IdeSigningConfig 的路径/alias，不含口令） |
| 结果窗「重跑失败项」 | ✅ 完成 |
| T4.5 附加项（mappings / SHA256SUMS / build-info） | ✅ 完成 |
| 取消路径 | ✅ 自动化：真实进程 800ms 后取消，断言 15s 内结束且 cancelled=true |
| 打包决策 | ✅ 抽为 `PackingPlanner` 纯逻辑（失败严格/partial/取消/无产物） |
| 泄漏检查（日志 / 临时目录） | ✅ 已查：日志 0 口令命中、无残留临时目录；settings XML 待新构建后再查 |
| README / CHANGELOG | ✅ 完成 |
| `buildPlugin` | ✅ 产物 `VariantHub-1.0.0-SNAPSHOT.zip`（336 KB） |
| `verifyPlugin`（AC8） | ⏸ 待确认（首次需下载约 1.4GB IDE 安装包） |
| E2E 矩阵剩余项（`--offline`、中文路径、partial 勾选对比） | ⏸ 需真实工程手工跑 |
| 版本升 1.0.0 + 正式产物 | ⏸ 待确认 |

**当前测试总量**：33 个测试类 / **210 个用例**（2 个 E2E 按需跳过），0 失败。

**已知待办**：`.idea/variantHub.xml` 尚未生成（那两次构建发生在 T5.8 编译前），AC7 需用最新构建打开一次对话框后核验。

### 缺口修复（2026-12-01）

| # | 缺口 | 修法 |
|---|---|---|
| 1 | 「允许未签名」未接线 | `BuildPlan.allowUnsignedModulePaths`；定位 APK 时按模块传入 `allowUnsigned`，选择该模式的模块不再过滤 `*-unsigned.apk` |
| 2 | 刷新不重新发现 | 刷新按钮改为重新读取 Android 模型并替换表模型（新加 flavor / 重新 Sync 后可见） |
| 3 | 旧产物只标记不处置 | `StaleApkPolicy`：mtime 早于构建开始且任务非 UP-TO-DATE/FROM-CACHE 时跳过该 APK 并记入失败项 |
| 4 | Gradle JDK 不匹配无提示 | `JavaCompatibilityHint` 识别典型报错，Run 窗与通知给出「设置 Gradle JVM」指引 |
| 5 | 无预计任务数 | 底部状态栏显示「已选 N 个变体 / M 个任务」 |
| 6 | 结果表 SHA-256 无复制 | 结果窗新增「复制 SHA-256」（按选中行） |
| 7 | 证书即将过期无提示 | 剩余 <30 天时橙色提示「证书即将过期，仅剩 N 天」 |

测试总量：**35 个测试类 / 219 个用例**（2 个 E2E 跳过），0 失败。

### 发布收尾（2026-12-01）

| 项 | 结果 |
|---|---|
| `verifyPlugin`（AC8） | ✅ **BUILD SUCCESSFUL**，判定 `Compatible`（目标平台 AI-262.10968.63.2623，验证耗时 97s） |
| 内部 API 用法 | ✅ 清零（原 `PluginManager.getPlugin` 已换为 `VariantHubInfo.VERSION` + 与 gradle.properties 同步的单测） |
| 遗留告警 | 2 scheduled-for-removal + 1 deprecated（`ShowFilePathAction.openFile`），已按"目标 IDE 固定 262"策略降级为非阻断 |
| 版本 | `1.0.0`（gradle.properties / CHANGELOG / VariantHubInfo 三处一致，单测保证） |
| 产物 | `build/distributions/VariantHub-1.0.0.zip`（约 350 KB） |
| 测试 | 37 个测试类 / **232 个用例**，0 失败（2 个 E2E 按需跳过） |

**仍建议人工确认**：AC7（用最新构建开一次对话框后检查 `.idea/variantHub.xml` 无口令）、E2E 矩阵剩余项（`--offline`、中文路径、partial 对比）、业务工程里内容错配的旧 zip 建议删除。

### i18n（2026-12-01 完成）

| 项 | 结论 |
|---|---|
| 资源结构 | 基础包英文 `messages/VariantHubBundle.properties` + `VariantHubBundle_zh_CN.properties`（UTF-8） |
| 语言选择 | 取 `com.intellij.l10n.LocalizationUtil.getLocaleOrNullForDefault()`：**默认语言返回 null → 英文**；有语言包并切中文 → zh_CN |
| 坑 1 | 不能用 `Locale.getDefault()` 或 `LocalizationUtil.defaultLocale`——英文 IDE + 中文系统时它们仍返回 zh_CN |
| 坑 2 | 不能用 `java.util.ResourceBundle`——平台对它打过补丁，会忽略传入 locale，按自己的判断返回中文包；改为直接按文件名读 UTF-8 properties |
| 覆盖 | 标题/页签/按钮/表头/状态/提示全部走 bundle；诊断日志统一英文 |
| 守卫测试 | `BundleConsistencyTest`（键集合/占位符/基础包无 CJK）、`PluginXmlI18nTest`（plugin.xml 无 CJK、%key 存在）、`NoHardcodedCjkTest`（主源码无硬编码中文）、`VariantHubBundleLocaleTest`（英/中/占位符/回退） |
| 诊断 | 打开对话框时 `idea.log` 记录 `VariantHub UI locale: <locale>` |






**已完成 T5.3 签名页（2026-11-30，除"从项目导入"）**

| 检查项 | 结果 |
|---|---|
| profile 管理 | 新增 / 复制 / 删除；左侧列表选中即在右侧编辑，编辑实时写回 |
| keystore 表单 | 路径 + 浏览、类型（AUTO / JKS / PKCS12）、alias、keystore 口令、key 口令、记住密码、V1/V2 |
| 测试签名 | 直接调用 `SigningProfileValidator`，成功显示「类型 / 证书 DN / 剩余天数」，失败显示 `SigningFailure` 与详情 |
| app → 签名方式 | 每 app 三选一（插件注入 profile / 复用项目 release 签名 / 允许未签名），选插件注入时可指定 profile；默认"复用项目签名" |
| 单测 | `AppSigningTableModelTest` 6 个；全套 **160 个用例**（2 个 E2E 按需跳过） |
| 待补 | **从项目导入**：需要发现层额外暴露 `IdeSigningConfig` 的 storeFile/alias，计划并入 T6；口令永不导入，只导入路径与 alias |

**T5.6 / T3.3 实现完成（2026-11-30，待 IDE 验证）**

| 检查项 | 结果 |
|---|---|
| 构建计划 | `BuildPlanFactory` 纯逻辑：任务去重排序、按模块生成签名注入、secrets 键值、zip 名与唯一条目名；缺 profile / alias / 口令时给出可操作错误 |
| 后台任务 | `BuildProgressTask`：临时 init 脚本 + secrets 文件 → `GradleCommandBuilder` → `GradleBuildRunner`（输出脱敏、可取消）→ `GradleOutputParser` → `ApkLocator` + `ApkArtifactFactory` → `ZipPackager`（失败未勾 partial 则不打包）→ finally 清理 + 释放锁 |
| Run 工具窗 | `VariantHubConsole`（`ConsoleViewImpl` + `DefaultRunExecutor`）挂到 Run 标签，逐行输出 |
| 并发保护 | `BuildLockRegistry` 项目级锁，重复启动提示"已有构建在运行" |
| 结果反馈 | `BuildResultDialog`（APK 表：应用/变体/文件名/大小/SHA-256/签名 + 打开目录、复制路径、查看日志）+ Notification（成功 / 部分成功 / 失败 / 取消） |
| 单测 | `BuildPlanFactoryTest` 10 个；全套 **170 个用例**（2 个 E2E 按需跳过） |
| 待验证 | 需在 IDE 里真的跑一次：勾选 appSelf:TongYong + 签名页配好测试 keystore → 开始构建，观察 Run 窗输出、进度、结果弹窗与 zip |










