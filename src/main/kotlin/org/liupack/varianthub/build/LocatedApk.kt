package org.liupack.varianthub.build

import java.nio.file.Path

/**
 * 一个已定位的 APK 文件。
 *
 * @author LiuPack
 */
data class LocatedApk(
    val variantName: String,
    val file: Path,
    val source: ApkSource,
    /** 文件时间戳早于本次构建开始（扣除容差）时为 true，提示"疑似旧产物"。 */
    val stale: Boolean,
)
