package org.liupack.varianthub.model

import java.nio.file.Path

/**
 * 一个已构建并核验的 APK。
 *
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
data class ApkArtifact(
    val app: String,
    val variant: String,
    val applicationId: String,
    val versionName: String,
    val versionCode: Int?,
    val file: Path,
    val bytes: Long,
    val sha256: String,
    val signed: Boolean,
    val source: String,
)
