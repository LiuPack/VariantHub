package org.liupack.varianthub.model

import java.io.File

/**
 * ReleaseVariant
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
)
