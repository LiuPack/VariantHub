package org.liupack.varianthub.model

import java.io.File

/**
 * 一个 release 变体。
 *
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
data class ReleaseVariant(
    val app: String,
    val name: String,
    val buildType: String,
    val flavors: List<String>,
    val displayName: String,
    val assembleTask: String,
    val applicationId: String,
    val versionName: String,
    val versionCode: Int?,
    val signedByProject: Boolean,
    val buildFolder: File,
    /** Gradle 模块路径，如 ":appPos"；用于签名注入与条目命名。 */
    val modulePath: String = "",
)
