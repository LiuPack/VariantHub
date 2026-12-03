# 发布到 JetBrains Marketplace

本文记录发布 VariantHub 到 JetBrains Marketplace 需要准备的材料和操作步骤。
仓库根目录的 README 面向使用者，这里面向发布者。

## 一、上传前必须补齐的资料

| 项 | 当前状态 | 说明 |
|---|---|---|
| 插件 ID | 已定 `org.liupack.VariantHub` | 一旦发布**不能改**，改 ID 等于新插件 |
| 插件名 | 已定 `VariantHub` | Marketplace 标题，可改 |
| 英文描述 | 已有 | `plugin.xml` 的 `<description>`，纯英文 |
| 卖场长文 | `docs/MARKETPLACE.md` | 复制到 Marketplace 的 Description 字段 |
| 厂商邮箱 | 已填 `864517543@qq.com` | `plugin.xml` 的 `<vendor email>` |
| 版本号 | `gradle.properties` | 每次发布递增 |
| 变更说明 | 自动 | 由 `CHANGELOG.md` 对应版本段落生成 |
| 图标 | 已有 | `META-INF/pluginIcon.svg`（40×40，含 `_dark`） |
| 截图 | 待截 | 3–5 张，建议 1440×900 PNG |
| 许可证 | 非商业（`LICENSE`） | 免费使用，商业用途需书面许可；Marketplace 选 Free + 自定义 EULA 指到仓库 |
| 支持/问题链接 | 已定 | 仓库 https://github.com/LiuPack/VariantHub ，反馈走 Issues |
| 分类/标签 | 卖场里选 | 建议 Tools、Build；标签 android、apk 等 |
| 价格 | 免费 | 不涉及付费、收款与隐私政策 |

## 二、Marketplace 表单字段

1. **Name**：VariantHub
2. **Short description**（≤190 字符）：见 `docs/MARKETPLACE.md`
3. **Description**：粘贴 Long description（支持 HTML）
4. **Categories**：Tools、Build
5. **Tags**：android, apk, batch, build, release, signing, packaging
6. **License**：Free；EULA 指向 https://github.com/LiuPack/VariantHub/blob/main/LICENSE
7. **Screenshots**：至少 1 张，建议 3–5 张
8. **Change notes**：自动，无需手填
9. **Vendor**：LiuPack + 账号邮箱
10. **Support / Issue Tracker**：仓库地址与 `/issues`

## 三、截图清单

| # | 画面 | 要点 |
|---|---|---|
| 1 | 应用与变体页签 | 多个 app、变体勾选、底部计数 |
| 2 | 签名页签 | profile 列表、测试签名通过、每 app 签名方式 |
| 3 | 输出与打包页签 | 模板实时预览、附加项 |
| 4 | 构建输出 | Run 工具窗 VariantHub console |
| 5 | 结果弹窗 | APK 列表、大小、SHA-256、签名状态 |

## 四、发布步骤

```bash
# 1) 递增版本号，补 CHANGELOG 段落
# 2) 全量验证
export JAVA_HOME="D:/soft/JetbrainsTools/Android Studio/jbr"
./gradlew.bat --rerun-tasks test verifyPlugin buildPlugin
# 3) 产物 build/distributions/VariantHub-<version>.zip
```

4. 打开 https://plugins.jetbrains.com/developer 登录厂商账号
5. Plugins → Upload plugin → 选 zip → 填表单 → Upload
6. 首次发布需审核（通常 1–3 个工作日），小版本多为自动审核
7. 通过后在 Marketplace 可搜到，IDE 内 Settings → Plugins 安装

## 五、签名

- 网页上传：Marketplace 自动签名，本地无需证书
- CI/Gradle 上传：需 `CERTIFICATE_CHAIN`、`PRIVATE_KEY`、`PRIVATE_KEY_PASSWORD`、`PUBLISH_TOKEN`，只放 CI Secrets

## 六、常见退回原因

- 描述含本地化占位符或非英文（本项目的描述已强制英文）
- 使用内部 API 或已废弃 API（`verifyPlugin` 已固化检查）
- 缺图标、截图或许可证
- 版本号未递增或 ID 改动
- 目标 IDE 范围过窄且未说明（本项目固定 AI-262）

## 七、发布后

- 可加 EAP 通道；用户反馈收口到 Issue Tracker；每次发版更新 `CHANGELOG.md`，IDE 更新提示直接显示该段落
