package org.liupack.varianthub.ui

import org.liupack.varianthub.model.ZipCompression

/**
 * 输出与打包页的可变设置（持久化在 T5.8 完成）。
 *
 * @author LiuPack
 */
data class BuildOutputSettings(
    var outputDir: String = "",
    var zipNameTemplate: String = "{projectName}-{version}-{yyyyMMdd}-{HHmm}.zip",
    var entryNameTemplate: String = "{app}-{variant}-{versionName}.apk",
    var continueOnFailure: Boolean = true,
    /** 有变体失败时仍打包已成功项（zip 会跳过失败项并加 -partial 后缀）。 */
    var packPartial: Boolean = true,
    /** 按 app 建子目录（条目名自动加 app/ 前缀）。 */
    var groupByApp: Boolean = false,
    /** 构建后用 apksigner 复核签名（需本机 Android SDK build-tools）。 */
    var verifySignatures: Boolean = false,
    var includeMappings: Boolean = false,
    var includeChecksums: Boolean = false,
    var compression: ZipCompression = ZipCompression.STORED,
    var offline: Boolean = false,
    var extraGradleArgs: String = "",
)
